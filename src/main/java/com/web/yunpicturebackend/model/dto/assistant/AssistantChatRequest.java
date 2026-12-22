package com.web.yunpicturebackend.model.dto.assistant;

import java.io.Serializable;

import lombok.Data;

/**
 * 配图灵感助手统一对话请求。
 */
@Data
public class AssistantChatRequest implements Serializable {

  /**
   * 用户本轮输入
   */
  private String query;

  /**
   * 当前选择的工作区 id；为空表示在公开图库中检索
   */
  private Long spaceId;

  private static final long serialVersionUID = 1L;
}
