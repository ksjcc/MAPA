package com.web.yunpicturebackend.agent.jev;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

/**
 * Jev（TypeSafe System One）接入配置。
 * <p>
 * 与 DeepSeek / Qwen-VL 的 ChatModel 配置刻意分开：
 * <ul>
 *   <li>它<b>不是一个聊天模型</b>，不能产出文本，只回答「带类型的判断题」</li>
 *   <li>它是<b>旁路能力</b>：未配置 api-key 或关闭 enabled 时，整条意图解析链路自动退回到纯 LLM，行为与改造前一致</li>
 * </ul>
 * 开关放在这里而不是靠 bean 是否注入来隐式判断，是为了让「线上到底走哪条路」一眼可见。
 */
@Data
@Component
@ConfigurationProperties(prefix = "jev")
public class JevProperties {

  /**
   * 总开关。false 时 {@link JevIntentJudge} 抛 {@link JevException}，
   * 上层 {@code HybridIntentParseServiceImpl} 捕获后自动降级到 LLM。
   */
  private boolean enabled = false;

  /**
   * API 根地址，客户端会拼成 {baseUrl}/v1/systemone。
   * 例如官方 TypeSafe 填 https://api.typesafe.ai，托管服务填 https://jevmodel.org；
   * 若直接把完整 .../v1/systemone 填进来也会被兼容处理。
   */
  private String baseUrl = "https://api.typesafe.ai";

  /**
   * 从 TypeSafe console 申请的 key，走 Authorization: Bearer {apiKey}
   */
  private String apiKey = "";

  /**
   * 模型名或别名。jev-latest 会解析到当前最新版本（文档示例为 jev-1.14.0）
   */
  private String model = "jev-latest";

  /**
   * 单次请求超时。官方称多数调用约 100ms，这里留 3s 给冷启动和跨境网络。
   */
  private Duration timeout = Duration.ofSeconds(3);

  /**
   * 429 / 529 的重试次数。Jev 是同步阻塞调用，重试次数必须小，否则会把接口线程池拖死。
   */
  private int maxRetries = 1;

  /**
   * 可选：Jev 请求专用 HTTP 代理主机，例如 Clash Verge 的 127.0.0.1。
   * 只作用于 Jev 请求，不影响 OSS、Qwen-VL、DeepSeek 等其它外部调用。
   */
  private String proxyHost = "";

  /**
   * 可选：Jev 请求专用 HTTP 代理端口，例如 Clash Verge 的 mixed-port 7897。
   * 小于等于 0 表示不走代理。
   */
  private int proxyPort = 0;
}
