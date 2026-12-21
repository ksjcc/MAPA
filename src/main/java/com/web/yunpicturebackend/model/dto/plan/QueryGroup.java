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
   * 本组用于召回的词。
   * 注意：这里已经包含了硬约束词（mustInclude），由 {@code IntentParseServiceImpl#normalize} 注入，
   * 不依赖 LLM 是否听话。
   */
  private List<String> keywords = new ArrayList<>();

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
