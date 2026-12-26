package com.web.yunpicturebackend.agent.plan;

import java.io.Serializable;

/**
 * 提供给审美策展 Agent 评审的候选图片摘要。
 * 只放 AI 标签、描述、颜色、场景等已有字段，不把原始图片二进制或大 URL 塞进提示词。
 */
public record CurationCandidate(
    Long id,
    String name,
    String description,
    String tags,
    String aiTags,
    String aiColors,
    String aiTheme,
    String aiScene,
    String picColor,
    String matchReason) implements Serializable {

  private static final long serialVersionUID = 1L;
}
