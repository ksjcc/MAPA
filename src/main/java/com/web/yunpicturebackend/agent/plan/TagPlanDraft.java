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
    List<GroupDraft> groups,
    CurationBrief curation) {

  public TagPlanDraft(String intent, String semanticQuery, String mood, List<String> softKeywords,
      List<GroupDraft> groups) {
    this(intent, semanticQuery, mood, softKeywords, groups, CurationBrief.empty());
  }

  public record GroupDraft(
      String name,
      String rationale,
      List<String> keywords,
      List<String> tags) {
  }
}
