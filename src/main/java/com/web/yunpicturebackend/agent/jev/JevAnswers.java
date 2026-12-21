package com.web.yunpicturebackend.agent.jev;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 一次 Jev 调用的完整返回。
 * <p>
 * 一次请求可以带任意多个问题，它们<b>并行求值</b>，所以「多问几个」几乎不增加延迟，
 * 只增加 token。这就是为什么本项目一次性把意图、具体度、氛围族都问掉，而不是串行问三次。
 *
 * @param model        实际回答的模型版本，可能和请求里的别名不同
 * @param answers      问题名 -> 答案
 * @param inputTokens  计费输入 token
 * @param outputTokens 计费输出 token
 */
public record JevAnswers(
    String model,
    Map<String, JevAnswer> answers,
    int inputTokens,
    int outputTokens) {

  public JevAnswers {
    // Map.copyOf 不保留插入顺序，而日志/调试依赖问题顺序，这里显式包一层 LinkedHashMap
    answers = answers == null
        ? Collections.emptyMap()
        : Collections.unmodifiableMap(new LinkedHashMap<>(answers));
  }

  public JevAnswer answer(String name) {
    return answers.get(name);
  }

  public boolean has(String name) {
    return answers.containsKey(name);
  }
}
