package com.web.yunpicturebackend.model.vo.designplan;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import com.web.yunpicturebackend.model.vo.assistant.AssistantPlanGroup;

import lombok.Data;

/**
 * 设计方案库记录视图。
 */
@Data
public class DesignPlanVO implements Serializable {

  private Long id;

  private Long userId;

  private String title;

  private String query;

  private String summary;

  private String planSource;

  private Long spaceId;

  private Integer groupCount;

  private Integer pictureCount;

  private List<AssistantPlanGroup> groups = new ArrayList<>();

  private Date createTime;

  private Date updateTime;

  private static final long serialVersionUID = 1L;
}
