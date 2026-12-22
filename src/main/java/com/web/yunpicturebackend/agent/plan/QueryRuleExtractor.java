package com.web.yunpicturebackend.agent.plan;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.web.yunpicturebackend.agent.intent.MoodExpansionDictionary;
import com.web.yunpicturebackend.agent.intent.MoodExpansionDictionary.MoodExpansion;
import com.web.yunpicturebackend.agent.jev.IntentJudgement;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.MoodFamily;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.Specificity;

import cn.hutool.core.util.StrUtil;

/**
 * 规则层的需求理解：从自然语言里确定性抽取硬约束、氛围族、具体度与任务。
 * <p>
 * 这里的输出是「骨架」，文本大模型只能在骨架上补充标签方案，不能改写硬约束。
 */
@Component
public class QueryRuleExtractor {

  private static final Pattern INCLUDE_TRIGGER = Pattern.compile(
      "(?<!不要)(?<!不需要)(?<!不)(?:需要有|需要包含|需要带上|需要加上|包括|包含|要有|加上|配上|带有)");

  private static final Pattern EXCLUDE_TRIGGER = Pattern.compile(
      "(?:不要包含|不要包括|不要有|不需要|不要|不包含|不含|排除|避免|去掉|去除|除了|别出现)");

  private static final Pattern TERM_SPLIT = Pattern.compile("以及|还有|\\s+|[,，、和与及]");

  private static final Pattern ARCHIVE_VERB = Pattern.compile("整理|归档|分类|归类");

  private static final Pattern ARCHIVE_SCOPE = Pattern.compile("空间|图库|当前|这些图|这些图片|所有图片|全部图片|按");

  private static final Pattern SEARCH_WORDS = Pattern.compile(
      "找|搜|搜索|查找|查询|查一查|查一下|推荐|配图|海报|封面|壁纸|照片|灵感|素材");

  /**
   * 直接找图的典型动词/短语：找一张、帮我找、搜几张、查一下、来一张……
   * 注意「找」是最高频信号，必须能在 Jev 不可用或误判时兜底。
   */
  private static final Pattern FIND_VERB = Pattern.compile(
      "找|搜|搜索|查找|查询|查一查|查一下|来一张|来几张|给我一张|给我几张|给我来|要一张|想要一张|发几张");

  /**
   * 明确的「配图方案」信号：出现这些词时，即使句子里带「找」也应走方案生成，而不是直接找图。
   */
  private static final Pattern PLAN_HINT = Pattern.compile(
      "配图方案|方案|配图方向|方向|灵感|多组|多套|几种风格|策划|选题");

  /**
   * 分析已有图片的信号：避免把「分析/识别/看看这张图里有什么」误判为直接找图。
   */
  private static final Pattern ANALYZE_HINT = Pattern.compile(
      "识别|分析|评价|描述|图片里有什么|图里有什么|图片内容|内容是什么|什么意思|看看|查看|看一下|这张图|这张图片|这幅图|这副图");

  private static final Pattern CHITCHAT = Pattern.compile(
      "^(?:你好|您好|嗨|hi|hello|谢谢|你是谁|你能做什么|你可以做什么|在吗)[!！。.？?\\s]*$",
      Pattern.CASE_INSENSITIVE);

  private static final List<String> CLAUSE_STOP_WORDS = List.of(
      "还要有", "还要", "需要有", "需要包含", "需要带上", "需要加上",
      "包括", "包含", "要有", "加上", "配上", "带有",
      "不要包含", "不要包括", "不要有", "不需要", "不要", "不包含", "不含", "排除", "避免", "去掉", "去除", "除了", "别出现",
      "做成", "适合", "用于", "用来", "当作", "作为", "当成", "都可以", "都行", "其他", "其它");

  private static final List<String> QUANTIFIERS = List.of(
      "一些", "一点", "几张", "几个", "一种", "所有", "任何", "还要", "再加上", "并且", "而且", "出现");

  private final MoodExpansionDictionary dictionary;

  public QueryRuleExtractor(MoodExpansionDictionary dictionary) {
    this.dictionary = dictionary;
  }

