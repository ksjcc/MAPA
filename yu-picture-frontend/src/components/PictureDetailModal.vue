<template>
  <a-modal
    v-model:open="visible"
    :footer="null"
    :closable="true"
    :width="1120"
    centered
    class="picture-detail-modal"
    @cancel="handleClose"
  >
    <template #title>
      <div class="pdm__title">
        <span class="pdm__title-name">{{ picture.name || '图片详情' }}</span>
        <span v-if="list.length > 1" class="pdm__counter">
          {{ currentIndex + 1 }} / {{ list.length }}
        </span>
      </div>
    </template>

    <div v-if="picture.id !== undefined && picture.id !== null" class="pdm">
      <!-- 大图 + 左右切换 -->
      <div class="pdm__viewer">
        <button
          v-if="list.length > 1"
          class="pdm__nav pdm__nav--prev"
          type="button"
          title="上一张"
          aria-label="上一张"
          @click="prev"
        >
          <LeftOutlined />
        </button>
        <a-image
          v-if="picture.url"
          :src="picture.url"
          :preview="{ mask: '查看大图' }"
          class="pdm__image"
        />
        <div v-else class="pdm__image-empty">图片加载失败</div>
        <button
          v-if="list.length > 1"
          class="pdm__nav pdm__nav--next"
          type="button"
          title="下一张"
          aria-label="下一张"
          @click="next"
        >
          <RightOutlined />
        </button>
        <a-spin v-if="loading" class="pdm__spin" />
      </div>

      <!-- 信息面板 -->
      <aside class="pdm__info">
        <div class="pdm__chips">
          <span v-if="picture.spaceId" class="chip chip--ghost">空间 {{ picture.spaceId }}</span>
          <span v-else class="chip chip--ghost">公共图库</span>
        </div>

        <h2 class="pdm__name">{{ picture.name || '未命名图片' }}</h2>
        <p class="pdm__desc">{{ picture.introduction || '这张图片还没有简介。' }}</p>

        <div class="pdm__author">
          <a-avatar :size="36" :src="picture.user?.userAvatar">
            {{ (picture.user?.userName ?? '云').slice(0, 1) }}
          </a-avatar>
          <div class="pdm__author-text">
            <b>{{ picture.user?.userName ?? '匿名作者' }}</b>
            <span v-if="picture.createTime">
              {{ dayjs(picture.createTime).format('YYYY-MM-DD HH:mm') }} 发布
            </span>
          </div>
          <span class="pdm__badge">
            {{ picture.user?.userRole === 'admin' ? '管理员' : '创作者' }}
          </span>
        </div>

        <div class="pdm__meta">
          <div class="pdm__meta-item">
            <span class="pdm__meta-label">主色调</span>
            <span class="pdm__meta-value">
              <i
                v-if="picture.picColor"
                class="pdm__color"
                :style="{ background: toHexColor(picture.picColor) }"
              />
              {{ picture.picColor ? toHexColor(picture.picColor) : '—' }}
            </span>
          </div>
          <div class="pdm__meta-item">
            <span class="pdm__meta-label">图片体积</span>
            <span class="pdm__meta-value tnum">{{ formatSize(picture.picSize) }}</span>
          </div>
          <div class="pdm__meta-item">
            <span class="pdm__meta-label">宽高比</span>
            <span class="pdm__meta-value tnum">
              {{ picture.picScale ? picture.picScale.toFixed(2) : '—' }}
            </span>
          </div>
          <div class="pdm__meta-item">
            <span class="pdm__meta-label">格式</span>
            <span class="pdm__meta-value">{{ (picture.picFormat ?? '—').toUpperCase() }}</span>
          </div>
        </div>

        <div v-if="picture.aiOcrText" class="pdm__ocr">
          <div class="pdm__ocr-head">
            <ScanOutlined />
            <b>图片中的文字</b>
          </div>
          <p class="pdm__ocr-text">{{ picture.aiOcrText }}</p>
        </div>

        <div v-if="picture.tags?.length" class="pdm__tags">
          <span class="pdm__tags-label">标签</span>
          <div class="pdm__tags-list">
            <button
              v-for="tag in picture.tags"
              :key="tag"
              type="button"
              class="chip pdm__tag"
              @click="searchByTag(tag)"
            >
              #{{ tag }}
            </button>
          </div>
        </div>

        <div class="pdm__actions">
          <a-button type="primary" @click="doDownload">
            <template #icon><DownloadOutlined /></template>
            下载原图
          </a-button>
          <a-button @click="doShare">
            <template #icon><ShareAltOutlined /></template>
            分享
          </a-button>
          <a-button v-if="canEdit" @click="doEdit">
            <template #icon><EditOutlined /></template>
            编辑
          </a-button>
          <a-button v-if="canDelete" danger @click="doDelete">
            <template #icon><DeleteOutlined /></template>
            删除
          </a-button>
        </div>
      </aside>
    </div>
  </a-modal>

  <ShareModal ref="shareModalRef" :link="shareLink" />
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import {
  DeleteOutlined,
  DownloadOutlined,
  EditOutlined,
  LeftOutlined,
  RightOutlined,
  ScanOutlined,
  ShareAltOutlined,
} from '@ant-design/icons-vue'
import dayjs from 'dayjs'
import { deletePictureUsingPost, getPictureVoByIdUsingGet } from '@/api/pictureController.ts'
import { downloadImage, formatSize, toHexColor } from '@/utils'
import ShareModal from '@/components/ShareModal.vue'
import { SPACE_PERMISSION_ENUM } from '@/constants/space.ts'

