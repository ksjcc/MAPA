<template>
  <div class="gallery">
    <!-- 加载骨架 -->
    <div v-if="loading" class="mosaic">
      <div v-for="i in 8" :key="`skeleton-${i}`" class="pic-card pic-card--skeleton">
        <div class="shimmer pic-card__ph" :style="{ height: skeletonHeight(i) }" />
        <div class="pic-card__foot">
          <div class="shimmer pic-card__ph-line" style="width: 56%" />
          <div class="shimmer pic-card__ph-line" style="width: 32%" />
        </div>
      </div>
    </div>

    <!-- 图片 -->
    <div v-else-if="displayList.length" class="mosaic">
      <article
        v-for="(picture, index) in displayList"
        :key="picture.id"
        class="pic-card fade-up"
        :style="{ animationDelay: `${Math.min(index, 12) * 45}ms` }"
        @click="doClickPicture(picture)"
      >
        <div class="pic-card__media">
          <img
            v-if="!isBroken(picture)"
            class="pic-card__img"
            :src="picture.thumbnailUrl ?? picture.url"
            :alt="picture.name ?? '图片'"
            loading="lazy"
            @error="onImgError(picture)"
          />
          <div v-else class="pic-card__broken">
            <PictureOutlined />
            <span>图片加载失败</span>
          </div>

          <div v-if="showOp" class="pic-card__ops" @click.stop>
            <button class="op" type="button" title="分享" @click="doShare(picture, $event)">
              <ShareAltOutlined />
            </button>
            <button class="op" type="button" title="以图搜图" @click="doSearch(picture, $event)">
              <SearchOutlined />
            </button>
            <button v-if="canEdit" class="op" type="button" title="编辑" @click="doEdit(picture, $event)">
              <EditOutlined />
            </button>
            <button
              v-if="onMove"
              class="op"
              type="button"
              title="移动到目录"
              @click="doMove(picture, $event)"
            >
              <FolderOutlined />
            </button>
            <button
              v-if="canDelete"
              class="op op--danger"
              type="button"
              title="删除"
              @click="doDelete(picture, $event)"
            >
              <DeleteOutlined />
            </button>
          </div>
        </div>

        <div class="pic-card__foot">
          <div class="pic-card__title-row">
            <h4 class="pic-card__name">{{ picture.name || '未命名图片' }}</h4>
            <span
              v-if="picture.picColor"
              class="pic-card__color"
              :style="{ background: toHexColor(picture.picColor) }"
              :title="`主色调 ${toHexColor(picture.picColor)}`"
            />
          </div>
          <div v-if="picture.tags?.length" class="pic-card__tags">
            <span v-for="tag in picture.tags.slice(0, 3)" :key="tag" class="pic-tag">#{{ tag }}</span>
          </div>
          <div v-else class="pic-card__tags pic-card__tags--quiet">
            <span>{{ picture.picWidth }}×{{ picture.picHeight }}</span>
            <span class="dot">·</span>
            <span>{{ formatSize(picture.picSize) }}</span>
          </div>
          <div v-if="picture.matchReason" class="pic-card__reason" :title="picture.matchReason">
            {{ picture.matchReason }}
          </div>
        </div>
      </article>
    </div>

    <!-- 空状态 -->
    <EmptyState
      v-else
      title="这里还没有图片"
      description="换一个筛选条件，或者上传第一张图片，让这片图库热闹起来。"
    >
      <template #action>
        <a-button type="primary" @click="goUpload">
          <template #icon><PlusOutlined /></template>
          创建图片
        </a-button>
      </template>
    </EmptyState>

    <ShareModal ref="shareModalRef" :link="shareLink" />
    <PictureDetailModal ref="detailModalRef" @deleted="onDetailDeleted" />
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  DeleteOutlined,
  EditOutlined,
  FolderOutlined,
  PictureOutlined,
  PlusOutlined,
  SearchOutlined,
  ShareAltOutlined,
} from '@ant-design/icons-vue'
import { message } from 'ant-design-vue'
import ShareModal from '@/components/ShareModal.vue'
import PictureDetailModal from '@/components/PictureDetailModal.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import { deletePictureUsingPost } from '@/api/pictureController.ts'
import { formatSize, toHexColor } from '@/utils'

