package com.web.yunpicturebackend.Service;

import java.util.List;

import com.web.yunpicturebackend.agent.plan.PlanScope;
import com.web.yunpicturebackend.model.dto.plan.PlanSearchRequest;
import com.web.yunpicturebackend.model.dto.plan.SearchIntent;
import com.web.yunpicturebackend.model.entity.User;
import com.web.yunpicturebackend.model.vo.assistant.AssistantPlanGroup;
import com.web.yunpicturebackend.model.vo.plan.PlanSearchResponse;

/**
 * 配图方案统一引擎：规则/Jev 需求理解 → 词典骨架 → 文本 LLM 补标签 →
 * 代码校验 → 标签初筛 + 向量兜底 → 已有 AI 字段排序。
 * <p>
 * 配图灵感助手、/plan/parse、智能搜索页、空间详情页都走这里，避免多套方案逻辑不一致。
 */
public interface PicturePlanService {

  /**
   * 只生成方案，不执行检索（/plan/parse 调试用）。
   */
  SearchIntent plan(String rawQuery, PlanScope scope, User loginUser);

  /**
   * 按已有方案执行检索并返回分组图片。
   */
  List<AssistantPlanGroup> execute(SearchIntent intent, PlanScope scope, User loginUser);

  /**
   * 生成方案并执行检索（/plan/search、智能搜索页、空间详情页使用）。
   */
  PlanSearchResponse search(PlanSearchRequest request, User loginUser);
}
