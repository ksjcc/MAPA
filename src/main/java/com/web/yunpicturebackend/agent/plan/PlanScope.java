package com.web.yunpicturebackend.agent.plan;

import java.util.Collections;
import java.util.List;

/**
 * 配图方案/检索的范围。
 *
 * @param spaceId       为空表示公开图库
 * @param folderIds     目录范围（仅空间内有效）
 * @param nullFolderId  是否包含根目录（folderId 为空）的图片
 */
public record PlanScope(Long spaceId, List<Long> folderIds, boolean nullFolderId) {

  public PlanScope {
    folderIds = folderIds == null ? Collections.emptyList() : List.copyOf(folderIds);
  }

  public static PlanScope publicScope() {
    return new PlanScope(null, Collections.emptyList(), false);
  }

  public static PlanScope ofSpace(Long spaceId) {
    return new PlanScope(spaceId, Collections.emptyList(), false);
  }

  public boolean hasFolderIds() {
    return !folderIds.isEmpty();
  }
}
