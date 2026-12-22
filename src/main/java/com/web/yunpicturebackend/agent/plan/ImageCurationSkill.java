package com.web.yunpicturebackend.agent.plan;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Pattern;

import cn.hutool.core.util.StrUtil;

/**
 * 图片审美搭配 Skill。
 * <p>
 * 参考开源图片美术指导、配色和谐与图片筛选工具的通用原则，结合本项目只使用已有 AI 标签/描述的约束，
 * 把「好看、搭得起来」拆成可执行的规则：主题锁定、主体组合 AND、视觉调性一致、质量优先、宁缺毋滥。
 * <p>
 * 这里只提供确定性规则：真正让大模型理解审美的提示词见 {@link #PROMPT_RULES}，
 * 而 anchors 的组合门禁由 {@link PlanValidator} / {@link PlanExecutor} 在代码层强制执行，不信任模型自觉。
 */
public final class ImageCurationSkill {

  private ImageCurationSkill() {
  }

  /**
   * 注入到标签方案规划提示词中的图片审美搭配规则。
   */
  public static final String PROMPT_RULES = """
      【图片审美搭配 Skill（必须遵守）】
      1. 主题锁定：每个分组必须围绕当前素材样本中真实存在的主体来组织，不能用室内、颜色、木椅这类环境或属性词代替核心主体。
      2. 主体组合 AND：如果分组表达的是「A 与 B」「A + B」这类组合，anchors 必须同时列出 A、B 等全部核心主体；系统会要求同一张图片同时命中全部 anchors。找不到同框素材时直接不要生成该分组，绝不能只拿 A 或只拿 B 的图片凑数。
      3. 禁止空壳方向：任何分组都必须至少有一张真实素材支撑。如果某个方向没有支撑，不要输出该分组，也不要用「无交叉样本 / 暂无素材 / 故不设此组」这类说明占位。
      4. 视觉调性一致：同一分组内图片的色调、光线、场景氛围、主体大小和拍摄风格应尽量统一；不要把颜色冲突、场景割裂或与主题无关的图片放进同一组。
      5. 质量优先：优先选择主体清晰、构图完整、AI 描述与标签信息完整的图片；素材不足时宁可少展示，不为了凑数降低标准。
      6. anchors 写法：只写 1~3 个真实存在的核心主体名词（如 儿童、动物、咖啡），不能写颜色、氛围、场景、风格或动作词，也不要写整句。
      """;

  private static final Pattern UNSUPPORTED_RATIONALE = Pattern.compile(
      "无交叉样本|不设此组|没有同框|无同框|没有同时出现|找不到同框|没有交叉样本|暂无匹配素材|没有匹配素材");

  private static final Pattern CONJUNCTION_SPLIT = Pattern.compile("[与和及、/，,\\s]+");

  private static final Pattern GENERIC_SUFFIX = Pattern.compile(
      "(?:互动|共处|场景|画面|氛围|风格|展示|搭配|主题|系列|时刻|瞬间|感觉|感|风)$");

  private static final List<String> GENERIC_TERMS = List.of(
      "图片", "素材", "照片", "画面", "场景", "氛围", "风格", "主题", "方向", "方案", "搭配", "展示",
      "系列", "设计", "内容", "效果", "感觉", "元素", "组合", "互动", "共处");

  private static final int MAX_ANCHORS = 3;

  private static final int MIN_ANCHOR_LENGTH = 2;

  private static final int MAX_ANCHOR_LENGTH = 6;

  /**
   * 清洗大模型给出的主体锚点：去空、去重、限长、过滤泛词/氛围词和被排除词。
   */
  public static List<String> cleanAnchors(List<String> rawAnchors, List<String> mustExclude) {
    List<String> result = new ArrayList<>();
    if (rawAnchors == null || rawAnchors.isEmpty()) {
      return result;
    }
    LinkedHashSet<String> seen = new LinkedHashSet<>();
    for (String raw : rawAnchors) {
      String term = cleanAnchor(raw, mustExclude);
      if (term == null) {
        continue;
      }
      String key = PlanTextUtils.normalize(term);
      if (key.isEmpty() || !seen.add(key)) {
        continue;
      }
      result.add(term);
      if (result.size() >= MAX_ANCHORS) {
        break;
      }
    }
    return result;
  }