  public QuerySpec extract(String rawQuery, IntentJudgement judgement) {
    String query = rawQuery == null ? "" : rawQuery.trim();

    List<String> mustInclude = extractExplicitTerms(query, INCLUDE_TRIGGER, false);
    List<String> mustExclude = extractExplicitTerms(query, EXCLUDE_TRIGGER, true);

    String task;
    Double taskProbability;
    boolean directFind = matchesDirectFindIntent(query);
    boolean planHint = PLAN_HINT.matcher(query).find();
    if (judgement != null && judgement.isTaskConfident()) {
      task = judgement.task().name();
      taskProbability = judgement.taskProbability();
      // 规则强化：用户明确在「找/搜/查图片」时，即使 Jev 判成了配图方案（SEARCH）或分析（ANALYZE），
      // 也按直接找图处理，避免返回「1 组配图方案」。
      if (directFind && ("SEARCH".equals(task) || "ANALYZE".equals(task))) {
        task = "FIND";
        taskProbability = null;
      } else if (planHint && "FIND".equals(task)) {
        // 反过来，「找配图方案」「寻找灵感」里的“找”不是直接找图
        task = "SEARCH";
        taskProbability = null;
      }
    } else {
      task = heuristicTask(query);
      taskProbability = null;
    }

    MoodLexicon.MoodDetection detection = MoodLexicon.detect(query);
    MoodFamily moodFamily = detection.family();
    String mood = "";
    if (moodFamily != MoodFamily.OTHER) {
      MoodExpansion expansion = dictionary.lookup(moodFamily);
      mood = expansion != null
          ? expansion.mood()
          : StrUtil.blankToDefault(detection.matchedWord(), "");
    } else if (judgement != null && judgement.isMoodUsable()) {
      moodFamily = judgement.moodFamily();
      MoodExpansion expansion = dictionary.lookup(moodFamily);
      mood = expansion != null ? expansion.mood() : "";
    }

    boolean hasInclude = !mustInclude.isEmpty();
    boolean hasMood = moodFamily != MoodFamily.OTHER;
    Specificity specificity = hasInclude
        ? (hasMood ? Specificity.MIXED : Specificity.CONCRETE)
        : Specificity.VAGUE;
    int desiredGroupCount = specificity == Specificity.CONCRETE
        ? 1
        : specificity == Specificity.MIXED ? 2 : 3;

    return new QuerySpec(query, task, taskProbability, mustInclude, mustExclude,
        mood, moodFamily, specificity, desiredGroupCount);
  }

  private String heuristicTask(String query) {
    if (matchesArchiveIntent(query)) {
      return "ARCHIVE";
    }
    if (CHITCHAT.matcher(query).matches()) {
      return "CHITCHAT";
    }
    if (matchesDirectFindIntent(query)) {
      return "FIND";
    }
    return "SEARCH";
  }

  /**
   * 是否属于「直接找一张/几张图片」：有找图动词，且没有方案/方向/灵感等方案类词，
   * 也没有识别/分析已有图片的表述。
   */
  private boolean matchesDirectFindIntent(String query) {
    if (StrUtil.isBlank(query)) {
      return false;
    }
    if (!FIND_VERB.matcher(query).find()) {
      return false;
    }
    if (PLAN_HINT.matcher(query).find()) {
      return false;
    }
    return !ANALYZE_HINT.matcher(query).find();
  }

  private boolean matchesArchiveIntent(String query) {
    if (!ARCHIVE_VERB.matcher(query).find()) {
      return false;
    }
    if (!ARCHIVE_SCOPE.matcher(query).find()) {
      return false;
    }
    return !SEARCH_WORDS.matcher(query).find();
  }

  private List<String> extractExplicitTerms(String query, Pattern triggerPattern, boolean exclude) {
    LinkedHashSet<String> result = new LinkedHashSet<>();
    Matcher matcher = triggerPattern.matcher(query);
    while (matcher.find()) {
      String rest = query.substring(matcher.end());
      int sentenceEnd = findSentenceEnd(rest);
      if (sentenceEnd >= 0) {
        rest = rest.substring(0, sentenceEnd);
      }
      rest = cutAtStopWord(rest);
      for (String part : TERM_SPLIT.split(rest)) {
        String term = cleanRuleTerm(part, exclude);
        if (term != null) {
          result.add(term);
        }
      }
    }
    return new ArrayList<>(result);
  }

  private int findSentenceEnd(String text) {
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c == '。' || c == '；' || c == ';' || c == '！' || c == '!' || c == '？' || c == '?' || c == '\n') {
        return i;
      }
    }
    return -1;
  }

  private String cutAtStopWord(String text) {
    int cut = -1;
    for (String word : CLAUSE_STOP_WORDS) {
      int index = text.indexOf(word);
      if (index >= 0 && (cut < 0 || index < cut)) {
        cut = index;
      }
    }
    return cut >= 0 ? text.substring(0, cut) : text;
  }

  private String cleanRuleTerm(String raw, boolean exclude) {
    String term = raw == null ? "" : raw.trim();
    if (term.isEmpty()) {
      return null;
    }
    for (String quantifier : QUANTIFIERS) {
      if (term.startsWith(quantifier)) {
        term = term.substring(quantifier.length());
        break;
      }
    }
    if (exclude && term.startsWith("有")) {
      term = term.substring(1);
    }
    term = term.replaceFirst("(?:的画面|的场景|的照片|的图片|的图|的素材|的内容|的感觉|的氛围|的元素|的图片|图片|素材|照片|壁纸|配图|元素|风格|氛围|感觉|主题|内容)$", "");
    term = term.trim();
    if (term.isEmpty() || term.length() > 20) {
      return null;
    }
    if (term.matches("^[\\p{Punct}\\s、，。！？；：]+$")) {
      return null;
    }
    if (List.of("图片", "素材", "照片", "壁纸", "图").contains(term)) {
      return null;
    }
    if (!exclude && MoodLexicon.isAbstractMoodTerm(term)) {
      return null;
    }
    return term;
  }
}
