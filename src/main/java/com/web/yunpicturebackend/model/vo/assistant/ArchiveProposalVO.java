package com.web.yunpicturebackend.model.vo.assistant;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import lombok.Data;

/**
 * 归档方案：只包含分类预览，确认前不会修改任何图片数据。
 */
@Data
public class ArchiveProposalVO implements Serializable {

  private String proposalId;

  private Long spaceId;

  private String userRequirement;

  private String categoryDimension;

  private List<String> categories = new ArrayList<>();

  private Integer totalPictures;

  /**
   * 目标分类 -> 图片数量
   */
  private Map<String, Long> categorySummary = new LinkedHashMap<>();

  private List<ArchiveProposalItemVO> items = new ArrayList<>();

  /**
   * 方案过期时间戳（毫秒），过期后需要重新生成
   */
  private Long expireAt;

  private static final long serialVersionUID = 1L;
}
