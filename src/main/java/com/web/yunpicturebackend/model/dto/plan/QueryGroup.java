package com.web.yunpicturebackend.model.dto.plan;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import lombok.Data;

/**
 * 检索分组：一个检索组代表一种"呈现方向"。
 * <p>
 * 例如用户说"秋天氛围配图，要有咖啡和围巾"，可以产出两组：
 * 「温暖特写」keywords=["咖啡","围巾","咖啡杯特写"]、
 * 「生活场景」keywords=["咖啡","围巾","咖啡馆"]。
 * <p>
 * 两组都满足硬约束，但视觉呈现不同，给用户选择空间。
 */
@Data
public class QueryGroup implements Serializable {

  /**
   * 组序号，从 1 开始（由服务端统一编号，不信任 LLM 输出）
   */
  private Integer id;

  /**
   * 组名，例如"温暖特写""萧瑟秋意"
   */
  private String name;

  /**
   * 本组用于关键词/文本召回的短词（软信号，不直接作为硬过滤条件）。
   * 硬约束单独放在 SearchIntent#mustInclude / mustExclude 里，由规则层识别。
   */
  private List<String> keywords = new ArrayList<>();

  /**
   * 图库标签方案：只能使用当前检索范围真实存在的标签/场景/主题/分类词。
   * 用于标签初筛；匹配不到词表的概念只留在 keywords 里，走向量召回。
   */
  private List<String> tags = new ArrayList<>();

  /**
   * 图片审美搭配 Skill 的核心主体锚点：该方向的候选图片必须同时命中全部锚点。
   * 例如分组「儿童与动物共处」的 anchors=["儿童","动物"]，只命中「动物」的图片会被过滤。
   * 为空表示不启用主体组合门禁（普通氛围/风格方向）。
   */
  private List<String> anchors = new ArrayList<>();

  /**
   * 为什么这么分组，用于前端展示和调试
   */
  private String rationale;

  /**
   * 运行时回填：本组检索到的图片 id
   */
  private List<Long> pictureIds = new ArrayList<>();

  /**
   * 运行时回填：素材覆盖情况，例如"充足" / "素材不足，已放宽条件"
   */
  private String coverage;

  private static final long serialVersionUID = 1L;
}
