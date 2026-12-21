package com.web.yunpicturebackend.model.dto.plan;

import java.io.Serializable;

import lombok.Data;

/**
 * 意图解析请求（调试用）
 */
@Data
public class IntentParseRequest implements Serializable {

  /**
   * 用户的自然语言需求，例如"我需要一些秋天氛围的图片包括咖啡，围巾"
   */
  private String query;

  private static final long serialVersionUID = 1L;
}
