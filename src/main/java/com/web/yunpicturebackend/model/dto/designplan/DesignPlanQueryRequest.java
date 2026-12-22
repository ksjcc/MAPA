package com.web.yunpicturebackend.model.dto.designplan;

import java.io.Serializable;

import com.web.yunpicturebackend.common.PageRequest;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 分页查询我的设计方案库。
 */
@EqualsAndHashCode(callSuper = true)
@Data
public class DesignPlanQueryRequest extends PageRequest implements Serializable {

  /**
   * 标题 / 原始需求模糊搜索
   */
  private String searchText;

  private static final long serialVersionUID = 1L;
}
