package com.web.yunpicturebackend.agent.jev;

/**
 * 意图判断的「字典」：所有枚举、阈值、问题名集中在这里。
 * <p>
 * 官方文档反复强调一件事：用 System One 时，<b>最该被人 review 的不是代码而是问题和阈值</b>。
 * 所以它们不许散落在业务逻辑里，必须一眼能看到、能改。
 * <p>
 * 换模型（Jev -> 别的判断模型）时，需要动的也只有这个文件和 {@link JevIntentJudge}。
 */
public final class IntentTaxonomy {

  private IntentTaxonomy() {
  }

  // ------------------------------------------------------------------
  // 问题名。返回的答案用同样的 key，改名等于改契约，慎动。
  // ------------------------------------------------------------------

  public static final String Q_TASK = "task";

  public static final String Q_SPECIFICITY = "specificity";

  public static final String Q_MOOD_FAMILY = "mood_family";

  public static final String Q_MENTIONS_OBJECT = "mentions_explicit_object";

  // ------------------------------------------------------------------
  // 阈值。改这些数字之前，先在同一份评测集上看混淆矩阵。
  // ------------------------------------------------------------------

  /**
   * task 选中项的概率低于此值，就认为「这条消息到底要干什么」没说清，
   * 不猜，直接交给 LLM 兜。0.6 是保守值：宁可多花一次 LLM，也不要路由错。
   */
  public static final double MIN_TASK_PROBABILITY = 0.60D;

  /**
   * 氛围族选中项的概率门槛。低于此值说明它介于两类氛围之间，
   * 用静态词典展开会给出「差一点」的图，不如让 LLM 自由扩写。
   */
  public static final double MIN_MOOD_PROBABILITY = 0.55D;

  /**
   * noul 题的判定线：>= 0.5 视为「是」。只用于日志和交叉校验，不单独决定分支。
   */
  public static final double NOUL_YES_THRESHOLD = 0.50D;

  // ------------------------------------------------------------------
  // 枚举
  // ------------------------------------------------------------------

  /**
   * 用户这句话要干什么。这是原来 {@code CoordinatorAgent} 靠 LLM 自己悟的部分。
   */
  public enum Task {
    /**
     * 直接找图：用户明确要「找一张 / 搜几张 / 来一张」具体图片，
     * 只做一次直接检索，不展开多组配图方案。
     */
    FIND,
    /**
     * 配图方案：用户想要配图方案、多个视觉方向或灵感推荐，
     * 展开成多组检索方向并给出文字说明。
     */
    SEARCH,
    /**
     * 分析：在配图灵感助手里同样代表「根据描述找图并给配图方案」，
     * 与 SEARCH 共用检索扩写与检索执行链路。
     */
    ANALYZE,
    /** 归档：按维度分类、整理空间 */
    ARCHIVE,
    /** 闲聊：和图库操作无关 */
    CHITCHAT
  }

  /**
   * 需求的具体度。它决定「要不要展开成多组」——这是原 prompt 里最容易被 LLM 忽略的一条规则，
   * 现在变成一个带概率的判断，错了能被观测到。
   */
  public enum Specificity {
    /** 只有氛围/情绪，没有点名任何具体物体 */
    VAGUE,
    /** 既有氛围，也点名了具体物体 */
    MIXED,
    /** 只点名具体物体 */
    CONCRETE
  }

  /**
   * 氛围族。这是一张<b>受控词表</b>：只有这些族能走「词典直出」快路径，
   * 长尾氛围必须回落到 LLM 扩写。
   */
  public enum MoodFamily {
    AUTUMN,
    WARM,
    COLD,
    MINIMAL,
    NOSTALGIC,
    ENERGETIC,
    NATURE,
    URBAN,
    /** 以上都不像。看到这个值就说明该走 LLM 了 */
    OTHER
  }

  /**
   * 把 Jev 返回的选项名安全地转成枚举。选项是代码给死的，理论上不会失配，
   * 但网络代理、版本回退都可能塞进奇怪的值，所以这里不抛异常。
   */
  public static <E extends Enum<E>> E parseEnum(Class<E> type, String value, E fallback) {
    if (value == null) {
      return fallback;
    }
    try {
      return Enum.valueOf(type, value.trim().toUpperCase());
    } catch (IllegalArgumentException e) {
      return fallback;
    }
  }
}
