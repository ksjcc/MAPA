<template>
  <div id="pictureDetailPage" class="detail">
    <!-- 图片本身作为模糊背景，营造沉浸感 -->
    <div
      class="detail__bg"
      :style="picture.url ? { backgroundImage: `url(${picture.url})` } : undefined"
    />

    <div class="detail__content">
      <!-- 面包屑 -->
      <nav class="crumbs">
        <router-link to="/gallery">公共图库</router-link>
        <span class="crumbs__sep">/</span>
        <span class="crumbs__current">{{ picture.name || '图片详情' }}</span>
      </nav>

      <div class="detail-grid">
        <!-- 大图 -->
        <section class="viewer panel panel--flush">
          <div class="viewer__stage">
            <a-image
              v-if="picture.url"
              :src="picture.url"
              class="viewer__img"
              :preview="{ mask: '查看大图' }"
            />
            <div v-else class="viewer__loading">
              <a-spin />
            </div>
          </div>
          <div class="viewer__bar">
            <div class="viewer__facts">
              <span class="fact">
                <CompressOutlined /> {{ picture.picWidth }} × {{ picture.picHeight }}
              </span>
              <span class="fact">
                <FileImageOutlined /> {{ (picture.picFormat ?? '-').toUpperCase() }}
              </span>
              <span class="fact"><DatabaseOutlined /> {{ formatSize(picture.picSize) }}</span>
              <span class="fact">比例 {{ picture.picScale ? picture.picScale.toFixed(2) : '—' }}</span>
            </div>
            <div class="viewer__bar-actions">
              <a-button type="primary" @click="doDownload">
                <template #icon><DownloadOutlined /></template>
                免费下载
              </a-button>
            </div>
          </div>
        </section>

        <!-- 信息面板 -->
        <aside class="info">
          <div class="info__head">
            <div class="info__tags-top">
              <span v-if="picture.spaceId" class="chip chip--ghost">空间 {{ picture.spaceId }}</span>
              <span v-else class="chip chip--ghost">公共图库</span>
            </div>
            <h1 class="info__title">{{ picture.name || '未命名图片' }}</h1>
            <p class="info__desc">{{ picture.introduction || '这张图片还没有简介。' }}</p>
          </div>

          <div class="author">
            <a-avatar :size="40" :src="picture.user?.userAvatar">
              {{ (picture.user?.userName ?? '云').slice(0, 1) }}
            </a-avatar>
            <div class="author__text">
              <b>{{ picture.user?.userName ?? '匿名作者' }}</b>
              <span v-if="picture.createTime">
                {{ dayjs(picture.createTime).format('YYYY-MM-DD HH:mm') }} 发布
              </span>
            </div>
            <span class="author__badge">
              {{ picture.user?.userRole === 'admin' ? '管理员' : '创作者' }}
            </span>
          </div>

          <div class="meta-grid">
            <div class="meta">
              <span class="meta__label">主色调</span>
              <span class="meta__value">
                <span
                  v-if="picture.picColor"
                  class="meta__color"
                  :style="{ background: toHexColor(picture.picColor) }"
                />
                {{ picture.picColor ? toHexColor(picture.picColor) : '—' }}
              </span>
            </div>
            <div class="meta">
              <span class="meta__label">图片体积</span>
              <span class="meta__value tnum">{{ formatSize(picture.picSize) }}</span>
            </div>
            <div class="meta">
              <span class="meta__label">宽高比</span>
              <span class="meta__value tnum">
                {{ picture.picScale ? picture.picScale.toFixed(2) : '—' }}
              </span>
            </div>
            <div class="meta">
              <span class="meta__label">格式</span>
              <span class="meta__value">{{ (picture.picFormat ?? '—').toUpperCase() }}</span>
            </div>
          </div>

          <!-- AI 图内文字识别 -->
          <div v-if="picture.aiOcrText" class="ai-card">
            <div class="ai-card__head">
              <ScanOutlined />
              <b>图片中的文字</b>
            </div>
            <p class="ai-card__text">{{ picture.aiOcrText }}</p>
          </div>

          <div v-if="picture.tags?.length" class="info__tags">
            <span class="info__tags-label">标签</span>
            <div class="info__tags-list">
              <router-link
                v-for="tag in picture.tags"
                :key="tag"
                :to="{ path: '/gallery', query: { searchText: tag } }"
                class="chip"
              >
                #{{ tag }}
              </router-link>
            </div>
          </div>

          <div class="info__actions">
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

      <!-- 同类推荐 -->
      <section v-if="related.length" class="related">
        <div class="section-head">
          <div class="section-title">同类图片推荐</div>
          <router-link
            class="related__more"
            :to="{ path: '/gallery', query: { searchText: relatedKeyword } }"
          >
            查看更多 <ArrowRightOutlined />
          </router-link>
        </div>
        <PictureList :dataList="related" />
      </section>
    </div>

    <ShareModal ref="shareModalRef" :link="shareLink" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import dayjs from 'dayjs'
