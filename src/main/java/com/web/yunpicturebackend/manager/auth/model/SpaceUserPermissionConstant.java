package com.web.yunpicturebackend.manager.auth.model;

/**
 * 空间成员权限常量
 */
public interface SpaceUserPermissionConstant {

  /**
   * 空间用户管理权限
   */
  String SPACE_USER_MANAGE = "spaceUser:manage";

  /**
   * 编辑空间信息权限（如重命名空间）
   */
  String SPACE_EDIT = "space:edit";

  /**
   * 查看空间分析权限
   */
  String SPACE_ANALYZE = "space:analyze";

  /**
   * 管理空间分类目录权限
   */
  String FOLDER_MANAGE = "folder:manage";

  /**
   * 图片查看权限
   */
  String PICTURE_VIEW = "picture:view";

  /**
   * 图片上传权限
   */
  String PICTURE_UPLOAD = "picture:upload";

  /**
   * 图片编辑权限
   */
  String PICTURE_EDIT = "picture:edit";

  /**
   * 图片删除权限
   */
  String PICTURE_DELETE = "picture:delete";
}
