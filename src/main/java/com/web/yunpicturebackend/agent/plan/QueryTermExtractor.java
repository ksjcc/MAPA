package com.web.yunpicturebackend.agent.plan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;

/**
 * 从自然语言需求里确定性抽取搜索词和核心要素。
 * <p>
 * 只依赖中文结构模式（标点/连接词、「的」字中心语、方位与容纳动词、口语数量词），
 * 不维护颜色、物体等词表。大模型失败时它是关键词召回和要素门禁的兜底。
 */
public final class QueryTermExtractor {

  public static final int DEFAULT_LIMIT = 8;

  private static final int MAX_TERM_LENGTH = 12;

  private static final int MAX_CONCEPT_HEAD_LENGTH = 6;

  /**
   * 分句：中英文标点、空白，以及多字连接词。单字「和/与/及」不拆，避免把「和平鸽」拆坏。
   */
  private static final Pattern SEGMENT_SPLIT = Pattern.compile(
      "[\\s，,。.;；!！?？、/\\\\|]+|以及|还有|并且|而且|或者");

  /**
   * 句首的口语化指令/数量词，循环剥离，例如「找一个一只……」。
   */
  private static final Pattern LEADING_FILLER = Pattern.compile(
      "^(?:请|麻烦|帮我|帮忙|给我|我想|我想要|我要|想要|想|找|寻找|查找|查询|搜索|搜|推荐|来点|来些|来|"
          + "需要|要|生成|做|制作|一张|一只|一个|一些|一点|几张|几个|只|张|个|条|幅|组|套|的)+");

  /**
   * 方位/动作/容纳动词：出现后句子前后通常是两个不同的具象对象，
   * 例如「……的鸽子站在剥开的香蕉上」「绿色的篮子里面有苹果」。
   */
  private static final Pattern POSITION_VERB = Pattern.compile(
      "站在|坐在|躺在|放在|停在|飞在|挂在|趴在|靠在|位于|待在|穿着|戴着|拿着|抱着|骑着|开着|看着|对着|看向|望着|盯着|正在|"
          + "里面装着|里面放着|里面摆着|里面有|里装着|里放着|里摆着|里有|中装着|中放着|中有|内有|"
          + "装着|放着|摆着|盛着|堆着|铺着|点缀着");

  private static final Pattern LOCATIVE_SUFFIX = Pattern.compile(
      "(?:上面|下面|里面|中间|旁边|前面|后面|之上|之下|上|下|里|中|内|外|旁|前|后|边)$");

  private static final Pattern TRAILING_GENERIC = Pattern.compile(
      "(?:的)?(?:图片|照片|素材|配图|壁纸|海报|封面|画面|场景|元素)$");

  /**
   * 只表达结构、没有检索价值的词。
   */
  private static final Set<String> STOP_TERMS = Set.of(
      "图片", "照片", "素材", "配图", "壁纸", "海报", "封面", "画面", "场景", "元素",
      "一张", "一只", "一个", "一些", "一点", "几张", "几个", "东西", "相关", "有关",
      "图库", "找图", "图片素材", "风格", "氛围", "感觉", "主题", "内容");

  private static final Set<String> STRUCTURAL_CHARS = Set.of(
      "的", "了", "在", "上", "下", "里", "中", "内", "外", "和", "与", "及", "有", "是",
      "把", "被", "给", "到", "或", "之", "地", "得", "着", "过", "我", "你", "他", "她", "它",
      "要", "想", "找", "看", "请", "帮", "弄", "搞", "来");

  private QueryTermExtractor() {
  }

  public static List<String> extract(String query) {
    return extract(query, DEFAULT_LIMIT);
  }

  public static List<String> extract(String query, int limit) {
    if (StrUtil.isBlank(query) || limit <= 0) {
      return Collections.emptyList();
    }
    String original = query.trim();
    LinkedHashSet<String> result = new LinkedHashSet<>();
    LinkedHashSet<String> seen = new LinkedHashSet<>();
    for (String rawSegment : SEGMENT_SPLIT.split(original)) {
      if (StrUtil.isBlank(rawSegment)) {
        continue;
      }
      String segment = stripLeadingFillers(rawSegment);
      if (segment.isEmpty()) {
        continue;
      }
      for (String piece : POSITION_VERB.split(segment)) {
        if (StrUtil.isBlank(piece)) {
          continue;
        }
        addVariants(piece, original, result, seen, limit);
        if (result.size() >= limit) {
          return new ArrayList<>(result);
        }
      }
    }
    if (result.isEmpty()) {
      // 极短或整句关键词（例如「鸽子」）：整句本身就是可用短词时直接保留
      addCandidate(original, original, result, seen, limit);
    }
    return new ArrayList<>(result);
  }

