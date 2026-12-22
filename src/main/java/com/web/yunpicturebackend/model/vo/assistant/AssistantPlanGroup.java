package com.web.yunpicturebackend.model.vo.assistant;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import com.web.yunpicturebackend.model.vo.PictureVO;

import lombok.Data;

/**
 * 配图方案中的一个检索方向：分组信息 + 命中图片。
 */
@Data
public class AssistantPlanGroup implements Serializable {

  private Integer id;

  private String name;

  private String rationale;

  private List<String> keywords = new ArrayList<>();

  /**
   * 图库标签方案（当前范围内真实存在的标签/场景/主题/分类）
   */
  private List<String> tags = new ArrayList<>();

  /**
   * 素材覆盖情况，例如「素材充足」「素材较少，已展示全部可用结果」
   */
  private String coverage;

  private List<PictureVO> pictures = new ArrayList<>();

  private static final long serialVersionUID = 1L;
}
