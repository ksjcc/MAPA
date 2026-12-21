package com.web.yunpicturebackend.agent.jev;

/**
 * 意图判断器。
 * <p>
 * 抽成接口不是为了「将来可能换实现」这种理由，而是为了单测：
 * 上层 {@code HybridIntentParseService} 的分支逻辑（快路径 / 降级 / 非检索任务）
 * 必须能在没有网络、没有 API Key 的情况下被验证。
 */
public interface IntentJudge {

  /**
   * 判断一句话的意图。
   *
   * @return 判断结果；实现方失败时应抛异常，而不是返回 null
   * @throws JevException 调用失败或配置缺失
   */
  IntentJudgement judge(String query);
}
