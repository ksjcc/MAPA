package com.web.yunpicturebackend.agent.jev;

import java.util.Map;

/**
 * 一个 Jev 答案。字段按题型填，取用方的代码只需要关心自己问的那几个。
 *
 * @param type          noul / choice / score
 * @param choice        choice 题：概率最高的选项名
 * @param confidence    choice / score 题：0~1 的置信度，由概率分布形状算出，越尖越高
 * @param noul          noul 题：0~1 的「是」概率
 * @param score         score 题：概率加权后的期望分，可能是小数
 * @param probabilities 每个选项 / 档位的概率
 */
public record JevAnswer(
    String type,
    String choice,
    Double confidence,
    Double noul,
    Double score,
    Map<String, Double> probabilities) {

  /**
   * 安全取值：选项缺失时给 0，避免调用方到处判空。
   */
  public double probabilityOf(String option) {
    if (probabilities == null || option == null) {
      return 0D;
    }
    return probabilities.getOrDefault(option, 0D);
  }

  /**
   * 选中的那一项的概率。路由判断应该看这个数而不是 confidence：
   * confidence 对 choice 题就是从它算出来的，等于同一件事看两遍。
   */
  public double selectedProbability() {
    return probabilityOf(choice);
  }
}
