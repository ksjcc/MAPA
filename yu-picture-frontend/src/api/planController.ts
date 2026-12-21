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
    ...(options || {}),
  })
}
