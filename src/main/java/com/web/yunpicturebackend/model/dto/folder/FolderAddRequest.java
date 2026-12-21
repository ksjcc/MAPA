package com.web.yunpicturebackend.model.dto.folder;

import java.io.Serializable;

import lombok.Data;

@Data
public class FolderAddRequest implements Serializable {

  /** 所属空间 id */
  private Long spaceId;

  /** 父目录 id，0 表示根目录 */
  private Long parentId;

  /** 目录名称 */
  private String name;

  private static final long serialVersionUID = 1L;
}
