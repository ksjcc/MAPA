<template>
  <div class="picture-upload">
    <a-upload
      class="dropzone"
      :class="{ 'has-image': !!picture?.url }"
      list-type="picture-card"
      :show-upload-list="false"
      :custom-request="handleUpload"
      :before-upload="beforeUpload"
      accept="image/jpeg,image/png"
    >
      <!-- 已有图片：预览 + 悬浮替换 -->
      <div v-if="picture?.url" class="preview">
        <img :src="picture.url" alt="已上传图片" />
        <div class="preview__mask">
          <loading-outlined v-if="loading" />
          <template v-else>
            <span class="preview__icon"><ReloadOutlined /></span>
            <span class="preview__text">点击替换图片</span>
          </template>
        </div>
      </div>

      <!-- 空状态：拖拽区 -->
      <div v-else class="placeholder">
        <span class="placeholder__halo">
          <loading-outlined v-if="loading" />
          <CloudUploadOutlined v-else />
        </span>
        <span class="placeholder__title">
          {{ loading ? '正在上传…' : '点击或拖拽图片到这里' }}
        </span>
        <span class="placeholder__desc">支持 JPG / PNG，单张不超过 2MB</span>
        <span class="placeholder__chips">
          <span class="chip chip--ghost">识别图片主题</span>
          <span class="chip chip--ghost">提取图中文字</span>
          <span class="chip chip--ghost">方便日后查找</span>
        </span>
      </div>
    </a-upload>
  </div>
</template>

<script lang="ts" setup>
import { ref } from 'vue'
import {
  CloudUploadOutlined,
  LoadingOutlined,
  ReloadOutlined,
} from '@ant-design/icons-vue'
import type { UploadProps } from 'ant-design-vue'
import { message } from 'ant-design-vue'
import { uploadPictureUsingPost } from '@/api/pictureController.ts'

interface Props {
  picture?: API.PictureVO
  spaceId?: number | string
  folderId?: number | string
  onSuccess?: (newPicture: API.PictureVO) => void
}

const props = defineProps<Props>()
const loading = ref<boolean>(false)

// 上传
const handleUpload = async ({ file }: any) => {
  loading.value = true
  try {
    const params: API.PictureUploadRequest = props.picture ? { id: props.picture.id } : {}
    params.spaceId = props.spaceId
    params.folderId = props.folderId
    const res = await uploadPictureUsingPost(params, {}, file)
    if (res.data.code === 0 && res.data.data) {
      message.success('图片上传成功')
      props.onSuccess?.(res.data.data)
    } else {
      message.error('图片上传失败，' + res.data.message)
    }
  } catch (error: any) {
    message.error('图片上传失败，' + error.message)
  }
  loading.value = false
}

// 上传前校验
const beforeUpload = (file: NonNullable<UploadProps['fileList']>[number]) => {
  const isJpgOrPng = file.type === 'image/jpeg' || file.type === 'image/png'
  if (!isJpgOrPng) {
    message.error('不支持该格式，推荐 JPG 或 PNG')
  }
  const isLt2M = (file.size ?? 0) / 1024 / 1024 < 2
  if (!isLt2M) {
    message.error('不能上传超过 2MB 的图片')
  }
  return isJpgOrPng && isLt2M
}
</script>

<style scoped>
.picture-upload :deep(.dropzone) {
  display: block;
  width: 100%;
}

.picture-upload :deep(.ant-upload.ant-upload-select) {
  width: 100% !important;
  height: auto !important;
  margin: 0 !important;
  border-radius: var(--r-l);
  border: 1px dashed rgba(52, 125, 112, 0.36);
  background: linear-gradient(160deg, #fffefa, rgba(52, 125, 112, 0.06));
  transition: all var(--dur-2) var(--ease);
  overflow: hidden;
}

.picture-upload :deep(.ant-upload.ant-upload-select:hover) {
  border-color: var(--brand-1);
  background: linear-gradient(160deg, #fffefa, rgba(139, 195, 180, 0.12));
  box-shadow: 0 0 0 4px rgba(139, 195, 180, 0.12);
}

.picture-upload :deep(.dropzone.has-image .ant-upload.ant-upload-select) {
  border-style: solid;
  border-color: var(--line-glass);
  background: rgba(19, 26, 66, 0.03);
}

/* 空状态 */
.placeholder {
  display: grid;
  place-items: center;
  gap: 8px;
  padding: 44px 20px 40px;
  text-align: center;
}

.placeholder__halo {
  width: 64px;
  height: 64px;
  display: grid;
  place-items: center;
  border-radius: 3px;
  background: var(--grad-brand);
  color: #fff;
  font-size: 26px;
  box-shadow: 0 14px 28px -18px rgba(52, 125, 112, 0.24);
  animation: pulse-glow 3.4s ease-in-out infinite;
  margin-bottom: 6px;
}

.placeholder__title {
  font-size: 15px;
  font-weight: 750;
  color: var(--ink-1);
}

.placeholder__desc {
  font-size: 12.5px;
  color: var(--ink-4);
}

.placeholder__chips {
  display: flex;
  gap: 6px;
  margin-top: 10px;
  flex-wrap: wrap;
  justify-content: center;
}

/* 预览 */
.preview {
  position: relative;
  display: grid;
  place-items: center;
  padding: 12px;
  min-height: 260px;
}

.preview img {
  max-width: 100%;
  max-height: 460px;
  border-radius: var(--r-m);
  box-shadow: 0 24px 50px -30px rgba(28, 26, 80, 0.6);
}

.preview__mask {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: #fff;
  background: linear-gradient(180deg, rgba(15, 21, 51, 0.15), rgba(15, 21, 51, 0.6));
  opacity: 0;
  transition: opacity var(--dur-2) var(--ease);
  font-size: 13px;
  font-weight: 650;
}

.preview:hover .preview__mask {
  opacity: 1;
}

.preview__icon {
  width: 44px;
  height: 44px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.2);
  border: 1px solid rgba(255, 255, 255, 0.4);
  font-size: 18px;
}
</style>
