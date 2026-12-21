<template>
  <a-modal
    class="image-cropper"
    v-model:open="visible"
    title="编辑图片"
    :width="920"
    :footer="false"
    centered
    @cancel="closeModal"
  >
    <div class="cropper">
      <div class="cropper__stage">
        <!-- 图片裁切组件 -->
        <vue-cropper
          ref="cropperRef"
          :img="imageUrl"
          output-type="png"
          :info="true"
          :can-move-box="true"
          :fixed-box="false"
          :auto-crop="true"
          :center-box="true"
        />
      </div>

      <div class="cropper__toolbar">
        <div class="cropper__meta">
          <span class="chip chip--ghost">PNG 输出</span>
          <span class="chip chip--ghost">自由比例</span>
          <span v-if="isTeamSpace" class="chip chip--violet">协同编辑</span>
          <span v-if="isTeamSpace && editingUser" class="cropper__editing">
            <span class="dot" />{{ editingUser.userName }} 正在编辑
          </span>
        </div>

        <div class="cropper__actions">
          <template v-if="isTeamSpace">
            <a-button v-if="canEnterEdit" type="primary" ghost size="small" @click="enterEdit">
              进入编辑
            </a-button>
            <a-button v-if="canExitEdit" danger ghost size="small" @click="exitEdit">
              退出编辑
            </a-button>
          </template>
          <a-divider type="vertical" />
          <a-tooltip title="向左旋转">
            <a-button shape="circle" :disabled="!canEdit" @click="rotateLeft">
              <template #icon><RotateLeftOutlined /></template>
            </a-button>
          </a-tooltip>
          <a-tooltip title="向右旋转">
            <a-button shape="circle" :disabled="!canEdit" @click="rotateRight">
              <template #icon><RotateRightOutlined /></template>
            </a-button>
          </a-tooltip>
          <a-tooltip title="放大">
            <a-button shape="circle" :disabled="!canEdit" @click="changeScale(1)">
              <template #icon><ZoomInOutlined /></template>
            </a-button>
          </a-tooltip>
          <a-tooltip title="缩小">
            <a-button shape="circle" :disabled="!canEdit" @click="changeScale(-1)">
              <template #icon><ZoomOutOutlined /></template>
            </a-button>
          </a-tooltip>
          <a-button type="primary" :loading="loading" :disabled="!canEdit" @click="handleConfirm">
            <template #icon><CheckOutlined /></template>
            确认裁切
          </a-button>
        </div>
      </div>

      <div class="cropper__hint">
        <InfoCircleOutlined />
        拖动取景框选择保留区域，确认后会用裁切结果替换原图。
      </div>
    </div>
  </a-modal>
</template>

<script lang="ts" setup>
import { computed, onUnmounted, ref, watchEffect } from 'vue'
import { message } from 'ant-design-vue'
import {
  CheckOutlined,
  InfoCircleOutlined,
  RotateLeftOutlined,
  RotateRightOutlined,
  ZoomInOutlined,
  ZoomOutOutlined,
} from '@ant-design/icons-vue'
import { uploadPictureUsingPost } from '@/api/pictureController.ts'
import { useLoginUserStore } from '@/stores/useLoginUserStore.ts'
import PictureEditWebSocket from '@/utils/pictureEditWebSocket.ts'
import { PICTURE_EDIT_ACTION_ENUM, PICTURE_EDIT_MESSAGE_TYPE_ENUM } from '@/constants/picture.ts'
import { SPACE_TYPE_ENUM } from '@/constants/space.ts'

interface Props {
  imageUrl?: string
  picture?: API.PictureVO
  spaceId?: number | string
  space?: API.SpaceVO
  onSuccess?: (newPicture: API.PictureVO) => void
}

const props = defineProps<Props>()

// 是否为团队空间
const isTeamSpace = computed(() => props.space?.spaceType === SPACE_TYPE_ENUM.TEAM)

const cropperRef = ref()

// 缩放
const changeScale = (num: number) => {
  cropperRef.value?.changeScale(num)
  if (num > 0) {
    editAction(PICTURE_EDIT_ACTION_ENUM.ZOOM_IN)
  } else {
    editAction(PICTURE_EDIT_ACTION_ENUM.ZOOM_OUT)
  }
}

// 旋转
const rotateLeft = () => {
  cropperRef.value?.rotateLeft()
  editAction(PICTURE_EDIT_ACTION_ENUM.ROTATE_LEFT)
}

const rotateRight = () => {
  cropperRef.value?.rotateRight()
  editAction(PICTURE_EDIT_ACTION_ENUM.ROTATE_RIGHT)
}

const loading = ref(false)

