package com.web.yunpicturebackend.agent.jev;

/**
 * Jev 调用失败。
 * <p>
 * 单独定义而不是复用 {@code BusinessException}，因为这条链路是<b>旁路</b>：
 * 调用方（{@link JevIntentJudge}）必须能把它和业务异常区分开，然后安静地降级，
 * 而不是把 500 抛给用户。
 */
public class JevException extends RuntimeException {

  public JevException(String message) {
    super(message);
  }

  public JevException(String message, Throwable cause) {
    super(message, cause);
  }

  private static final long serialVersionUID = 1L;
}
