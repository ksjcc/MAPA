package com.web.yunpicturebackend.model.entity;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

/**
 * 空间分类目录（支持嵌套，类似传统文件夹）
 */
@TableName("space_folder")
@Data
public class SpaceFolder implements Serializable {

  @TableId(type = IdType.ASSIGN_ID)
  private Long id;

  /** 所属空间 id */
  private Long spaceId;

  /** 父目录 id，0 表示空间根目录下的第一级 */
  private Long parentId;

  /** 目录名称 */
  private String name;

  /** 创建用户 id */
  private Long userId;

  private Date createTime;

  private Date updateTime;

  @TableLogic
  private Integer isDelete;

  @TableField(exist = false)
  private static final long serialVersionUID = 1L;
}
