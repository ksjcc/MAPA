package com.web.yunpicturebackend.agent.plan;

import java.util.List;
import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.web.yunpicturebackend.model.entity.Picture;
import com.web.yunpicturebackend.model.enums.PictureReviewStatusEnum;

/**
 * 方案检索范围在「SQL 条件」和「内存过滤」两处的统一实现，避免两边口径不一致。
 */
public final class PlanScopeSupport {

  private PlanScopeSupport() {
  }

  public static void applyScope(LambdaQueryWrapper<Picture> wrapper, PlanScope scope) {
    if (scope == null) {
      wrapper.isNull(Picture::getSpaceId)
          .eq(Picture::getReviewStatus, PictureReviewStatusEnum.PASS.getValue());
      return;
    }
    if (scope.spaceId() == null) {
      // 未选择工作区时只在公开图库（审核通过）中检索，与现有列表接口保持一致
      wrapper.isNull(Picture::getSpaceId)
          .eq(Picture::getReviewStatus, PictureReviewStatusEnum.PASS.getValue());
      return;
    }
    wrapper.eq(Picture::getSpaceId, scope.spaceId());
    List<Long> folderIds = scope.folderIds();
    if (scope.nullFolderId()) {
      if (!folderIds.isEmpty()) {
        wrapper.and(w -> w.isNull(Picture::getFolderId).or().in(Picture::getFolderId, folderIds));
      } else {
        wrapper.isNull(Picture::getFolderId);
      }
    } else if (!folderIds.isEmpty()) {
      wrapper.in(Picture::getFolderId, folderIds);
    }
  }

  public static boolean matches(Picture picture, PlanScope scope) {
    if (picture == null) {
      return false;
    }
    if (scope == null || scope.spaceId() == null) {
      return picture.getSpaceId() == null
          && Integer.valueOf(PictureReviewStatusEnum.PASS.getValue()).equals(picture.getReviewStatus());
    }
    if (!Objects.equals(scope.spaceId(), picture.getSpaceId())) {
      return false;
    }
    List<Long> folderIds = scope.folderIds();
    Long folderId = picture.getFolderId();
    if (scope.nullFolderId()) {
      return folderId == null || folderIds.contains(folderId);
    }
    if (!folderIds.isEmpty()) {
      return folderIds.contains(folderId);
    }
    return true;
  }
}
