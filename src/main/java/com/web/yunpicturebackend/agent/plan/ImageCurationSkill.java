package com.web.yunpicturebackend.agent.plan;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import cn.hutool.core.util.StrUtil;

/**
 * 图片审美搭配 Skill。
 * <p>
 * 参考开源图片美术指导、配色和谐与图片筛选工具的通用原则，把「好看、搭得起来、主题不跑偏」
 * 拆成可执行的规则：主题优先、宽泛主题允许自由发挥、视觉调性一致、质量优先、宁缺毋滥。
 * <p>
 * 这不是硬性的主体锚定：只有用户明确说出的要求才作为硬约束；宽泛主题由大模型先理解主题边界，
 * 再由审美策展 Agent 逐图评估主题契合度、审美质量与组内协调度。
 */
public final class ImageCurationSkill {

  private ImageCurationSkill() {
  }

  /**
   * 注入到标签方案规划提示词中的图片审美搭配规则。
   */
  public static final String PROMPT_RULES = """
      【图片审美搭配 Skill（执行美术指导与图片策展）】
      1. 主题优先，而不是机械命中关键词：先理解用户的主题、情绪、风格和使用场景，再判断一张图是否服务这个主题；关键词、标签只是线索，不代表符合主题。
      2. 主题宽泛时允许自由发挥：例如「秋天氛围」可以包含落叶、暖阳、咖啡、毛衣、丰收、街道等，不要求固定某个主体；但不要偏到夏日海滩、冷色科技、商务会议等明显无关内容。
      3. 主题明确时守住边界：例如「童趣」应围绕儿童、玩具、玩耍、想象力、陪伴、明亮或温暖色调；青花瓷、古董、正式静物、冷峻商务等容易跑题的内容不应进入（除非用户明确指定）。
      4. 不要自行发明主体锚点：只有用户明确说「要有 A 和 B」「A 与 B 同时出现」时，才把组合作为要求；主题宽泛时不要强求具体物体。若真实素材没有足够支撑，宁可不生成该分组或减少展示，不用跑偏图片凑数。
      5. 视觉调性统一：同一分组内图片的色调、冷暖、明暗、光线、场景氛围、拍摄风格应协调；避免把颜色、光线、风格明显冲突的图片放进同一组。
      6. 质量优先：优先主体清晰、构图完整、AI 描述与标签信息完整的图片；模糊、杂乱、主体不完整的图片降权。
      7. 禁止空壳方向：没有真实素材支撑的分组不要生成，也不要用「无交叉样本 / 暂无素材 / 故不设此组」的说明占位。
      8. 分组数量服从真实素材数量：每个分组尽量有 4 张符合主题的图片支撑；某个方向只有 1~3 张支撑素材时，优先把它合并到更宽的方向里或减少分组数，不要拆成多组每组只有 1~2 张的小组。只有整个图库的相关素材不足 4 张时，才允许保留素材较少的单个分组。
      9. 在 JSON 中输出 theme、visualStyles、positiveCues、negativeCues、usage，形成本次配图的 Theme Brief；positiveCues 是符合主题的视觉线索，negativeCues 是容易跑题的负向示例。
      """;

  /**
   * 注入到审美策展评审提示词中的规则。
   */
  public static final String JUDGE_PROMPT_RULES = """
      【图片审美策展评审规则】
      你是资深视觉艺术指导与图片策展人，请根据用户需求、Theme Brief 和当前分组，对候选图片逐张评审：
      1. themeFit（0~5）：整体主题契合度。
         - 主题宽泛时（如秋天氛围），只要气质、情绪、视觉线索符合即可，不要求固定主体，给 3~5 分；
         - 主题明确时（如童趣），出现明显跑题元素（青花瓷、古董、商务、冷峻正式静物等）要扣到 0~1 分；
         - 关键词命中但整体气质跑题，不能给高分。
      2. aesthetic（0~5）：构图、光线、清晰度、主体完整度、色彩舒适度。
      3. groupFit（0~5）：与当前分组方向、以及组内其他候选图片的色调、光线、氛围、风格协调度。
      4. keep：只有 themeFit 为 0~1 或明显跑题的图片才设为 false；themeFit >= 2 且不跑题的图片默认保留。
         不要因为“不是本组最优”或 groupFit 稍低就淘汰图片；评审的作用是排序和剔除明显跑题项，不是只留一张。
         一个分组内如果有多张图片都符合主题，应尽量都给予 keep=true，让系统从中选出最多 4 张。
      5. 只评估给定候选的 id，不得编造 id；reason 用一句简短中文说明理由。
      6. 必须为候选列表中的每个 id 都返回一条评分，不能只挑其中一张；不保留的也要返回 keep=false 和理由。
      """;

  private static final Pattern UNSUPPORTED_RATIONALE = Pattern.compile(
      "无交叉样本|不设此组|没有同框|无同框|没有同时出现|找不到同框|没有交叉样本|暂无匹配素材|没有匹配素材");

  private static final Pattern USAGE_PATTERN = Pattern.compile(
      "海报|封面|壁纸|公众号|朋友圈|横幅|banner|poster|宣传|广告|展示|配图|插画|画册|PPT", Pattern.CASE_INSENSITIVE);

  /**
   * 大模型偶尔会用「无交叉样本 / 故不设此组」这类理由占位，却仍返回一个分组。
   * 这种分组不能进入检索，否则会被只满足部分关键词的图片凑数。
   */
  public static boolean isUnsupportedRationale(String rationale) {
    return StrUtil.isNotBlank(rationale) && UNSUPPORTED_RATIONALE.matcher(rationale).find();
  }

  /**
   * 大模型没有给出完整 Theme Brief 时的规则兜底，保证评审 Agent 始终有主题边界。
   */
  public static CurationBrief fallbackBrief(String query, QuerySpec spec, List<String> mustInclude,
      List<String> mustExclude, List<String> softKeywords) {
    String normalizedQuery = StrUtil.trimToEmpty(query);
    String mood = spec == null ? "" : StrUtil.trimToEmpty(spec.mood());
    String theme = StrUtil.isNotBlank(mood) ? mood : normalizedQuery;
    List<String> styles = new ArrayList<>();
    if (StrUtil.isNotBlank(mood)) {
      styles.add(mood);
    }
    List<String> positive = new ArrayList<>();
    if (mustInclude != null) {
      positive.addAll(mustInclude);
    }
    if (softKeywords != null) {
      positive.addAll(softKeywords);
    }
    List<String> negative = mustExclude == null ? List.of() : mustExclude;
    return new CurationBrief(theme, normalizedQuery, mood, styles, positive, negative, detectUsage(normalizedQuery));
  }

  private static String detectUsage(String query) {
    if (StrUtil.isBlank(query)) {
      return "通用配图";
    }
    Matcher matcher = USAGE_PATTERN.matcher(query);
    if (matcher.find()) {
      return matcher.group();
    }
    return "通用配图";
  }
}
