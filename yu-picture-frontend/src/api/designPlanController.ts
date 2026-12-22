/* eslint-disable */
import request from '@/request'

/**
 * 保存配图方案到设计方案库 POST /api/design-plan/save
 */
export async function saveDesignPlanUsingPost(
  body: API.DesignPlanSaveRequest,
  options?: { [key: string]: any },
) {
  return request<API.BaseResponseLong_>('/api/design-plan/save', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    ...(options || {}),
  })
}

/**
 * 分页查询我的设计方案 POST /api/design-plan/list
 */
export async function pageDesignPlanUsingPost(
  body: API.DesignPlanQueryRequest,
  options?: { [key: string]: any },
) {
  return request<API.BaseResponsePageDesignPlanVO_>('/api/design-plan/list', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    ...(options || {}),
  })
}

/**
 * 查看设计方案详情 GET /api/design-plan/get
 */
export async function getDesignPlanUsingGet(
  params: { id?: number | string },
  options?: { [key: string]: any },
) {
  return request<API.BaseResponseDesignPlanVO_>('/api/design-plan/get', {
    method: 'GET',
    params,
    ...(options || {}),
  })
}

/**
 * 删除设计方案 POST /api/design-plan/delete
 */
export async function deleteDesignPlanUsingPost(
  body: API.DeleteRequest,
  options?: { [key: string]: any },
) {
  return request<API.BaseResponseBoolean_>('/api/design-plan/delete', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    ...(options || {}),
  })
}