const emit = defineEmits<{
  (e: 'deleted', id: number | string): void
}>()

const router = useRouter()
const visible = ref(false)
const list = ref<API.PictureVO[]>([])
const currentIndex = ref(0)
const picture = ref<API.PictureVO>({})
const loading = ref(false)
let requestSeq = 0

const canEdit = computed(() =>
  (picture.value.permissionList ?? []).includes(SPACE_PERMISSION_ENUM.PICTURE_EDIT),
)
const canDelete = computed(() =>
  (picture.value.permissionList ?? []).includes(SPACE_PERMISSION_ENUM.PICTURE_DELETE),
)

const normalizeList = (source?: API.PictureVO[]) =>
  (source ?? []).filter((item) => item && item.id !== undefined && item.id !== null)

const fetchDetail = async () => {
  const item = list.value[currentIndex.value]
  const id = item?.id ?? picture.value.id
  if (id === undefined || id === null) {
    return
  }
  const seq = ++requestSeq
  loading.value = true
  try {
    const res = await getPictureVoByIdUsingGet({ id })
    if (seq !== requestSeq) {
      return
    }
    if (res.data.code === 0 && res.data.data) {
      picture.value = res.data.data
      list.value[currentIndex.value] = {
        ...(list.value[currentIndex.value] ?? {}),
        ...res.data.data,
      }
    } else {
      message.error('获取图片详情失败，' + res.data.message)
    }
  } catch (e: any) {
    if (seq === requestSeq) {
      message.error('获取图片详情失败：' + (e?.message ?? '网络异常'))
    }
  } finally {
    if (seq === requestSeq) {
      loading.value = false
    }
  }
}

/**
 * 打开图片详情弹窗
 * @param target 当前图片或图片 id
 * @param sourceList 用于左右切换的图片列表
 */
const open = (target: API.PictureVO | number | string, sourceList?: API.PictureVO[]) => {
  const targetId =
    typeof target === 'object' && target !== null ? target.id : target
  let items = normalizeList(sourceList)
  const targetPicture =
    typeof target === 'object' && target !== null ? target : ({ id: targetId } as API.PictureVO)
  if (!items.some((item) => item.id === targetId)) {
    items = [targetPicture, ...items.filter((item) => item.id !== targetId)]
  }
  list.value = items
  const index = items.findIndex((item) => item.id === targetId)
  currentIndex.value = index >= 0 ? index : 0
  picture.value = { ...(list.value[currentIndex.value] ?? {}) }
  visible.value = true
  void fetchDetail()
}

const handleClose = () => {
  visible.value = false
  requestSeq++
}

const goTo = (index: number) => {
  if (list.value.length <= 1) {
    return
  }
  const size = list.value.length
  currentIndex.value = ((index % size) + size) % size
  picture.value = { ...(list.value[currentIndex.value] ?? {}) }
  void fetchDetail()
}

const prev = () => goTo(currentIndex.value - 1)
const next = () => goTo(currentIndex.value + 1)

const onKeydown = (event: KeyboardEvent) => {
  if (!visible.value) {
    return
  }
  const target = event.target as HTMLElement | null
  if (
    target &&
    (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.isContentEditable)
  ) {
    return
  }
  if (event.key === 'ArrowLeft') {
    event.preventDefault()
    prev()
  } else if (event.key === 'ArrowRight') {
    event.preventDefault()
    next()
  }
}

onMounted(() => window.addEventListener('keydown', onKeydown))
onUnmounted(() => window.removeEventListener('keydown', onKeydown))

// 下载
const doDownload = () => {
  downloadImage(picture.value.url, picture.value.name || undefined)
}

// 分享
const shareModalRef = ref()
const shareLink = ref('')
const doShare = () => {
  shareLink.value = `${window.location.protocol}//${window.location.host}/picture/${picture.value.id}`
  shareModalRef.value?.openModal()
}

// 编辑
const doEdit = () => {
  const current = picture.value
  if (current.id === undefined || current.id === null) {
    return
  }
  handleClose()
  router.push({
    path: '/add_picture',
    query: {
      id: current.id,
      ...(current.spaceId ? { spaceId: current.spaceId } : {}),
    },
  })
}

// 删除
const doDelete = async () => {
  const id = picture.value.id
  if (id === undefined || id === null) {
    return
  }
  const res = await deletePictureUsingPost({ id })
  if (res.data.code === 0) {
    message.success('删除成功')
    emit('deleted', id)
    const index = currentIndex.value
    list.value = list.value.filter((item) => item.id !== id)
    if (!list.value.length) {
      handleClose()
      return
    }
    currentIndex.value = Math.min(index, list.value.length - 1)
    picture.value = { ...(list.value[currentIndex.value] ?? {}) }
    void fetchDetail()
  } else {
    message.error('删除失败')
  }
}

