// @ts-ignore
/* eslint-disable */
import request from '@/request'

/**
 * 与配图灵感助手对话 POST /api/assistant/chat
 * 后端完成意图判断 → 路由 → 找图配方案 / 整理方案 / 闲聊
 */
export async function assistantChatUsingPost(
  body: API.AssistantChatRequest,
  options?: { [key: string]: any }
) {
  return request<API.BaseResponseAssistantChatResponse_>('/api/assistant/chat', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    // 内部会串联意图判断、意图扩写与向量检索，超时放宽
    timeout: 120000,
    ...(options || {}),
  })
}

/**
 * 确认执行整理方案 POST /api/assistant/archive/confirm
 */
export async function confirmArchiveUsingPost(
  body: API.ArchiveConfirmRequest,
  options?: { [key: string]: any }
) {
  return request<API.BaseResponseArchiveResult_>('/api/assistant/archive/confirm', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    timeout: 120000,
    ...(options || {}),
  })
}