import {
  ArrowRightOutlined,
  CompressOutlined,
  DatabaseOutlined,
  DeleteOutlined,
  DownloadOutlined,
  EditOutlined,
  FileImageOutlined,
  ScanOutlined,
  ShareAltOutlined,
} from '@ant-design/icons-vue'
import {
  deletePictureUsingPost,
  getPictureVoByIdUsingGet,
  listPictureVoByPageUsingPost,
} from '@/api/pictureController.ts'
import { downloadImage, formatSize, toHexColor } from '@/utils'
import ShareModal from '@/components/ShareModal.vue'
import PictureList from '@/components/PictureList.vue'
import { SPACE_PERMISSION_ENUM } from '@/constants/space.ts'

interface Props {
  id: string | number
}

const props = defineProps<Props>()
const router = useRouter()

const picture = ref<API.PictureVO>({})
const related = ref<API.PictureVO[]>([])
// 同类推荐关键词：优先用第一个标签，其次用图片名称
const relatedKeyword = computed(() => picture.value.tags?.[0] ?? picture.value.name ?? '')

// 权限检查
function createPermissionChecker(permission: string) {
  return computed(() => (picture.value.permissionList ?? []).includes(permission))
}

const canEdit = createPermissionChecker(SPACE_PERMISSION_ENUM.PICTURE_EDIT)
const canDelete = createPermissionChecker(SPACE_PERMISSION_ENUM.PICTURE_DELETE)

// 同类推荐
const fetchRelated = async () => {
  if (!relatedKeyword.value && !picture.value.spaceId) {
    return
  }
  const res = await listPictureVoByPageUsingPost({
    current: 1,
    pageSize: 12,
    searchText: relatedKeyword.value || undefined,
    spaceId: picture.value.spaceId,
    sortField: 'createTime',
    sortOrder: 'descend',
  })
  if (res.data.code === 0 && res.data.data?.records) {
    related.value = (res.data.data.records ?? [])
      .filter((item) => item.id !== picture.value.id)
      .slice(0, 4)
  }
}

// 获取图片详情
const fetchPictureDetail = async () => {
  try {
    const res = await getPictureVoByIdUsingGet({ id: props.id })
    if (res.data.code === 0 && res.data.data) {
      picture.value = res.data.data
      fetchRelated()
    } else {
      message.error('获取图片详情失败，' + res.data.message)
    }
  } catch (e: any) {
    message.error('获取图片详情失败：' + e.message)
  }
}

onMounted(fetchPictureDetail)
watch(
  () => props.id,
  () => fetchPictureDetail(),
)

// 编辑
const doEdit = () => {
  router.push({
    path: '/add_picture',
    query: { id: picture.value.id, spaceId: picture.value.spaceId },
  })
}

// 删除
const doDelete = async () => {
  const id = picture.value.id
  if (!id) {
    return
  }
  const res = await deletePictureUsingPost({ id })
  if (res.data.code === 0) {
    message.success('删除成功')
    router.push('/gallery')
  } else {
    message.error('删除失败')
  }
}

// 下载
const doDownload = () => {
  downloadImage(picture.value.url, picture.value.name || undefined)
}

// 分享
const shareModalRef = ref()
const shareLink = ref<string>('')
const doShare = () => {
  shareLink.value = `${window.location.protocol}//${window.location.host}/picture/${picture.value.id}`
  shareModalRef.value?.openModal()
}
</script>

<style scoped>
.detail {
  position: relative;
  isolation: isolate;
  padding-top: var(--gap-4);
}

