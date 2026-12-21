<template>
  <div class="page public-gallery">
    <PageHeader eyebrow="DISCOVER YOUR NEXT IDEA" title="公共灵感图库" subtitle="按关键词和标签，找到下一次创作的画面。">
      <template #actions><a-button type="primary" @click="router.push('/add_picture')"><Plus :size="16" /> 上传图片</a-button></template>
    </PageHeader>
    <PictureSearchForm
      :onSearch="search"
      :onSentenceSearch="goSentenceSearch"
      :initialSearchText="String(route.query.searchText || '')"
    />
    <div class="gallery-scroll">
      <div class="section-head"><h2 class="section-title">{{ params.searchText ? `“${params.searchText}”的搜索结果` : '全部图片' }}</h2><span>{{ total }} 张图片</span></div>
      <div v-if="error" class="gallery-error panel" role="status"><CloudOff :size="32" /><h3>图库暂时无法加载</h3><p>{{ error }}</p><a-button @click="fetchPictures">重新加载</a-button></div>
      <PictureList v-else :data-list="pictures" :loading="loading" />
      <a-pagination v-if="total > 0 && !error" v-model:current="params.current" v-model:page-size="params.pageSize" :total="total" :page-size-options="['12', '24', '36']" show-size-changer @change="fetchPictures" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { CloudOff, Plus } from 'lucide-vue-next'
import PageHeader from '@/components/ui/PageHeader.vue'
import PictureSearchForm from '@/components/PictureSearchForm.vue'
import PictureList from '@/components/PictureList.vue'
import { listPictureVoByPageUsingPost } from '@/api/pictureController'

const route = useRoute()
const router = useRouter()
const params = ref<API.PictureQueryRequest>({ current: 1, pageSize: 24, sortField: 'createTime', sortOrder: 'descend', searchText: String(route.query.searchText || '') })
const pictures = ref<API.PictureVO[]>([])
const total = ref(0)
const loading = ref(true)
const error = ref('')
let requestId = 0
async function fetchPictures() {
  const currentRequest = ++requestId
  loading.value = true
  error.value = ''
  try {
    const response = await listPictureVoByPageUsingPost({ ...params.value })
    if (currentRequest !== requestId) return
    if (response.data.code !== 0 || !response.data.data) throw new Error(response.data.message || '请稍后重试')
    pictures.value = response.data.data.records || []
    total.value = response.data.data.total || 0
  } catch (cause) {
    if (currentRequest === requestId) error.value = cause instanceof Error ? cause.message : '连接失败，请重试'
  } finally {
    if (currentRequest === requestId) loading.value = false
  }
}
function search(query: API.PictureQueryRequest) {
  // 每次搜索都从空白条件开始，避免重置后仍保留上一次的筛选条件
  params.value = {
    current: 1,
    pageSize: params.value.pageSize,
    sortField: params.value.sortField,
    sortOrder: params.value.sortOrder,
    ...query,
  }
  fetchPictures()
}
function goSentenceSearch(text: string) {
  router.push({ path: '/search', query: { mode: 'sentence', q: text } })
}
watch(() => route.query.searchText, (value) => { search({ searchText: String(value || '') }) })
onMounted(fetchPictures)
</script>

<style scoped>
.public-gallery {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  padding-top: 12px;
  padding-bottom: 14px;
}
.public-gallery > :deep(.page-head),
.public-gallery > :deep(.search-form) { flex: none; }
.gallery-scroll { flex: 1; min-height: 0; overflow-y: auto; padding-right: 3px; }
.section-head { margin: 12px 0 10px; }
.section-head > span { color: var(--ink-3); font-size: 12px; }
.gallery-error { display: flex; min-height: 260px; flex-direction: column; align-items: center; justify-content: center; gap: 12px; text-align: center; }
.gallery-error > svg { color: #9181d4; }
.gallery-error > h3 { margin: 0; color: var(--ink-1); }
.gallery-error > p { color: var(--ink-3); }
.ant-pagination { margin-top: 14px; text-align: center; }
</style>
