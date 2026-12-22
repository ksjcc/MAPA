package com.web.yunpicturebackend.agent.plan;

import java.util.List;

/**
 * 文本大模型补充出的标签方案草稿（尚未经过代码校验）。
 */
public record TagPlanDraft(
    String intent,
    String semanticQuery,
    String mood,
    List<String> softKeywords,
    List<GroupDraft> groups) {

  public record GroupDraft(
      String name,
      String rationale,
      List<String> keywords,
      List<String> tags,
      List<String> anchors) {

    public GroupDraft(String name, String rationale, List<String> keywords, List<String> tags) {
      this(name, rationale, keywords, tags, List.of());
    }
  }
}