.detail__bg {
  position: absolute;
  inset: -40px 0 auto;
  height: 620px;
  z-index: -1;
  background-size: cover;
  background-position: center 30%;
  filter: blur(70px) saturate(1.5);
  opacity: 0.32;
  mask-image: linear-gradient(180deg, #000 0%, transparent 88%);
  -webkit-mask-image: linear-gradient(180deg, #000 0%, transparent 88%);
  pointer-events: none;
}

.detail__content {
  position: relative;
}

/* 面包屑 */
.crumbs {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: var(--ink-3);
  margin-bottom: var(--gap-3);
  flex-wrap: wrap;
}

.crumbs__sep {
  color: var(--ink-4);
}

.crumbs__current {
  color: var(--ink-1);
  font-weight: 650;
  max-width: 420px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 布局 */
.detail-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.6fr) minmax(320px, 1fr);
  gap: var(--gap-4);
  align-items: start;
}

/* 大图 */
.viewer {
  overflow: hidden;
}

.viewer__stage {
  display: grid;
  place-items: center;
  padding: 14px;
  background: radial-gradient(circle at 50% 0%, rgba(104, 158, 136, 0.09), transparent 62%),
    rgba(255, 255, 255, 0.5);
  min-height: 320px;
}

.viewer__img {
  max-width: 100%;
}

.viewer__img :deep(img) {
  max-height: 68vh;
  width: auto;
  border-radius: var(--r-m);
  box-shadow: 0 30px 60px -34px rgba(28, 26, 80, 0.6);
}

.viewer__loading {
  padding: 80px;
}

.viewer__bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--gap-3);
  padding: 14px 18px;
  background: rgba(255, 255, 255, 0.72);
  border-top: 1px solid var(--line);
  flex-wrap: wrap;
}

.viewer__facts {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}

.fact {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12.5px;
  color: var(--ink-3);
  font-weight: 600;
}

/* 信息面板 */
.info {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 22px;
  border-radius: var(--r-l);
  background: var(--surface);
  border: 1px solid var(--line-glass);
  box-shadow: var(--shadow-m);
  backdrop-filter: blur(22px) saturate(1.35);
}

.info__tags-top {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.info__title {
  margin-top: 12px;
  font-size: 24px;
  font-weight: 800;
  letter-spacing: -0.03em;
  line-height: 1.3;
  color: var(--ink-1);
}

.info__desc {
  margin-top: 8px;
  color: var(--ink-3);
  font-size: 13.5px;
  line-height: 1.7;
}

.author {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: var(--r-m);
  background: rgba(255, 255, 255, 0.6);
  border: 1px solid var(--line-glass);
}

.author__text {
  display: flex;
  flex-direction: column;
  line-height: 1.4;
  min-width: 0;
}

.author__text b {
  font-size: 13.5px;
  color: var(--ink-1);
}

.author__text span {
  font-size: 11.5px;
  color: var(--ink-4);
}

.author__badge {
  margin-left: auto;
  padding: 2px 10px;
  border-radius: 2px;
  background: var(--grad-brand-soft);
  color: var(--brand-ink);
  font-size: 11px;
  font-weight: 700;
}

.meta-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.meta {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 10px 12px;
  border-radius: var(--r-s);
  background: rgba(19, 26, 66, 0.035);
}

.meta__label {
  font-size: 11px;
  color: var(--ink-4);
  font-weight: 600;
}

.meta__value {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 700;
  color: var(--ink-1);
}

.meta__color {
  width: 14px;
  height: 14px;
  border-radius: 4px;
  border: 1px solid var(--line-strong);
}

/* AI 识别 */
.ai-card {
  padding: 14px;
  border-radius: var(--r-m);
  background: linear-gradient(135deg, rgba(52, 125, 112, 0.1), rgba(139, 195, 180, 0.07));
  border: 1px solid rgba(52, 125, 112, 0.2);
}

.ai-card__head {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 12.5px;
  color: var(--ink-1);
}

.ai-card__head :deep(svg) {
  color: var(--brand-1);
}

.ai-card__badge {
  margin-left: auto;
  padding: 0 7px;
  border-radius: 2px;
  background: var(--grad-brand);
  color: #fff;
  font-size: 9px;
  font-weight: 800;
  letter-spacing: 0.08em;
}

.ai-card__text {
  margin-top: 8px;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--ink-2);
  white-space: pre-wrap;
  max-height: 120px;
  overflow: auto;
}

.info__tags {
  display: flex;
  gap: 10px;
  align-items: flex-start;
}

.info__tags-label {
  font-size: 12px;
  font-weight: 700;
  color: var(--ink-4);
  padding-top: 3px;
  flex: none;
}

.info__tags-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.info__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding-top: 4px;
}

/* 推荐 */
.related {
  margin-top: var(--gap-5);
}

.related__more {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 13px;
  font-weight: 650;
}

@media (max-width: 1000px) {
  .detail-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 560px) {
  .meta-grid {
    grid-template-columns: 1fr;
  }
}
</style>
