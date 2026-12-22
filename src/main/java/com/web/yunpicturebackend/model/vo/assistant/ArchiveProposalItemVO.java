package com.web.yunpicturebackend.model.vo.assistant;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import lombok.Data;

/**
 * 归档方案中的单张图片预览。
 */
@Data
public class ArchiveProposalItemVO implements Serializable {

  private Long pictureId;

  private String pictureName;

  private String pictureUrl;

  /**
   * 图片当前标签（用户标签 + AI 标签去重）
   */
  private List<String> tags = new ArrayList<>();

  private String currentCategory;

  /**
   * LLM 依据标签给出的目标分类；为空表示无法判断、不调整
   */
  private String targetCategory;

  private static final long serialVersionUID = 1L;
}
