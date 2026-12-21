package com.web.yunpicturebackend.agent.jev;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * 基于 HTTP 的 System One 客户端。
 * <p>
 * 不引官方 Java SDK（{@code io.agentscope:agentscope-extensions-jev}），原因有三：
 * <ol>
 *   <li>本项目是 Spring Boot 2.7 + Java 17，不想为一个旁路能力引入 AgentScope 的整棵依赖树</li>
 *   <li>请求体就三层结构，Hutool 足够；少一个版本冲突源</li>
 *   <li>超时和重试自己控制，能明确做到「宁可失败也不要拖垮接口」</li>
 * </ol>
 * 官方接口：{@code POST {baseUrl}/v1/systemone}，鉴权 {@code Authorization: Bearer <key>}。
 */
@Slf4j
@Component
public class HttpJevClient implements JevClient {

  /**
   * 限流 / 过载时的重试间隔基数，按指数退避
   */
  private static final long RETRY_BASE_MILLIS = 200L;

  private final JevProperties properties;

  public HttpJevClient(JevProperties properties) {
    this.properties = properties;
  }

  @Override
  public JevAnswers ask(String state, Map<String, JevQuestion> questions) {
    if (StrUtil.isBlank(properties.getApiKey())) {
      throw new JevException("jev.api-key 未配置，无法调用 System One");
    }
    if (questions == null || questions.isEmpty()) {
      throw new JevException("questions 不能为空");
    }

    String payload = buildPayload(state, questions);
    JevException lastError = null;

    for (int attempt = 0; attempt <= properties.getMaxRetries(); attempt++) {
      if (attempt > 0) {
        sleep(RETRY_BASE_MILLIS << (attempt - 1));
      }
      try {
        HttpResponse response = HttpRequest.post(endpoint())
            .header("Authorization", "Bearer " + properties.getApiKey())
            .contentType("application/json")
            .body(payload)
            .timeout((int) properties.getTimeout().toMillis())
            .execute();

        int status = response.getStatus();
        String body = response.body();

        // 429 限流 / 529 过载：官方明确要求指数退避后重试，不要立刻重发
        if (status == 429 || status == 529) {
          lastError = new JevException("System One 限流或过载，status=" + status);
          log.warn("Jev 限流 status={} attempt={}", status, attempt);
          continue;
        }
        if (status != 200) {
          throw new JevException("System One 调用失败，status=" + status + " body=" + StrUtil.maxLength(body, 500));
        }
        return parse(body);
      } catch (JevException e) {
        lastError = e;
        // 鉴权、参数错误重试没意义，直接抛
        if (e.getMessage() != null && e.getMessage().contains("status=4")) {
          throw e;
        }
      } catch (Exception e) {
        lastError = new JevException("System One 调用异常: " + e.getMessage(), e);
      }
    }
    throw lastError == null ? new JevException("System One 调用失败") : lastError;
  }

  private String buildPayload(String state, Map<String, JevQuestion> questions) {
    JSONObject questionsJson = new JSONObject();
    questions.forEach((name, question) -> questionsJson.set(name, question.toJson()));

    JSONObject payload = new JSONObject();
    payload.set("model", properties.getModel());
    payload.set("state", state);
    payload.set("questions", questionsJson);
    return payload.toString();
  }

  private JevAnswers parse(String body) {
    JSONObject root = JSONUtil.parseObj(body);
    JSONObject answersJson = root.getJSONObject("answers");
    if (answersJson == null || answersJson.isEmpty()) {
      throw new JevException("System One 返回中没有 answers");
    }

    Map<String, JevAnswer> answers = new LinkedHashMap<>();
    for (String name : answersJson.keySet()) {
      JSONObject item = answersJson.getJSONObject(name);
      if (item == null) {
        continue;
      }
      answers.put(name, new JevAnswer(
          item.getStr("type"),
          item.getStr("choice"),
          item.getDouble("confidence"),
          item.getDouble("noul"),
          item.getDouble("score"),
          readProbabilities(item.getJSONObject("probabilities"))));
    }

    JSONObject usage = root.getJSONObject("usage");
    return new JevAnswers(
        root.getStr("model"),
        answers,
        usage == null ? 0 : usage.getInt("input_tokens", 0),
        usage == null ? 0 : usage.getInt("output_tokens", 0));
  }

  private Map<String, Double> readProbabilities(JSONObject source) {
    Map<String, Double> probabilities = new LinkedHashMap<>();
    if (source == null) {
      return probabilities;
    }
    for (String key : source.keySet()) {
      Double value = source.getDouble(key);
      if (value != null) {
        probabilities.put(key, value);
      }
    }
    return probabilities;
  }

  private String endpoint() {
    String base = StrUtil.removeSuffix(properties.getBaseUrl(), "/");
    return base + "/v1/systemone";
  }

  private void sleep(long millis) {
    try {
      Thread.sleep(millis);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new JevException("重试等待被中断", e);
    }
  }
}
