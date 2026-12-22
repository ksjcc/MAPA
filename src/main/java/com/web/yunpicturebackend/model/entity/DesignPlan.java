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
 * 设计方案库：用户从配图方案回复中保存下来的整套方案快照。
 */
@TableName("design_plan")
@Data
public class DesignPlan implements Serializable {

  @TableId(type = IdType.ASSIGN_ID)
  private Long id;

  /**
   * 保存该方案的用户 id
   */
  private Long userId;

  /**
   * 方案标题（默认取用户原始需求）
   */
  private String title;

  /**
   * 用户原始需求
   */
  private String query;

  /**
   * 助手回复的文字说明
   */
  private String summary;

  /**
   * 方案来源（JEV_DICTIONARY / RULE_DICTIONARY_LLM / ...）
   */
  private String planSource;

  /**
   * 检索范围空间 id；为空表示公共图库
   */
  private Long spaceId;

  /**
   * 方案组数
   */
  private Integer groupCount;

  /**
   * 方案内图片总数
   */
  private Integer pictureCount;

  /**
   * 方案分组快照（AssistantPlanGroup 列表的 JSON）
   */
  private String groupsJson;

  private Date createTime;

  private Date updateTime;

  @TableLogic
  private Integer isDelete;

  @TableField(exist = false)
  private static final long serialVersionUID = 1L;
}
