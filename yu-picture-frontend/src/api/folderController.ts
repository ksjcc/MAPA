import request from '@/request'

interface FolderListResponse {
  code: number
  data?: API.SpaceFolderVO[]
  message?: string
}

/** 获取空间下的分类目录列表（扁平结构，前端自行建树） */
export async function listFoldersUsingGet(
  params: { spaceId: number | string },
  options?: { [key: string]: any },
) {
  return request<FolderListResponse>('/api/folder/list', {
    method: 'GET',
    params,
    ...(options || {}),
  })
}

/** 新建分类目录（parentId 为 0 时创建在根目录） */
export async function addFolderUsingPost(
  body: API.FolderAddRequest,
  options?: { [key: string]: any },
) {
  return request<API.BaseResponseLong_>('/api/folder/add', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    data: body,
    ...(options || {}),
  })
}

/** 重命名分类目录 */
export async function updateFolderUsingPost(
  body: API.FolderUpdateRequest,
  options?: { [key: string]: any },
) {
  return request<API.BaseResponseBoolean_>('/api/folder/update', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    data: body,
    ...(options || {}),
  })
}

/** 删除分类目录（目录非空时后端会拒绝） */
export async function deleteFolderUsingPost(
  body: API.DeleteRequest,
  options?: { [key: string]: any },
) {
  return request<API.BaseResponseBoolean_>('/api/folder/delete', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    data: body,
    ...(options || {}),
  })
}

/** 移动图片到指定目录（folderId 为空表示移回空间根目录） */
export async function movePictureToFolderUsingPost(
  body: API.FolderMovePictureRequest,
  options?: { [key: string]: any },
) {
  return request<API.BaseResponseBoolean_>('/api/folder/move-picture', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    data: body,
    ...(options || {}),
  })
}
