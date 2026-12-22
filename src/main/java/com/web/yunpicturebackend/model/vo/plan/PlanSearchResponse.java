package com.web.yunpicturebackend.model.vo.plan;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import com.web.yunpicturebackend.model.dto.plan.SearchIntent;
import com.web.yunpicturebackend.model.vo.assistant.AssistantPlanGroup;

import lombok.Data;

/**
 * 配图方案检索结果：方案 + 每个方向的图片。
 */
@Data
public class PlanSearchResponse implements Serializable {

  private SearchIntent intent;

  private List<AssistantPlanGroup> groups = new ArrayList<>();

  private static final long serialVersionUID = 1L;
}
