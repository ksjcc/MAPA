// @ts-ignore
/* eslint-disable */
import request from '@/request'

/**
 * 解析检索意图 POST /api/plan/parse
 * 把一句自然语言需求解析成统一中间表示（mustInclude / groups / keywords）
 */
export async function parseIntentUsingPost(
  body: API.IntentParseRequest,
  options?: { [key: string]: any }
) {
  return request<API.BaseResponseSearchIntent_>('/api/plan/parse', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    // 方案生成会串行调用 Jev 与文本大模型，超时放宽
    timeout: 120000,
    ...(options || {}),
  })
}

/**
 * 生成并执行配图方案 POST /api/plan/search
 * 标签方案 → 标签初筛 → 向量兜底 → 已有 AI 字段排序，返回分组图片
 */
export async function searchPlanUsingPost(
  body: API.PlanSearchRequest,
  options?: { [key: string]: any }
) {
  return request<API.BaseResponsePlanSearchResponse_>('/api/plan/search', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    timeout: 120000,
    ...(options || {}),
  })
}
