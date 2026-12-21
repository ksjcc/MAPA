<template>
  <div class="url-picture-upload">
    <div class="url-bar">
      <a-input
        v-model:value="fileUrl"
        size="large"
        class="url-input"
        placeholder="粘贴图片地址，例如 https://example.com/picture.jpg"
        allow-clear
        @press-enter="handleUpload"
      >
        <template #prefix><LinkOutlined /></template>
      </a-input>
      <a-button type="primary" size="large" :loading="loading" class="url-btn" @click="handleUpload">
        抓取图片
      </a-button>
    </div>

    <div v-if="picture?.url" class="url-preview">
      <img :src="picture.url" alt="已抓取图片" />
      <div class="url-preview__badge">
        <CheckCircleFilled /> 已抓取
      </div>
    </div>
    <div v-else class="url-placeholder">
      <span class="url-placeholder__icon"><GlobalOutlined /></span>
      <b>支持远程 URL 直接入库</b>
      <span>粘贴图片地址，将网络图片快速收藏到图库</span>
    </div>
  </div>
</template>

<script lang="ts" setup>
import { ref } from 'vue'
import { message } from 'ant-design-vue'
import {
  CheckCircleFilled,
  GlobalOutlined,
  LinkOutlined,
} from '@ant-design/icons-vue'
import { uploadPictureByUrlUsingPost } from '@/api/pictureController.ts'

interface Props {
  picture?: API.PictureVO
  spaceId?: number | string
  folderId?: number | string
  onSuccess?: (newPicture: API.PictureVO) => void
}

const props = defineProps<Props>()
const fileUrl = ref<string>()
const loading = ref<boolean>(false)

const handleUpload = async () => {
  if (!fileUrl.value) {
    message.warning('请先填写图片地址')
    return
  }
  loading.value = true
  try {
    const params: API.PictureUploadRequest = { fileUrl: fileUrl.value }
    params.spaceId = props.spaceId
    params.folderId = props.folderId
    if (props.picture) {
      params.id = props.picture.id
    }
    const res = await uploadPictureByUrlUsingPost(params)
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
</script>

<style scoped>
.url-picture-upload {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.url-bar {
  display: flex;
  gap: 10px;
}

.url-input {
  flex: 1;
  border-radius: var(--r-pill) !important;
  padding-inline: 16px !important;
}

.url-btn {
  border-radius: var(--r-pill) !important;
  padding-inline: 22px !important;
}

.url-preview {
  position: relative;
  display: grid;
  place-items: center;
  padding: 12px;
  border-radius: var(--r-l);
  background: rgba(19, 26, 66, 0.03);
  border: 1px solid var(--line-glass);
  min-height: 240px;
}

.url-preview img {
  max-width: 100%;
  max-height: 420px;
  border-radius: var(--r-m);
  box-shadow: 0 24px 50px -30px rgba(28, 26, 80, 0.6);
}

.url-preview__badge {
  position: absolute;
  top: 12px;
  left: 12px;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 10px;
  border-radius: 2px;
  background: rgba(255, 255, 255, 0.9);
  color: #15803d;
  font-size: 11px;
  font-weight: 700;
  box-shadow: var(--shadow-s);
}

.url-placeholder {
  display: grid;
  place-items: center;
  gap: 6px;
  padding: 42px 20px;
  text-align: center;
  border-radius: var(--r-l);
  border: 1px dashed rgba(52, 125, 112, 0.32);
  background: linear-gradient(160deg, #fffefa, rgba(52, 125, 112, 0.06));
  color: var(--ink-3);
  font-size: 12.5px;
}

.url-placeholder__icon {
  width: 56px;
  height: 56px;
  display: grid;
  place-items: center;
  border-radius: 3px;
  background: var(--grad-cool);
  color: #fff;
  font-size: 24px;
  box-shadow: 0 16px 30px -18px rgba(34, 211, 238, 0.9);
  margin-bottom: 6px;
}

.url-placeholder b {
  color: var(--ink-1);
  font-size: 14px;
}

@media (max-width: 560px) {
  .url-bar {
    flex-direction: column;
  }
}
</style>