// 点击标签搜索
const searchByTag = (tag: string) => {
  handleClose()
  router.push({ path: '/gallery', query: { searchText: tag } })
}

defineExpose({ open, close: handleClose })
</script>

<style scoped>
.pdm__title {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.pdm__title-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pdm__counter {
  flex: none;
  padding: 2px 10px;
  border-radius: var(--r-pill);
  background: rgba(104, 158, 136, 0.12);
  color: var(--brand-ink, #2f6f5e);
  font-size: 12px;
  font-weight: 700;
}

.pdm {
  display: grid;
  grid-template-columns: minmax(0, 1.5fr) minmax(300px, 1fr);
  gap: 20px;
  align-items: start;
}

.pdm__viewer {
  position: relative;
  display: grid;
  place-items: center;
  min-height: 420px;
  padding: 14px 52px;
  border-radius: var(--r-l);
  background: radial-gradient(circle at 50% 0%, rgba(104, 158, 136, 0.1), transparent 62%),
    rgba(255, 255, 255, 0.6);
  border: 1px solid var(--line-glass);
  overflow: hidden;
}

.pdm__image {
  display: block;
  max-width: 100%;
}

.pdm__image :deep(img) {
  max-height: 62vh;
  width: auto;
  max-width: 100%;
  border-radius: var(--r-m);
  box-shadow: 0 30px 60px -34px rgba(28, 26, 80, 0.55);
}

.pdm__image-empty {
  padding: 80px 0;
  color: var(--ink-4);
  font-size: 13px;
}

.pdm__spin {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  background: rgba(255, 255, 255, 0.35);
  pointer-events: none;
}

.pdm__nav {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  z-index: 2;
  display: grid;
  place-items: center;
  width: 38px;
  height: 38px;
  padding: 0;
  border-radius: 50%;
  border: 1px solid var(--line-strong);
  background: rgba(255, 255, 255, 0.94);
  color: var(--ink-1);
  font-size: 15px;
  cursor: pointer;
  box-shadow: var(--shadow-s);
  transition: transform var(--dur-2) var(--ease), background var(--dur-2) var(--ease);
}

.pdm__nav:hover {
  background: #fff;
  transform: translateY(-50%) scale(1.06);
}

.pdm__nav--prev {
  left: 8px;
}

.pdm__nav--next {
  right: 8px;
}

.pdm__info {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 18px;
  border-radius: var(--r-l);
  background: var(--surface, #fff);
  border: 1px solid var(--line-glass);
  box-shadow: var(--shadow-m);
  max-height: 68vh;
  overflow-y: auto;
}

.pdm__chips {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.pdm__name {
  margin: 0;
  font-size: 20px;
  line-height: 1.3;
  color: var(--ink-1);
  word-break: break-word;
}

.pdm__desc {
  margin: 0;
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.7;
  word-break: break-word;
}

.pdm__author {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px;
  border-radius: var(--r-m);
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
}

.pdm__author-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1;
  font-size: 12.5px;
  color: var(--ink-3);
}

.pdm__author-text b {
  color: var(--ink-1);
  font-size: 13px;
}

.pdm__badge {
  flex: none;
  padding: 3px 9px;
  border-radius: var(--r-pill);
  background: rgba(139, 195, 180, 0.16);
  color: var(--brand-ink, #2f6f5e);
  font-size: 11.5px;
  font-weight: 700;
}

.pdm__meta {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.pdm__meta-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 10px 12px;
  border-radius: var(--r-m);
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
}

.pdm__meta-label {
  font-size: 11.5px;
  color: var(--ink-4);
  font-weight: 700;
}

.pdm__meta-value {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 650;
  color: var(--ink-1);
}

.pdm__color {
  display: inline-block;
  width: 12px;
  height: 12px;
  border-radius: 4px;
  border: 1px solid var(--line);
}

.pdm__ocr {
  padding: 10px 12px;
  border-radius: var(--r-m);
  background: rgba(139, 195, 180, 0.08);
  border: 1px dashed rgba(104, 158, 136, 0.35);
}

.pdm__ocr-head {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: var(--ink-2);
  margin-bottom: 6px;
}

.pdm__ocr-text {
  margin: 0;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--ink-3);
  white-space: pre-wrap;
  word-break: break-word;
}

.pdm__tags {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.pdm__tags-label {
  flex: none;
  padding-top: 3px;
  font-size: 12px;
  font-weight: 700;
  color: var(--ink-4);
}

.pdm__tags-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.pdm__tag {
  border: 0;
  font: inherit;
  cursor: pointer;
}

.pdm__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 2px;
}

@media (max-width: 900px) {
  .pdm {
    grid-template-columns: 1fr;
  }

  .pdm__viewer {
    min-height: 260px;
  }

  .pdm__info {
    max-height: none;
  }
}
</style>
