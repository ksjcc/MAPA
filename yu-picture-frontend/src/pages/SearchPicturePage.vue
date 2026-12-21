<template>
  <div id="searchPicturePage" class="page">
    <PageHeader eyebrow="以图搜图 · 视觉检索" title="用一张图，找到它的同类" subtitle="上传或打开任意图片，系统会提取图像特征并在图库与全网素材中检索相似画面。">
      <template #actions>
        <a-button @click="router.back()">
          <template #icon><ArrowLeftOutlined /></template>
          返回
        </a-button>
      </template>
    </PageHeader>

    <div class="search-layout">
      <!-- 原图 -->
      <aside class="origin panel">
        <div class="origin__label">原图</div>
        <div class="origin__frame">
          <img v-if="picture.url" :src="picture.thumbnailUrl ?? picture.url" :alt="picture.name" />
          <div v-else class="origin__ph shimmer" />
        </div>
        <div class="origin__meta">
          <div class="origin__name">{{ picture.name || '未命名图片' }}</div>
          <div class="origin__sub">
            {{ picture.picWidth }} × {{ picture.picHeight }} · {{ formatSize(picture.picSize) }}
          </div>
        </div>
        <a-button block @click="openDetail">查看图片详情</a-button>
      </aside>

      <!-- 结果 -->
      <section class="results">
        <div class="results__head">
          <div class="section-title">识图结果</div>
          <span class="results__count">
            共 <b class="tnum">{{ dataList.length }}</b> 条相似素材
          </span>
        </div>

        <div v-if="loading" class="result-grid">
          <div v-for="i in 8" :key="i" class="result-card">
            <div class="shimmer result-card__ph" />
          </div>
        </div>

        <div v-else-if="dataList.length" class="result-grid">
          <a
            v-for="(item, index) in dataList"
            :key="item.thumbUrl ?? index"
            class="result-card fade-up"
            :style="{ animationDelay: `${Math.min(index, 12) * 40}ms` }"
            :href="item.fromUrl"
            target="_blank"
            rel="noreferrer"
          >
            <img :src="item.thumbUrl" alt="相似图片" loading="lazy" />
            <span class="result-card__overlay">查看来源 <ExportOutlined /></span>
          </a>
        </div>

        <EmptyState
          v-else
          title="没有找到相似素材"
          description="换一张特征更清晰的图片试试，或者直接回到图库浏览。"
        >
          <template #icon><CompassOutlined /></template>
          <template #action>
            <a-button type="primary" @click="router.push('/gallery')">回到图库</a-button>
          </template>
        </EmptyState>
      </section>
    </div>
    <PictureDetailModal ref="detailModalRef" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import {
  ArrowLeftOutlined,
  CompassOutlined,
  ExportOutlined,
} from '@ant-design/icons-vue'
import {
  getPictureVoByIdUsingGet,
  searchPictureByPictureUsingPost,
} from '@/api/pictureController.ts'
import PageHeader from '@/components/ui/PageHeader.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import PictureDetailModal from '@/components/PictureDetailModal.vue'
import { formatSize } from '@/utils'

const route = useRoute()
const router = useRouter()

const pictureId = computed(() => route.query?.pictureId as string)
const picture = ref<API.PictureVO>({})
const detailModalRef = ref()
const openDetail = () => {
  if (picture.value?.id) {
    detailModalRef.value?.open(picture.value, [picture.value])
  }
}
const dataList = ref<API.ImageSearchResult[]>([])
const loading = ref(true)

// 原图详情
const fetchPictureDetail = async () => {
  try {
    const res = await getPictureVoByIdUsingGet({ id: pictureId.value })
    if (res.data.code === 0 && res.data.data) {
      picture.value = res.data.data
    } else {
      message.error('获取图片详情失败，' + res.data.message)
    }
  } catch (e: any) {
    message.error('获取图片详情失败：' + e.message)
  }
}

// 以图搜图
const fetchResultData = async () => {
  loading.value = true
  try {
    const res = await searchPictureByPictureUsingPost({ pictureId: pictureId.value })
    if (res.data.code === 0 && res.data.data) {
      dataList.value = res.data.data ?? []
    } else {
      message.error('获取数据失败，' + res.data.message)
    }
  } catch (e: any) {
    message.error('获取数据失败，' + e.message)
  }
  loading.value = false
}

onMounted(() => {
  fetchPictureDetail()
  fetchResultData()
})
</script>

<style scoped>
.search-layout {
  display: grid;
  grid-template-columns: 280px minmax(0, 1fr);
  gap: var(--gap-4);
  align-items: start;
}

/* 原图卡 */
.origin {
  position: sticky;
  top: calc(var(--header-h) + var(--gap-3));
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px;
}

.origin__label {
  font-size: 11px;
  font-weight: 750;
  letter-spacing: 0.14em;
  text-transform: uppercase;
  color: var(--ink-4);
}

.origin__frame {
  border-radius: var(--r-m);
  overflow: hidden;
  background: rgba(19, 26, 66, 0.04);
  border: 1px solid var(--line-glass);
  aspect-ratio: 4 / 5;
  display: grid;
  place-items: center;
}

.origin__frame img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.origin__ph {
  width: 100%;
  height: 100%;
}

.origin__name {
  font-weight: 700;
  color: var(--ink-1);
  font-size: 14px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.origin__sub {
  font-size: 12px;
  color: var(--ink-4);
}

.results {
  min-width: 0;
}

.results__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--gap-3);
  margin-bottom: var(--gap-3);
  flex-wrap: wrap;
}

.results__count {
  font-size: 13px;
  color: var(--ink-3);
}

.results__count b {
  color: var(--brand-ink);
}

.result-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(190px, 1fr));
  gap: var(--gap-3);
}

.result-card {
  position: relative;
  display: block;
  border-radius: var(--r-m);
  overflow: hidden;
  aspect-ratio: 1 / 1;
  background: rgba(19, 26, 66, 0.05);
  border: 1px solid var(--line-glass);
  box-shadow: var(--shadow-s);
  transition: transform var(--dur-2) var(--ease), box-shadow var(--dur-2) var(--ease);
}

.result-card img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.6s var(--ease);
}

.result-card:hover {
  transform: translateY(-4px);
  box-shadow: var(--shadow-l);
}

.result-card:hover img {
  transform: scale(1.07);
}

.result-card__overlay {
  position: absolute;
  inset: auto 0 0 0;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 10px;
  font-size: 12px;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(180deg, transparent, rgba(15, 21, 51, 0.72));
  opacity: 0;
  transform: translateY(8px);
  transition: all var(--dur-2) var(--ease);
}

.result-card:hover .result-card__overlay {
  opacity: 1;
  transform: none;
}

.result-card__ph {
  width: 100%;
  height: 100%;
}

@media (max-width: 900px) {
  .search-layout {
    grid-template-columns: 1fr;
  }

  .origin {
    position: static;
  }

  .origin__frame {
    aspect-ratio: 16 / 10;
  }
}
</style>
