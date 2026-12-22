package com.web.yunpicturebackend.model.dto.designplan;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import com.web.yunpicturebackend.model.vo.assistant.AssistantPlanGroup;

import lombok.Data;

/**
 * 保存设计方案到设计方案库的请求。
 */
@Data
public class DesignPlanSaveRequest implements Serializable {

  /**
   * 原始需求（必填）
   */
  private String query;

  /**
   * 方案标题；为空时取原始需求
   */
  private String title;

  /**
   * 助手回复的文字说明
   */
  private String summary;

  /**
   * 方案来源
   */
  private String planSource;

  /**
   * 检索范围空间 id；为空表示公共图库
   */
  private Long spaceId;

  /**
   * 多组配图方案
   */
  private List<AssistantPlanGroup> groups = new ArrayList<>();

  private static final long serialVersionUID = 1L;
}