  /**
   * 抽取用于 AND 召回 / 要素门禁的核心要素。
   * <p>
   * 每个要素由「中心名词 + 修饰语」组成：
   * 「绿色的篮子里面有苹果」→ [篮子(绿色), 苹果]；
   * 「紫色眼圈的鸽子站在剥开的香蕉上」→ [鸽子(紫色眼圈), 香蕉(剥开)]。
   * 抽象氛围词、过长的整句片段、单要素且无修饰语且中心词过长的情况不作为硬门禁，
   * 避免把「秋天氛围」「海边日落」这类模糊需求误杀。
   */
  public static List<QueryConcept> extractConcepts(String query) {
    if (StrUtil.isBlank(query)) {
      return Collections.emptyList();
    }
    String original = query.trim();
    LinkedHashMap<String, ConceptBuilder> builders = new LinkedHashMap<>();
    for (String rawSegment : SEGMENT_SPLIT.split(original)) {
      if (StrUtil.isBlank(rawSegment)) {
        continue;
      }
      String segment = stripLeadingFillers(rawSegment);
      if (segment.isEmpty()) {
        continue;
      }
      for (String rawClause : POSITION_VERB.split(segment)) {
        String clause = stripTrailing(stripLeadingFillers(rawClause));
        if (clause.isEmpty()) {
          continue;
        }
        addConcept(clause, original, builders);
      }
    }
    if (builders.isEmpty()) {
      return Collections.emptyList();
    }
    boolean multiConcept = builders.size() >= 2;
    List<QueryConcept> concepts = new ArrayList<>();
    for (ConceptBuilder builder : builders.values()) {
      String head = builder.head;
      if (head.length() > MAX_CONCEPT_HEAD_LENGTH) {
        continue;
      }
      if (MoodLexicon.isAbstractMoodTerm(head)) {
        continue;
      }
      // 单个要素且没有修饰语、中心词又比较长时，多半是短语/整句，不做硬门禁
      if (!multiConcept && builder.modifiers.isEmpty() && head.length() > 2) {
        continue;
      }
      concepts.add(builder.build());
    }
    return concepts;
  }

  /**
   * 组装 MySQL FULLTEXT 的 BOOLEAN MODE 查询串。
   * <p>
   * 用「多个短语 OR」而不是把整句丢进 NATURAL LANGUAGE MODE：
   * 自然语言模式会按 50% 行阈值丢弃高频词，小图库（尤其只有一两张图时）会整条查询返回 0。
   */
  public static String buildBooleanFulltextQuery(List<String> terms) {
    if (CollUtil.isEmpty(terms)) {
      return "";
    }
    LinkedHashSet<String> parts = new LinkedHashSet<>();
    for (String term : terms) {
      if (StrUtil.isBlank(term)) {
        continue;
      }
      String cleaned = term.trim()
          .replaceAll("[+\\-<>~*()\"@\\\\]", " ")
          .replaceAll("\\s+", " ")
          .trim();
      if (cleaned.isEmpty() || cleaned.codePointCount(0, cleaned.length()) < 2) {
        continue;
      }
      if (cleaned.length() > 30) {
        continue;
      }
      parts.add("\"" + cleaned + "\"");
    }
    return String.join(" ", parts);
  }

  public static String buildBooleanFulltextQuery(String query) {
    return buildBooleanFulltextQuery(extract(query, DEFAULT_LIMIT));
  }

  private static void addVariants(String rawPiece, String originalQuery, Set<String> result,
      Set<String> seen, int limit) {
    String piece = stripTrailing(stripLeadingFillers(rawPiece.trim()));
    if (piece.isEmpty()) {
      return;
    }
    int split = piece.lastIndexOf('的');
    if (split > 0 && split < piece.length() - 1) {
      String head = stripTrailing(stripLeadingFillers(piece.substring(split + 1)));
      // 中心名词优先，避免数量受限时丢掉真正要搜的物体
      addCandidate(head, originalQuery, result, seen, limit);
      if (result.size() >= limit) {
        return;
      }
      addCandidate(piece, originalQuery, result, seen, limit);
      if (result.size() >= limit) {
        return;
      }
      for (String part : piece.substring(0, split).split("的")) {
        String cleaned = stripTrailing(stripLeadingFillers(part));
        if (cleaned.isEmpty()) {
          continue;
        }
        addCandidate(cleaned, originalQuery, result, seen, limit);
        if (result.size() >= limit) {
          return;
        }
      }
    } else {
      addCandidate(piece, originalQuery, result, seen, limit);
    }
  }

