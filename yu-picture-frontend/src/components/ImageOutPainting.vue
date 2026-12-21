<template>
  <a-modal
    class="image-out-painting"
    v-model:open="visible"
    title="AI 扩图"
    :width="880"
    :footer="false"
    centered
    @cancel="closeModal"
  >
    <div class="outpainting">
      <div class="outpainting__grid">
        <div class="outpainting__pane">
          <div class="outpainting__label">原始图片</div>
          <div class="outpainting__frame">
            <img v-if="picture?.url" :src="picture.url" :alt="picture?.name" />
          </div>
        </div>
        <div class="outpainting__pane">
          <div class="outpainting__label">
            扩图结果
            <span v-if="taskId" class="chip chip--ghost">生成中…</span>
            <span v-else-if="resultImageUrl" class="chip chip--grad">已完成</span>
          </div>
          <div class="outpainting__frame">
            <img v-if="resultImageUrl" :src="resultImageUrl" :alt="picture?.name" />
            <div v-else class="outpainting__empty">
              <span class="outpainting__empty-icon"><FullscreenOutlined /></span>
              <span>{{ taskId ? '正在生成，请稍候…' : '点击下方按钮开始扩图' }}</span>
            </div>
          </div>
        </div>
      </div>

      <div class="outpainting__actions">
        <span class="outpainting__hint">
          <InfoCircleOutlined />
          扩图会按 2 倍画布向四周延伸，生成过程约需 10~30 秒
        </span>
        <div class="outpainting__buttons">
          <a-button type="primary" ghost :loading="!!taskId" @click="createTask">
            <template #icon><ThunderboltOutlined /></template>
            生成图片
          </a-button>
          <a-button v-if="resultImageUrl" type="primary" :loading="uploadLoading" @click="handleUpload">
            应用结果
          </a-button>
        </div>
      </div>
    </div>
  </a-modal>
</template>

<script lang="ts" setup>
import { ref } from 'vue'
import { message } from 'ant-design-vue'
import {
  FullscreenOutlined,
  InfoCircleOutlined,
  ThunderboltOutlined,
} from '@ant-design/icons-vue'
import {
  createPictureOutPaintingTaskUsingPost,
  getPictureOutPaintingTaskUsingGet,
  uploadPictureByUrlUsingPost,
} from '@/api/pictureController.ts'

interface Props {
  picture?: API.PictureVO
  spaceId?: number | string
  onSuccess?: (newPicture: API.PictureVO) => void
}

const props = defineProps<Props>()

const resultImageUrl = ref<string>('')
const taskId = ref<string>()

// 创建任务
const createTask = async () => {
  if (!props.picture?.id) {
    return
  }
  const res = await createPictureOutPaintingTaskUsingPost({
    pictureId: props.picture.id,
    parameters: {
      xScale: 2,
      yScale: 2,
    },
  })
  if (res.data.code === 0 && res.data.data) {
    message.success('创建任务成功，请耐心等待')
    taskId.value = res.data.data.output?.taskId
    startPolling()
  } else {
    message.error('创建扩图任务失败，' + res.data.message)
  }
}

// 轮询定时器
let pollingTimer: ReturnType<typeof setInterval> | undefined

const startPolling = () => {
  if (!taskId.value) {
    return
  }
  pollingTimer = setInterval(async () => {
    try {
      const res = await getPictureOutPaintingTaskUsingGet({ taskId: taskId.value })
      if (res.data.code === 0 && res.data.data) {
        const taskResult = res.data.data.output
        if (!taskResult) {
          return
        }
        if (taskResult.taskStatus === 'SUCCEEDED') {
          message.success('扩图任务执行成功')
          resultImageUrl.value = taskResult.outputImageUrl ?? ''
          clearPolling()
        } else if (taskResult.taskStatus === 'FAILED') {
          message.error('扩图任务执行失败')
          clearPolling()
        }
      }
    } catch (error: any) {
      message.error('扩图任务轮询失败，' + (error?.message ?? '网络异常'))
      clearPolling()
    }
  }, 3000)
}

const clearPolling = () => {
  if (pollingTimer) {
    clearInterval(pollingTimer)
    pollingTimer = undefined
    taskId.value = undefined
  }
}

// 上传结果
const uploadLoading = ref(false)

const handleUpload = async () => {
  uploadLoading.value = true
  try {
    const params: API.PictureUploadRequest = {
      fileUrl: resultImageUrl.value,
      spaceId: props.spaceId,
    }
    if (props.picture) {
      params.id = props.picture.id
    }
    const res = await uploadPictureByUrlUsingPost(params)
    if (res.data.code === 0 && res.data.data) {
      message.success('图片上传成功')
      props.onSuccess?.(res.data.data)
      closeModal()
    } else {
      message.error('图片上传失败，' + res.data.message)
    }
  } catch (error: any) {
    message.error('图片上传失败，' + (error?.message ?? '网络异常'))
  }
  uploadLoading.value = false
}

// 是否可见
const visible = ref(false)

const openModal = () => {
  visible.value = true
}

const closeModal = () => {
  visible.value = false
  clearPolling()
}

defineExpose({ openModal })
</script>

<style scoped>
.outpainting {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.outpainting__grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
}

.outpainting__pane {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
}

.outpainting__label {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  font-weight: 750;
  letter-spacing: 0.04em;
  color: var(--ink-3);
}

.outpainting__frame {
  display: grid;
  place-items: center;
  min-height: 260px;
  padding: 10px;
  border-radius: var(--r-m);
  background: rgba(19, 26, 66, 0.03);
  border: 1px dashed var(--line-strong);
  overflow: hidden;
}

.outpainting__frame img {
  max-width: 100%;
  max-height: 360px;
  border-radius: var(--r-s);
  box-shadow: 0 20px 40px -28px rgba(28, 26, 80, 0.6);
}

.outpainting__empty {
  display: grid;
  place-items: center;
  gap: 8px;
  color: var(--ink-4);
  font-size: 12px;
  text-align: center;
}

.outpainting__empty-icon {
  width: 48px;
  height: 48px;
  display: grid;
  place-items: center;
  border-radius: 3px;
  background: var(--grad-brand-soft);
  color: var(--brand-1);
  font-size: 20px;
}

.outpainting__actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.outpainting__hint {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 11.5px;
  color: var(--ink-4);
}

.outpainting__buttons {
  display: flex;
  gap: 10px;
}

@media (max-width: 640px) {
  .outpainting__grid {
    grid-template-columns: 1fr;
  }
}
</style>
