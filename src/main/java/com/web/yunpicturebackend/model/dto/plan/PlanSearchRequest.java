package com.web.yunpicturebackend.model.dto.plan;

import java.io.Serializable;
import java.util.List;

import lombok.Data;

/**
 * 配图方案检索请求。
 */
@Data
public class PlanSearchRequest implements Serializable {

  /**
   * 用户自然语言需求
   */
  private String query;

  /**
   * 工作区/空间 id；为空表示在公开图库中检索
   */
  private Long spaceId;

  /**
   * 目录范围（仅空间内有效，可与空间详情页当前目录/子目录对齐）
   */
  private List<Long> folderIds;

  /**
   * 是否包含根目录（folderId 为空）的图片，语义与 PictureQueryRequest 一致
   */
  private boolean nullFolderId;

  private static final long serialVersionUID = 1L;
}