  private static void addCandidate(String raw, String originalQuery, Set<String> result,
      Set<String> seen, int limit) {
    String term = cleanTerm(raw, originalQuery);
    if (term == null) {
      return;
    }
    String normalized = PlanTextUtils.normalize(term);
    if (!seen.add(normalized)) {
      return;
    }
    result.add(term);
    if (result.size() >= limit) {
      return;
    }
  }

  private static void addConcept(String clause, String originalQuery,
      Map<String, ConceptBuilder> builders) {
    String head = clause;
    List<String> modifiers = new ArrayList<>();
    int split = clause.lastIndexOf('的');
    if (split > 0 && split < clause.length() - 1) {
      head = clause.substring(split + 1);
      for (String part : clause.substring(0, split).split("的")) {
        String modifier = stripTrailing(stripLeadingFillers(part));
        if (!modifier.isEmpty()) {
          modifiers.add(modifier);
        }
      }
    }
    String cleanedHead = cleanTerm(head, originalQuery);
    if (cleanedHead == null) {
      return;
    }
    List<String> cleanedModifiers = new ArrayList<>();
    for (String modifier : modifiers) {
      String cleaned = cleanTerm(modifier, originalQuery);
      if (cleaned != null) {
        cleanedModifiers.add(cleaned);
      }
    }
    String key = PlanTextUtils.normalize(cleanedHead);
    ConceptBuilder builder = builders.computeIfAbsent(key, k -> new ConceptBuilder(cleanedHead));
    for (String modifier : cleanedModifiers) {
      builder.modifiers.add(modifier);
    }
  }

  private static String cleanTerm(String raw, String originalQuery) {
    String text = raw == null ? "" : raw.trim();
    text = text.replaceAll("[\\p{Punct}，。、；：！？]+", " ").replaceAll("\\s+", " ").trim();
    if (text.isEmpty() || text.length() > MAX_TERM_LENGTH) {
      return null;
    }
    String normalized = PlanTextUtils.normalize(text);
    if (STOP_TERMS.contains(normalized) || PlanTextUtils.isPlaceholder(text)) {
      return null;
    }
    if (text.length() == 1 && STRUCTURAL_CHARS.contains(text)) {
      return null;
    }
    // 经过清洗的短词必须能通过 SQL 关键词安全校验；整句仍然只走 semanticQuery
    if (!PlanTextUtils.isUsableSqlKeyword(text, originalQuery)) {
      return null;
    }
    return text;
  }

  private static String stripLeadingFillers(String value) {
    String text = value == null ? "" : value.trim();
    String previous;
    do {
      previous = text;
      text = LEADING_FILLER.matcher(text).replaceFirst("").trim();
    } while (!text.equals(previous));
    return text;
  }

  private static String stripTrailing(String value) {
    String text = value == null ? "" : value.trim();
    String previous;
    do {
      previous = text;
      text = TRAILING_GENERIC.matcher(text).replaceFirst("").trim();
      text = LOCATIVE_SUFFIX.matcher(text).replaceFirst("").trim();
      // 「站在」这类动词被切掉后，前半段末尾可能留下「的」
      if (text.endsWith("的") && text.length() > 1) {
        text = text.substring(0, text.length() - 1).trim();
      }
    } while (!text.equals(previous));
    return text;
  }

  /**
   * 一个核心要素：中心名词（硬条件）+ 修饰语（软条件，用于覆盖率排序）。
   */
  public record QueryConcept(String head, List<String> modifiers) {
  }

  private static final class ConceptBuilder {

    private final String head;

    private final LinkedHashSet<String> modifiers = new LinkedHashSet<>();

    private ConceptBuilder(String head) {
      this.head = head;
    }

    private QueryConcept build() {
      return new QueryConcept(head, List.copyOf(modifiers));
    }
  }
}
