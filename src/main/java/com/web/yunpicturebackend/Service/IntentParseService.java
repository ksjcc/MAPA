package com.web.yunpicturebackend.Service;

import com.web.yunpicturebackend.model.dto.plan.SearchIntent;

/**
 * 检索意图解析服务：把用户的自然语言需求归一化成 {@link SearchIntent}。
 * <p>
 * 这是"LLM 作为中转站"的唯一入口。上层不需要判断输入是模糊还是明确，
 * 统一调用 {@link #parse(String)} 即可，具体展开成几组由 LLM 决定。
 */
public interface IntentParseService {

  /**
   * 解析用户输入为结构化检索意图。
   * <p>
   * 该方法<b>不会抛异常</b>：LLM 超时、返回非法 JSON、内容为空等情况下，
   * 都会降级为"单组直接检索"（{@code fallback=true}），保证上层链路不中断。
   *
   * @param rawQuery 用户原始输入，例如"我需要一些秋天氛围的图片包括咖啡，围巾"
   * @return 归一化后的检索意图，保证 groups 非空
   */
  SearchIntent parse(String rawQuery);
}
