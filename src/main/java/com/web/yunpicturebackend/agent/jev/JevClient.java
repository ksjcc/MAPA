package com.web.yunpicturebackend.agent.jev;

import java.util.Map;

/**
 * System One 客户端。
 * <p>
 * 抽成接口是为了两件事：
 * <ol>
 *   <li>单测可以塞一个假的实现，不依赖网络和 API Key</li>
 *   <li>以后想换成官方 Java SDK（agentscope-extensions-jev）或自建代理，只需换实现</li>
 * </ol>
 */
public interface JevClient {

  /**
   * 针对同一段内容并行回答多个问题。
   *
   * @param state     待判断的内容，这里就是用户的一句自然语言需求
   * @param questions 问题名 -> 问题定义，返回的答案用同样的 key
   * @return 与 questions 一一对应的答案
   * @throws JevException 网络、鉴权、限流、响应格式任一环节失败
   */
  JevAnswers ask(String state, Map<String, JevQuestion> questions);
}
