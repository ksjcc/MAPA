// @ts-ignore
/* eslint-disable */
import request from '@/request'

/**
 * 与 AI 智能助手对话 POST /api/agent/chat
 * 助手会调用分析、检索、推荐、归档等工具，返回自然语言结果
 */
export async function agentChatUsingPost(
  body: API.AgentRequest,
  options?: { [key: string]: any }
) {
  return request<API.BaseResponseString_>('/api/agent/chat', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    // Agent 内部会串行调用 LLM 与向量检索，超时放宽
    timeout: 120000,
    ...(options || {}),
  })
}
