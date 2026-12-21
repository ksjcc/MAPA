package com.web.yunpicturebackend.agent.jev;

import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.MoodFamily;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.Specificity;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.Task;

/**
 * 一次意图判断的结果。
 * <p>
 * 注意它<b>没有</b> keywords / groups —— 判断模型不会生成词，也不该由它决定检索词。
 * 词从哪来，是 {@code MoodExpansionDictionary} 和 LLM 的事，这条边界必须清楚。
 *
 * @param task                    用户要做什么
 * @param taskProbability         选中项的概率，不是 confidence
 * @param specificity             需求具体度
 * @param specificityProbability  具体度选中项的概率
 * @param moodFamily              氛围族，可能是 OTHER
 * @param moodProbability         氛围族选中项的概率
 * @param mentionsExplicitObject  是否点名了具体物体（noul 的判定结果）
 * @param model                   Jev 实际使用的模型版本，用于排查效果漂移
 * @param latencyMs               本次判断耗时
 */
public record IntentJudgement(
    Task task,
    double taskProbability,
    Specificity specificity,
    double specificityProbability,
    MoodFamily moodFamily,
    double moodProbability,
    boolean mentionsExplicitObject,
    String model,
    long latencyMs) {

  /**
   * task 是否足够可信。不可信时上层必须降级，不许猜。
   */
  public boolean isTaskConfident() {
    return taskProbability >= IntentTaxonomy.MIN_TASK_PROBABILITY;
  }

  /**
   * 氛围族能否直接用来展开：既要命中受控词表，概率也要够。
   */
  public boolean isMoodUsable() {
    return moodFamily != null
        && moodFamily != MoodFamily.OTHER
        && moodProbability >= IntentTaxonomy.MIN_MOOD_PROBABILITY;
  }

  /**
   * 能否走「词典直出」快路径：需求是纯氛围的，且氛围在受控词表里。
   * 其余情况一律回落到 LLM 扩写——这是本方案唯一的性能承诺，也是最容易出错的地方，所以判定条件写得死一点。
   */
  public boolean canExpandWithoutLlm() {
    return isTaskConfident()
        && task == Task.SEARCH
        && specificity == Specificity.VAGUE
        && !mentionsExplicitObject
        && isMoodUsable();
  }
}
