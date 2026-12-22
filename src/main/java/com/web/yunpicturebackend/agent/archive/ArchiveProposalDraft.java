package com.web.yunpicturebackend.agent.archive;

import java.util.List;
import java.util.Map;

/**
 * LLM 生成的整理方案草稿。
 *
 * @param categoryDimension 分类维度，例如「颜色」「主题」
 * @param categories        分类标准，来自用户要求或由 LLM 结合标签归纳
 * @param assignments       pictureId -> 目标分类；未命中表示标签不足、不调整
 */
public record ArchiveProposalDraft(
    String categoryDimension,
    List<String> categories,
    Map<Long, String> assignments) {
}