interface Props {
  dataList?: API.PictureVO[]
  loading?: boolean
  showOp?: boolean
  canEdit?: boolean
  canDelete?: boolean
  onReload?: () => void
  onMove?: (picture: API.PictureVO) => void
  spaceId?: number | string
  folderId?: number | string
}

const props = withDefaults(defineProps<Props>(), {
  dataList: () => [],
  loading: false,
  showOp: false,
  canEdit: false,
  canDelete: false,
})

const router = useRouter()

// 骨架屏高度错落，视觉更像瀑布流
const skeletonHeight = (i: number) => `${[220, 300, 180, 260, 240, 320, 200, 280][(i - 1) % 8]}px`

// 破损图片兜底
const brokenIds = ref<(number | string)[]>([])
const isBroken = (picture: API.PictureVO) =>
  picture.id != null && brokenIds.value.includes(picture.id)
const onImgError = (picture: API.PictureVO) => {
  if (picture.id) {
    brokenIds.value.push(picture.id)
  }
}

// 打开图片详情弹窗（支持左右切换查看当前列表全部图片）
const detailModalRef = ref()
const removedIds = ref<(number | string)[]>([])
const displayList = computed(() =>
  props.dataList.filter(
    (picture) =>
      picture.id === undefined ||
      picture.id === null ||
      !removedIds.value.includes(picture.id),
  ),
)
const doClickPicture = (picture: API.PictureVO) => {
  detailModalRef.value?.open(picture, displayList.value)
}
const onDetailDeleted = (id: number | string) => {
  if (!removedIds.value.includes(id)) {
    removedIds.value.push(id)
  }
  props.onReload?.()
}

const goUpload = () => {
  const query: Record<string, string> = {}
  if (props.spaceId) {
    query.spaceId = String(props.spaceId)
  }
  if (props.folderId) {
    query.folderId = String(props.folderId)
  }
  router.push({ path: '/add_picture', query })
}

// 以图搜图
const doSearch = (picture: API.PictureVO, e: Event) => {
  e.stopPropagation()
  window.open(`/search_picture?pictureId=${picture.id}`)
}

// 编辑
const doEdit = (picture: API.PictureVO, e: Event) => {
  e.stopPropagation()
  router.push({
    path: '/add_picture',
    query: {
      id: picture.id,
      spaceId: picture.spaceId,
      ...(picture.folderId ? { folderId: picture.folderId } : {}),
    },
  })
}

// 移动到分类目录
const doMove = (picture: API.PictureVO, e: Event) => {
  e.stopPropagation()
  props.onMove?.(picture)
}

// 删除
const doDelete = async (picture: API.PictureVO, e: Event) => {
  e.stopPropagation()
  const id = picture.id
  if (!id) {
    return
  }
  const res = await deletePictureUsingPost({ id })
  if (res.data.code === 0) {
    message.success('删除成功')
    if (!removedIds.value.includes(id)) {
      removedIds.value.push(id)
    }
    props.onReload?.()
  } else {
    message.error('删除失败')
  }
}

// ----- 分享 -----
const shareModalRef = ref()
const shareLink = ref<string>('')
const doShare = (picture: API.PictureVO, e: Event) => {
  e.stopPropagation()
  shareLink.value = `${window.location.protocol}//${window.location.host}/picture/${picture.id}`
  shareModalRef.value?.openModal()
}
</script>

<style scoped>
.gallery {
  width: 100%;
}

.mosaic {
  column-gap: var(--gap-2);
  columns: 4;
}

.pic-card {
  position: relative;
  break-inside: avoid;
  margin: 0 0 var(--gap-2);
  border-radius: var(--r-m);
  background: transparent;
  border: 0;
  box-shadow: none;
  overflow: hidden;
  cursor: pointer;
  transition: transform var(--dur-2) var(--ease);
}

.pic-card:hover {
  transform: translateY(-2px);
}

.pic-card__media {
  position: relative;
  overflow: hidden;
  background: var(--color-surface-card);
}

.pic-card__img {
  width: 100%;
  height: auto;
  display: block;
  transition: transform 0.7s var(--ease), filter 0.45s var(--ease);
}

