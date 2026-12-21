package com.web.yunpicturebackend.model.vo;

import java.io.Serializable;
import java.util.Date;

import lombok.Data;

@Data
public class SpaceFolderVO implements Serializable {

  private Long id;

  private Long spaceId;

  private Long parentId;

  private String name;

  private Long userId;

  /** 当前目录下的图片数量 */
  private Long pictureCount;

  private Date createTime;

  private Date updateTime;

  private static final long serialVersionUID = 1L;
}