  /**
   * 大模型没有给 anchors 时的兜底：只对「A与B」「A和B」「A、B」这类组合型分组名，
   * 从组名里提取同时存在于该组 keywords/tags 中的真实主体词。
   * <p>
   * 例如「儿童与动物共处」+ keywords=[儿童,动物] -> anchors=[儿童,动物]；
   * 「儿童与玩具互动」+ keywords=[儿童,泰迪熊,室内,红色] -> anchors=[儿童]，
   * 保证不会把只命中「动物」或只命中「红色/木椅」的图片放进该组。
   */
  public static List<String> deriveAnchors(String groupName, List<String> keywords, List<String> tags) {
    if (StrUtil.isBlank(groupName) || !CONJUNCTION_SPLIT.matcher(groupName).find()) {
      return new ArrayList<>();
    }
    List<String> vocabulary = new ArrayList<>();
    if (keywords != null) {
      vocabulary.addAll(keywords);
    }
    if (tags != null) {
      vocabulary.addAll(tags);
    }
    if (vocabulary.isEmpty()) {
      return new ArrayList<>();
    }
    List<String> result = new ArrayList<>();
    LinkedHashSet<String> seen = new LinkedHashSet<>();
    for (String rawPart : CONJUNCTION_SPLIT.split(groupName)) {
      String part = rawPart == null ? "" : rawPart.trim();
      if (part.isEmpty()) {
        continue;
      }
      String stripped = GENERIC_SUFFIX.matcher(part).replaceAll("").trim();
      String matched = matchVocabulary(part, vocabulary);
      if (matched == null) {
        matched = matchVocabulary(stripped, vocabulary);
      }
      if (matched == null) {
        continue;
      }
      String key = PlanTextUtils.normalize(matched);
      if (!key.isEmpty() && seen.add(key)) {
        result.add(matched);
      }
      if (result.size() >= MAX_ANCHORS) {
        break;
      }
    }
    return result;
  }

  /**
   * 大模型偶尔会用「无交叉样本 / 故不设此组」这类理由占位，却仍返回一个分组。
   * 这种分组不能进入检索，否则会被只满足部分标签的图片凑数。
   */
  public static boolean isUnsupportedRationale(String rationale) {
    return StrUtil.isNotBlank(rationale) && UNSUPPORTED_RATIONALE.matcher(rationale).find();
  }

  /**
   * 候选图片是否同时命中全部主体锚点。anchors 为空时不做组合门禁。
   */
  public static boolean matchesAllAnchors(String material, List<String> anchors) {
    if (anchors == null || anchors.isEmpty()) {
      return true;
    }
    if (StrUtil.isBlank(material)) {
      return false;
    }
    for (String anchor : anchors) {
      if (StrUtil.isNotBlank(anchor) && !PlanTextUtils.contains(material, anchor)) {
        return false;
      }
    }
    return true;
  }

  private static String matchVocabulary(String term, List<String> vocabulary) {
    if (StrUtil.isBlank(term) || term.length() < MIN_ANCHOR_LENGTH) {
      return null;
    }
    String normalized = PlanTextUtils.normalize(term);
    if (normalized.isEmpty() || GENERIC_TERMS.contains(normalized)
        || MoodLexicon.isAbstractMoodTerm(term)) {
      return null;
    }
    for (String item : vocabulary) {
      String cleaned = PlanTextUtils.cleanTerm(item);
      if (cleaned == null) {
        continue;
      }
      String itemKey = PlanTextUtils.normalize(cleaned);
      if (itemKey.isEmpty()) {
        continue;
      }
      if (itemKey.equals(normalized) || itemKey.contains(normalized) || normalized.contains(itemKey)) {
        return cleaned;
      }
    }
    return null;
  }

  private static String cleanAnchor(String raw, List<String> mustExclude) {
    String term = StrUtil.trim(raw);
    if (StrUtil.isBlank(term)) {
      return null;
    }
    String stripped = GENERIC_SUFFIX.matcher(term).replaceAll("").trim();
    if (stripped.length() >= MIN_ANCHOR_LENGTH && !stripped.equals(term)) {
      term = stripped;
    }
    if (term.length() < MIN_ANCHOR_LENGTH || term.length() > MAX_ANCHOR_LENGTH) {
      return null;
    }
    String normalized = PlanTextUtils.normalize(term);
    if (GENERIC_TERMS.contains(normalized) || MoodLexicon.isAbstractMoodTerm(term)) {
      return null;
    }
    if (mustExclude != null) {
      for (String excluded : mustExclude) {
        if (StrUtil.isNotBlank(excluded) && PlanTextUtils.contains(term, excluded)) {
          return null;
        }
      }
    }
    return term;
  }
}