.pic-card:hover .pic-card__img {
  transform: scale(1.06);
  filter: saturate(1.06);
}

.pic-card__broken {
  display: grid;
  place-items: center;
  gap: 8px;
  height: 200px;
  color: var(--ink-4);
  font-size: 12px;
}

/* 悬浮操作 */
.pic-card__ops {
  position: absolute;
  top: 8px;
  right: 8px;
  display: flex;
  flex-direction: column;
  gap: 6px;
  opacity: 0;
  transform: translateY(-4px);
  transition: opacity var(--dur-2) var(--ease), transform var(--dur-2) var(--ease);
}

.pic-card:hover .pic-card__ops {
  opacity: 1;
  transform: none;
}

.op {
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  border-radius: var(--r-pill);
  border: 0;
  background: #fff;
  color: var(--ink-2);
  font-size: 13px;
  cursor: pointer;
  backdrop-filter: blur(10px);
  transition: all var(--dur-1) var(--ease);
}

.op:hover {
  background: #fff;
  color: var(--brand-ink);
  transform: scale(1.06);
  box-shadow: 0 2px 8px rgba(33, 25, 34, 0.16);
}

.op--danger:hover {
  color: #e11d48;
}

/* 卡片底部信息 */
.pic-card__foot {
  padding: 8px 2px 4px;
  display: flex;
  flex-direction: column;
  gap: 4px;
  background: transparent;
}

.pic-card__title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.pic-card__name {
  flex: 1;
  min-width: 0;
  font-size: 14px;
  font-weight: 600;
  color: var(--color-ink);
  line-height: 1.4;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pic-card__color {
  width: 12px;
  height: 12px;
  border-radius: 50%;
  border: 2px solid #fff;
  box-shadow: 0 0 0 1px var(--line-strong);
  flex: none;
}

.pic-card__tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  font-size: 12px;
  color: var(--color-mute);
}

.pic-card__tags--quiet {
  color: var(--ink-4);
}

.pic-card__reason {
  overflow: hidden;
  color: #245f55;
  font-size: 11px;
  line-height: 1.45;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pic-tag {
  padding: 1px 0;
  border-radius: 0;
  background: transparent;
  font-weight: 400;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dot {
  color: var(--ink-4);
}

/* 骨架 */
.pic-card--skeleton {
  cursor: default;
}

.pic-card--skeleton:hover {
  transform: none;
  box-shadow: none;
}

.pic-card__ph {
  width: 100%;
  border-radius: 0;
}

.pic-card__ph-line {
  height: 10px;
  border-radius: 2px;
}

.pic-card--skeleton .pic-card__foot {
  gap: 8px;
}

@media (min-width: 1680px) {
  .mosaic {
    columns: 5;
  }
}

@media (max-width: 860px) {
  .mosaic {
    columns: 3;
  }
}

@media (max-width: 520px) {
  .mosaic {
    columns: 2;
  }
}

@media (max-width: 420px) {
  .mosaic {
    columns: 1;
  }
}

/* Editorial image rail: sharper crops, wider gutters, restrained metadata. */
.mosaic { column-gap: 16px; }
.pic-card {
  margin-bottom: 20px;
  border-radius: 4px;
  transition: transform 0.45s var(--ease), filter 0.45s var(--ease);
}
.pic-card:hover {
  transform: translateY(-5px);
  filter: drop-shadow(0 14px 16px rgba(29, 29, 25, 0.14));
}
.pic-card__media { background: #e4e0d5; }
.pic-card__cat {
  top: 12px;
  left: 12px;
  padding: 4px 8px;
  border-radius: 3px;
  background: #f6f2e8;
  font-size: 10px;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}
.pic-card__ops { flex-direction: row; }
.op { border-radius: 4px; }
.op:hover { color: #245f55; }
.pic-card__foot { padding-top: 10px; }
.pic-card__name { font-weight: 650; }
.pic-tag { padding: 1px 6px; border-radius: 2px; background: #eeece4; font-weight: 500; }

@media (min-width: 1440px) {
  .mosaic { columns: 5; column-gap: 18px; }
}
</style>
