package com.web.yunpicturebackend.model.dto.folder;

import java.io.Serializable;

import lombok.Data;

@Data
public class FolderMovePictureRequest implements Serializable {

  /** 图片 id */
  private Long pictureId;

  /** 目标目录 id，null 表示移回空间根目录 */
  private Long folderId;

  private static final long serialVersionUID = 1L;
}