// 确认裁切
const handleConfirm = () => {
  cropperRef.value.getCropBlob((blob: Blob) => {
    const fileName = (props.picture?.name || 'image') + '.png'
    const file = new File([blob], fileName, { type: blob.type })
    handleUpload({ file })
  })
}

const handleUpload = async ({ file }: any) => {
  loading.value = true
  try {
    const params: API.PictureUploadRequest = props.picture ? { id: props.picture.id } : {}
    params.spaceId = props.spaceId
    const res = await uploadPictureUsingPost(params, {}, file)
    if (res.data.code === 0 && res.data.data) {
      message.success('图片编辑成功')
      props.onSuccess?.(res.data.data)
      closeModal()
    } else {
      message.error('图片编辑失败，' + res.data.message)
    }
  } catch (error: any) {
    message.error('图片编辑失败，' + (error?.message ?? '网络异常'))
  }
  loading.value = false
}

// 是否可见
const visible = ref(false)

const openModal = () => {
  visible.value = true
}

const closeModal = () => {
  visible.value = false
  if (websocket) {
    websocket.disconnect()
  }
  editingUser.value = undefined
}

defineExpose({ openModal })

// --------- 实时协同编辑 ---------
const loginUserStore = useLoginUserStore()
const loginUser = loginUserStore.loginUser

const editingUser = ref<API.UserVO>()
const canEnterEdit = computed(() => !editingUser.value)
const canExitEdit = computed(() => editingUser.value?.id === loginUser.id)
const canEdit = computed(() => {
  if (!isTeamSpace.value) {
    return true
  }
  return editingUser.value?.id === loginUser.id
})

let websocket: PictureEditWebSocket | null

const initWebsocket = () => {
  const pictureId = props.picture?.id
  if (!pictureId || !visible.value) {
    return
  }
  if (websocket) {
    websocket.disconnect()
  }
  websocket = new PictureEditWebSocket(pictureId)
  websocket.connect()

  websocket.on(PICTURE_EDIT_MESSAGE_TYPE_ENUM.INFO, (msg) => {
    message.info(msg.message)
  })

  websocket.on(PICTURE_EDIT_MESSAGE_TYPE_ENUM.ERROR, (msg) => {
    message.info(msg.message)
  })

  websocket.on(PICTURE_EDIT_MESSAGE_TYPE_ENUM.ENTER_EDIT, (msg) => {
    message.info(msg.message)
    editingUser.value = msg.user
  })

  websocket.on(PICTURE_EDIT_MESSAGE_TYPE_ENUM.EDIT_ACTION, (msg) => {
    message.info(msg.message)
    switch (msg.editAction) {
      case PICTURE_EDIT_ACTION_ENUM.ROTATE_LEFT:
        rotateLeft()
        break
      case PICTURE_EDIT_ACTION_ENUM.ROTATE_RIGHT:
        rotateRight()
        break
      case PICTURE_EDIT_ACTION_ENUM.ZOOM_IN:
        changeScale(1)
        break
      case PICTURE_EDIT_ACTION_ENUM.ZOOM_OUT:
        changeScale(-1)
        break
    }
  })

  websocket.on(PICTURE_EDIT_MESSAGE_TYPE_ENUM.EXIT_EDIT, (msg) => {
    message.info(msg.message)
    editingUser.value = undefined
  })
}

watchEffect(() => {
  if (isTeamSpace.value) {
    initWebsocket()
  }
})

onUnmounted(() => {
  if (websocket) {
    websocket.disconnect()
  }
  editingUser.value = undefined
})

const enterEdit = () => {
  websocket?.sendMessage({ type: PICTURE_EDIT_MESSAGE_TYPE_ENUM.ENTER_EDIT })
}

const exitEdit = () => {
  websocket?.sendMessage({ type: PICTURE_EDIT_MESSAGE_TYPE_ENUM.EXIT_EDIT })
}

const editAction = (action: string) => {
  websocket?.sendMessage({
    type: PICTURE_EDIT_MESSAGE_TYPE_ENUM.EDIT_ACTION,
    editAction: action,
  })
}
</script>

<style scoped>
.cropper {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.cropper__stage {
  border-radius: var(--r-l);
  overflow: hidden;
  background: #12102a;
  border: 1px solid var(--line-strong);
}

.cropper__stage :deep(.vue-cropper) {
  height: 440px !important;
  background: transparent;
}

.cropper__toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.cropper__meta {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.cropper__editing {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 11.5px;
  font-weight: 650;
  color: #b45309;
}

.cropper__editing .dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #f59e0b;
  animation: pulse-glow 1.8s infinite;
}

.cropper__actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.cropper__hint {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 10px 12px;
  border-radius: var(--r-s);
  background: rgba(139, 195, 180, 0.1);
  border: 1px dashed rgba(104, 158, 136, 0.42);
  font-size: 11.5px;
  color: var(--brand-ink);
}
</style>
