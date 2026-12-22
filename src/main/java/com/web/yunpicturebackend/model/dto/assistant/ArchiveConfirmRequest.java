package com.web.yunpicturebackend.model.dto.assistant;

import java.io.Serializable;

import lombok.Data;

/**
 * 确认执行归档方案请求。
 */
@Data
public class ArchiveConfirmRequest implements Serializable {

  /**
   * 归档方案 id（由助手整理消息返回）
   */
  private String proposalId;

  private static final long serialVersionUID = 1L;
}
