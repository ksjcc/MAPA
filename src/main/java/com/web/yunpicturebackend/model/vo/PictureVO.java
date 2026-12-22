package com.web.yunpicturebackend.model.vo;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.BeanUtils;

import com.web.yunpicturebackend.model.entity.Picture;

import cn.hutool.json.JSONUtil;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 视图上传成功后传送给前端的响应体
 */
@Data
public class PictureVO {

  /**
   * id
   */
  private Long id;

  /**
   * 图片 url
   */
  private String url;

  /**
   * 缩略图 url
   */
  private String thumbnailUrl;

  /**
   * 图片名称
   */
  private String name;

  /**
   * 简介
   */
  private String introduction;

  /**
   * 标签
   */
  private List<String> tags;

  /**
   * 分类
   */
  private String category;

  /**
   * 文件体积
   */
  private Long picSize;

  /**
   * 图片宽度
   */
  private Integer picWidth;

  /**
   * 图片高度
   */
  private Integer picHeight;

  /**
   * 图片比例
   */
  private Double picScale;

  /**
   * 图片格式
   */
  private String picFormat;

  /**
   * 图片主色调
   */
  private String picColor;

  /**
   * AI OCR 文本
   */
  private String aiOcrText;

  /**
   * AI 分析的一句话描述（null 表示尚未完成分析）
   */
  private String aiDescription;

  /**
   * AI 标签（JSON 数组字符串）
   */
  private String aiTags;

  /**
   * AI 识别场景
   */
  private String aiScene;

  /**
   * AI 识别主题
   */
  private String aiTheme;

  /**
   * AI 识别颜色（JSON 数组字符串）
   */
  private String aiColors;

  /**
   * 用户 id
   */
  private Long userId;

  public Long getUserId() {
    return userId;
  }

  /**
   * 空间 id
   */
  private Long spaceId;

  /**
   * 分类目录 id
   */
  private Long folderId;

  /**
   * 创建时间
   */
  private Date createTime;

  /**
   * 编辑时间
   */
  private Date editTime;

  /**
   * 更新时间
   */
  private Date updateTime;

  /**
   * 创建用户信息
   */
  private UserVO user;

  public void setUser(UserVO user) {
    this.user = user;
  }

  /**
   * 权限列表
   */
  private List<String> permissionList = new ArrayList<>();

  /**
   * 配图方案匹配理由（仅方案/助手检索结果填充，由已有 AI 分析字段和标签命中生成）
   */
  private String matchReason;

  public void setPermissionList(List<String> permissionList) {
    this.permissionList = permissionList;
  }

  private static final long serialVersionUID = 1L;

  public static PictureVO objToVo(Picture picture) {
    if (picture == null) {
      return null;
    }
    PictureVO pictureVO = new PictureVO();
    BeanUtils.copyProperties(picture, pictureVO);
    // 类型不同，需要转换
    pictureVO.setTags(JSONUtil.toList(picture.getTags(), String.class));
    return pictureVO;
  }
}
