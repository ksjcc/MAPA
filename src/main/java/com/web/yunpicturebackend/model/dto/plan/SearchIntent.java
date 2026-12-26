package com.web.yunpicturebackend.model.dto.plan;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import com.web.yunpicturebackend.agent.plan.CurationBrief;

import lombok.Data;

/**
 * 统一中间表示（IR）：LLM 归一化的产物。
 * <p>
 * 设计要点：<b>LLM 是中转站，不是路由器</b>。
 * 无论用户输入是模糊的（"秋天氛围"）还是明确的（"咖啡、围巾"），
 * 都走同一条链路、产出同一种结构，下游执行器只有一套代码。
 * <p>
 * 关键区分：
 * <ul>
 *   <li>{@code mustInclude} —— 用户<b>原话点名</b>的要素，硬约束，结果必须满足，
 *       LLM 不得增删改，服务端还会强制注入到每个 group 的 keywords 里</li>
 *   <li>{@code softKeywords} —— LLM 补充的相关词，软约束，只影响排序不强制</li>
 * </ul>
 */
@Data
public class SearchIntent implements Serializable {

  /**
   * 原始用户输入，原样保留
   */
  private String rawQuery;

  /**
   * 一句话复述用户需求，回显给用户确认
   */
  private String intent;

  /**
   * 硬约束：用户明确点名的要素，例如 ["咖啡", "围巾"]
   */
  private List<String> mustInclude = new ArrayList<>();

  /**
   * 硬排除：用户明确不要的要素，例如"不要人物" -> ["人物"]
   */
  private List<String> mustExclude = new ArrayList<>();

  /**
   * 氛围/风格描述，可为空字符串
   */
  private String mood;

  /**
   * 给向量/全文语义检索使用的自然语言查询（可由文本大模型改写，失败时为原始输入）。
   * 注意：它只用于语义召回，不允许作为 SQL LIKE 的整句关键词。
   */
  private String semanticQuery;

  /**
   * 软关键词：LLM 补充的、可选的相关具象名词
   */
  private List<String> softKeywords = new ArrayList<>();

  /**
   * 图片审美搭配 Brief：主题、视觉风格、正向线索与负向漂移示例。
   * 供审美策展 Agent 判断候选图片是否主题跑偏、是否互相搭配。
   */
  private CurationBrief curation = CurationBrief.empty();

  /**
   * 检索分组，数量由输入的"具体度"决定：模糊 3~4 组、部分明确 2 组、完全明确 1 组
   */
  private List<QueryGroup> groups = new ArrayList<>();

  /**
   * 展开度：NONE（不展开）/ PARTIAL（部分展开）/ FULL（充分展开）。
   * 仅用于观测和调试，不参与检索逻辑。
   */
  private String expandLevel = "NONE";

  /**
   * 是否为降级结果：LLM 解析失败时，退化为"直接用原始输入检索"
   */
  private Boolean fallback = false;

  /**
   * 意图类别：FIND（直接找图，如「找一张苹果的图片」）/ SEARCH（配图方案，多组方向）/
   * ANALYZE（按描述找图配方案，与 SEARCH 共用执行链路）/ ARCHIVE（整理）/ CHITCHAT（闲聊）。
   * <p>
   * 由判断层（Jev + 规则强化）给出，供上层做工具路由；只走纯 LLM 解析时保持默认值 SEARCH。
   */
  private String task = "SEARCH";

  /**
   * {@link #task} 的判定概率，0~1。
   * <p>
   * 为 null 表示这次没有经过判断层（纯 LLM 路径或判断失败降级）。
   * 上层可以据此决定「路由要不要再问一次用户」。
   */
  private Double taskProbability;

  /**
   * 本次结果是怎么来的，仅用于观测和调试：
   * <ul>
   *   <li>{@code JEV_DICTIONARY} —— 判断命中 + 词典直出，没调 LLM（快路径）</li>
   *   <li>{@code JEV_ROUTE} —— 判断为非检索任务，直接给出路由</li>
   *   <li>{@code LLM} —— LLM 扩写（含 Jev 判断后仍需要扩写的情况）</li>
   *   <li>{@code FALLBACK} —— 全线失败，直接用原文检索</li>
   * </ul>
   */
  private String planSource = "LLM";

  /**
   * 便捷方法：所有组的关键词去重合并，供调试和打日志使用
   */
  public List<String> allKeywords() {
    List<String> all = new ArrayList<>(mustInclude == null ? List.of() : mustInclude);
    if (groups != null) {
      for (QueryGroup group : groups) {
        if (group == null || group.getKeywords() == null) {
          continue;
        }
        for (String keyword : group.getKeywords()) {
          if (!all.contains(keyword)) {
            all.add(keyword);
          }
        }
      }
    }
    return all;
  }

  private static final long serialVersionUID = 1L;
}
