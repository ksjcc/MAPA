<template>
  <div id="searchPage" class="page search-page">
    <header class="search-hero">
      <div class="search-hero__copy">
        <span class="eyebrow"><span class="eyebrow__dot" />SMART SEARCH · 智能搜索</span>
        <h1 class="search-hero__title">语句查找 <span class="search-hero__or">/</span> 关键词查找</h1>
        <p class="search-hero__desc">
          用一句自然语言描述你想要的画面，或者像传统图库一样输入名称、标签关键词。批量抓取入口已由智能搜索替代。
        </p>
      </div>
      <div class="search-hero__tips">
        <span class="chip chip--ghost"><ThunderboltOutlined /> 语句查找会解析意图</span>
        <span class="chip chip--ghost"><SearchOutlined /> 关键词查找即时匹配</span>
      </div>
    </header>

    <section class="search-box panel">
      <div class="search-box__modes">
        <button
          type="button"
          class="mode-btn"
          :class="{ 'is-active': mode === 'sentence' }"
          @click="setMode('sentence')"
        >
          <ThunderboltOutlined />
          <span>语句查找</span>
          <small>描述场景、氛围或用途</small>
        </button>
        <button
          type="button"
          class="mode-btn"
          :class="{ 'is-active': mode === 'keyword' }"
          @click="setMode('keyword')"
        >
          <SearchOutlined />
          <span>关键词查找</span>
          <small>名称 / 标签 / AI 文本</small>
        </button>
      </div>

      <div class="search-box__bar">
        <a-input
          v-model:value="query"
          class="search-box__input"
          size="large"
          allow-clear
          :placeholder="
            mode === 'sentence'
              ? '例如：找几张秋天氛围、适合做海报的图片，要有咖啡和围巾'
              : '例如：秋天 / 咖啡 / 海报'
          "
          @press-enter="submitSearch"
        >
          <template #prefix><SearchOutlined /></template>
        </a-input>
        <a-button type="primary" size="large" :loading="loading" @click="submitSearch">
          {{ mode === 'sentence' ? '语句查找' : '关键词查找' }}
        </a-button>
      </div>

      <div class="search-box__examples">
        <span class="search-box__examples-label">试试</span>
        <button
          v-for="example in examples[mode]"
          :key="example"
          type="button"
          class="example"
          @click="useExample(example)"
        >
          {{ example }}
        </button>
      </div>
    </section>

    <section class="search-results">
      <div v-if="loading" class="search-state panel">
        <span class="search-spinner"><LoadingOutlined /></span>
        <b>{{ mode === 'sentence' ? '正在理解你的语句并整理检索方向…' : '正在查找图片…' }}</b>
        <span>请稍候</span>
      </div>

      <!-- 语句查找结果 -->
      <template v-else-if="mode === 'sentence'">
        <template v-if="intent">
          <div class="intent-panel panel">
            <div class="intent-panel__main">
              <span class="intent-panel__label">意图理解</span>
              <div class="intent-panel__text">{{ intent.intent || intent.rawQuery || query }}</div>
              <div class="intent-panel__chips">
                <span v-if="intent.task" class="chip chip--ghost">任务：{{ intent.task }}</span>
                <span v-if="intent.mood" class="chip chip--violet">氛围：{{ intent.mood }}</span>
                <span v-for="item in intent.mustInclude ?? []" :key="item" class="chip chip--grad">
                  必须包含 {{ item }}
                </span>
                <span v-if="intent.fallback" class="chip chip--danger">已降级为直接检索</span>
              </div>
            </div>
            <div class="intent-panel__stat">
              <b>{{ sentenceGroups.length }}</b>
              <span>个检索方向</span>
            </div>
          </div>

          <div v-if="sentenceError" class="search-state panel">
            <b>{{ sentenceError }}</b>
            <span>请换个说法再试试。</span>
          </div>

          <div v-else class="sentence-groups">
            <section
              v-for="group in sentenceGroups"
              :key="group.id"
              class="group-card panel fade-up"
            >
              <header class="group-card__head">
                <div class="group-card__title-wrap">
                  <span class="group-card__index">{{ group.index }}</span>
                  <div>
                    <h3>{{ group.title ? `《${group.title}》` : group.name }}</h3>
                    <p v-if="group.title" class="group-card__direction">{{ group.name }}</p>
                    <p v-if="group.narrative" class="group-card__narrative">{{ group.narrative }}</p>
                    <p v-else-if="group.rationale" class="group-card__rationale">{{ group.rationale }}</p>
                  </div>
                </div>
                <span class="group-card__count">{{ group.pictures.length }} 张</span>
              </header>
              <div v-if="group.pictures.length" class="group-card__grid">
                <button
                  v-for="picture in group.pictures"
                  :key="picture.id"
                  type="button"
                  class="result-card"
                  :title="picture.matchReason || picture.name || '查看图片'"
                  @click="openPicture(picture)"
                >
                  <img
                    v-if="picture.thumbnailUrl || picture.url"
                    :src="picture.thumbnailUrl ?? picture.url"
                    :alt="picture.name || '图片'"
                    loading="lazy"
                  />
                  <div class="result-card__meta">
                    <span class="result-card__name">{{ picture.name || '查看图片' }}</span>
                    <span v-if="picture.matchReason" class="result-card__reason">
                      {{ picture.matchReason }}
                    </span>
                  </div>
                </button>
              </div>
              <div v-else class="group-card__empty">这个方向暂时没有找到匹配图片</div>
              <div v-if="group.keywords.length" class="group-card__keywords">
                <span v-for="kw in group.keywords" :key="kw" class="chip chip--ghost">{{ kw }}</span>
              </div>
            </section>
          </div>
        </template>
        <div v-else class="search-state panel">
          <span class="search-state__icon"><ThunderboltOutlined /></span>
          <b>用一句话描述你想找的图片</b>
          <span>例如“秋天氛围、适合做海报，要有咖啡和围巾”。</span>
        </div>
      </template>

      <!-- 关键词查找结果 -->
      <template v-else>
        <div v-if="keywordSearched" class="keyword-result">
          <div class="keyword-result__head">
            <div class="keyword-result__title">
              <SearchOutlined />
              <span>“{{ keywordParams.searchText }}”的搜索结果</span>
              <span class="keyword-result__count">{{ keywordTotal }} 张</span>
            </div>
          </div>
          <div class="keyword-result__scroll">
            <PictureList :data-list="keywordPictures" :loading="false" :on-reload="fetchKeyword" />
          </div>
          <div v-if="keywordTotal > 0" class="keyword-result__pager">
            <a-pagination
              v-model:current="keywordParams.current"
              v-model:page-size="keywordParams.pageSize"
              :total="keywordTotal"
              :page-size-options="['12', '24', '36']"
              :show-size-changer="true"
              :show-total="(t: number) => `共 ${t} 张`"
              size="small"
              @change="onPageChange"
            />
          </div>
        </div>
        <div v-else class="search-state panel">
          <span class="search-state__icon"><SearchOutlined /></span>
          <b>输入关键词查找图片</b>
          <span>支持图片名称、简介、标签以及 AI 识别文本。</span>
        </div>
      </template>
    </section>
    <PictureDetailModal ref="detailModalRef" @deleted="onDetailDeleted" />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import {
  LoadingOutlined,
  SearchOutlined,
  ThunderboltOutlined,
} from '@ant-design/icons-vue'
import PictureList from '@/components/PictureList.vue'
import PictureDetailModal from '@/components/PictureDetailModal.vue'
import { listPictureVoByPageUsingPost } from '@/api/pictureController.ts'
import { searchPlanUsingPost } from '@/api/planController.ts'

type SearchMode = 'sentence' | 'keyword'

interface SentenceGroupResult {
  id: string
  index: string
  name: string
  title?: string
  narrative?: string
  rationale?: string
  keywords: string[]
  tags?: string[]
  coverage?: string
  pictures: API.PictureVO[]
}

const route = useRoute()
const router = useRouter()

const mode = ref<SearchMode>('sentence')
const query = ref('')
const loading = ref(false)
const keywordSearched = ref(false)

const examples: Record<SearchMode, string[]> = {
  sentence: [
    '秋天氛围、适合做海报的图片，要有咖啡和围巾',
    '推荐一些适合咖啡品牌公众号封面的素材',
    '极简留白的高级感产品图',
  ],
  keyword: ['秋天', '咖啡', '海报', '极简', '风景'],
}

// ---------- 关键词搜索 ----------
const keywordPictures = ref<API.PictureVO[]>([])
const keywordTotal = ref(0)
const keywordParams = reactive<API.PictureQueryRequest>({
  current: 1,
  pageSize: 12,
  searchText: '',
  sortField: 'createTime',
  sortOrder: 'descend',
})

const fetchKeyword = async () => {
  loading.value = true
  keywordSearched.value = true
  try {
    const res = await listPictureVoByPageUsingPost({ ...keywordParams })
    if (res.data.code === 0 && res.data.data) {
      keywordPictures.value = res.data.data.records ?? []
      keywordTotal.value = res.data.data.total ?? 0
    } else {
      keywordPictures.value = []
      keywordTotal.value = 0
      message.error('搜索失败：' + (res.data.message || '未知错误'))
    }
  } catch (e: any) {
    keywordPictures.value = []
    keywordTotal.value = 0
    message.error('搜索失败：' + (e?.message ?? '网络异常'))
  } finally {
    loading.value = false
  }
}

const onPageChange = (page: number, pageSize: number) => {
  keywordParams.current = page
  keywordParams.pageSize = pageSize
  fetchKeyword()
}

// ---------- 语句搜索 ----------
const intent = ref<API.SearchIntent>()
const sentenceGroups = ref<SentenceGroupResult[]>([])
const sentenceError = ref('')

const fetchSentence = async (text: string) => {
  loading.value = true
  intent.value = undefined
  sentenceGroups.value = []
  sentenceError.value = ''
  try {
    const res = await searchPlanUsingPost({ query: text })
    if (res.data.code !== 0 || !res.data.data) {
      throw new Error(res.data.message || '语句搜索失败')
    }
    const data = res.data.data
    intent.value = data.intent
    const groups = data.groups ?? []
    sentenceGroups.value = groups.map((group, index) => ({
      id: `${group.id ?? index + 1}-${index}`,
      index: String(index + 1).padStart(2, '0'),
      name: group.name || `推荐方向 ${index + 1}`,
      title: group.title,
      narrative: group.narrative,
      rationale: group.rationale,
      keywords: group.keywords ?? [],
      tags: group.tags ?? [],
      coverage: group.coverage,
      pictures: group.pictures ?? [],
    }))
    if (!sentenceGroups.value.length) {
      sentenceError.value = '暂时没有找到可用的配图方向，换一种说法再试试'
    }
  } catch (e: any) {
    sentenceError.value = e?.message ?? '语句搜索失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

// ---------- 图片详情弹窗 ----------
const detailModalRef = ref()
const openPicture = (picture: API.PictureVO) => {
  const allPictures = sentenceGroups.value.flatMap((group) => group.pictures ?? [])
  detailModalRef.value?.open(picture, allPictures)
}
const onDetailDeleted = (id: number | string) => {
  sentenceGroups.value = sentenceGroups.value
    .map((group) => ({
      ...group,
      pictures: (group.pictures ?? []).filter((picture) => picture.id !== id),
    }))
    .filter((group) => (group.pictures ?? []).length > 0)
}

// ---------- 路由与搜索入口 ----------
let lastExecutedKey = ''

const executeSearch = (text: string, searchMode: SearchMode) => {
  const trimmed = text.trim()
  if (!trimmed) {
    message.warning(searchMode === 'sentence' ? '请输入一句找图需求' : '请输入查找关键词')
    return
  }
  lastExecutedKey = `${searchMode}|${trimmed}`
  if (searchMode === 'keyword') {
    keywordParams.searchText = trimmed
    keywordParams.current = 1
    fetchKeyword()
  } else {
    fetchSentence(trimmed)
  }
}

const submitSearch = () => {
  const text = query.value.trim()
  if (!text) {
    message.warning(mode.value === 'sentence' ? '请输入一句找图需求' : '请输入查找关键词')
    return
  }
  const nextKey = `${mode.value}|${text}`
  router.replace({ path: '/search', query: { mode: mode.value, q: text } })
  if (nextKey === lastExecutedKey) {
    executeSearch(text, mode.value)
  }
}

const setMode = (nextMode: SearchMode) => {
  if (mode.value === nextMode) return
  mode.value = nextMode
  router.replace({ path: '/search', query: query.value ? { mode: nextMode, q: query.value } : { mode: nextMode } })
}

const useExample = (example: string) => {
  query.value = example
  submitSearch()
}

const applyRouteQuery = () => {
  const q = String(route.query.q ?? '')
  const nextMode: SearchMode = route.query.mode === 'keyword' ? 'keyword' : 'sentence'
  mode.value = nextMode
  query.value = q
  const key = `${nextMode}|${q.trim()}`
  if (!q.trim()) {
    lastExecutedKey = ''
    intent.value = undefined
    sentenceGroups.value = []
    sentenceError.value = ''
    keywordSearched.value = false
    keywordPictures.value = []
    keywordTotal.value = 0
    return
  }
  if (key !== lastExecutedKey) {
    executeSearch(q, nextMode)
  }
}

watch(
  () => route.query,
  () => {
    if (route.path === '/search') applyRouteQuery()
  },
)

onMounted(applyRouteQuery)
</script>

<style scoped>
.search-page {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  padding-top: 14px;
  padding-bottom: 16px;
}

.search-hero {
  flex: none;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 12px;
}

.search-hero__title {
  margin-top: 6px;
  font-size: clamp(24px, 2.3vw, 34px);
  font-weight: 800;
  letter-spacing: -0.035em;
  line-height: 1.15;
  color: var(--ink-1);
}

.search-hero__or {
  color: var(--ink-4);
  font-weight: 500;
  margin: 0 4px;
}

.search-hero__desc {
  margin-top: 6px;
  color: var(--ink-3);
  font-size: 13px;
  max-width: 780px;
}

.search-hero__tips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  justify-content: flex-end;
  flex: none;
}

.search-box {
  flex: none;
  padding: 14px 16px;
  margin-bottom: 12px;
  border-radius: var(--r-l);
}

.search-box__modes {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}

.mode-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 12px;
  border-radius: var(--r-m);
  border: 1px solid var(--line-glass);
  background: rgba(255, 255, 255, 0.72);
  color: var(--ink-2);
  cursor: pointer;
  transition: all var(--dur-2) var(--ease);
}

.mode-btn small {
  color: var(--ink-4);
  font-size: 11px;
}

.mode-btn span {
  font-size: 13px;
  font-weight: 700;
}

.mode-btn.is-active {
  border-color: var(--brand-1);
  background: var(--grad-brand-soft);
  color: var(--brand-ink);
  box-shadow: inset 0 0 0 1px rgba(115, 89, 238, 0.25);
}

.mode-btn.is-active small {
  color: var(--ink-3);
}

.search-box__bar {
  display: flex;
  gap: 10px;
}

.search-box__input {
  flex: 1;
  border-radius: var(--r-pill) !important;
  padding-inline: 16px !important;
}

.search-box__examples {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 10px;
}

.search-box__examples-label {
  color: var(--ink-4);
  font-size: 11.5px;
  margin-right: 2px;
}

.example {
  padding: 4px 10px;
  border-radius: var(--r-pill);
  border: 1px solid var(--line);
  background: rgba(255, 255, 255, 0.65);
  color: var(--ink-3);
  font-size: 11.5px;
  cursor: pointer;
  transition: all var(--dur-2) var(--ease);
}

.example:hover {
  border-color: rgba(115, 89, 238, 0.35);
  color: var(--brand-ink);
  background: rgba(115, 89, 238, 0.06);
}

.search-results {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding-right: 2px;
}

.search-state {
  min-height: 240px;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: var(--ink-3);
  text-align: center;
}

.search-state b {
  color: var(--ink-1);
  font-size: 15px;
}

.search-state__icon,
.search-spinner {
  display: grid;
  place-items: center;
  width: 54px;
  height: 54px;
  border-radius: 14px;
  background: linear-gradient(150deg, #f1edff, #eef4ef);
  color: var(--brand-1);
  font-size: 24px;
}

.intent-panel {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 12px 16px;
  margin-bottom: 12px;
  border-radius: var(--r-l);
}

.intent-panel__label {
  color: var(--ink-4);
  font-size: 11.5px;
  font-weight: 700;
  letter-spacing: 0.06em;
}

.intent-panel__text {
  margin: 3px 0 6px;
  color: var(--ink-1);
  font-size: 14px;
  font-weight: 700;
}

.intent-panel__chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.intent-panel__stat {
  display: flex;
  flex-direction: column;
  align-items: center;
  flex: none;
  padding: 0 10px;
}

.intent-panel__stat b {
  font-size: 24px;
  line-height: 1.1;
  color: var(--brand-ink);
}

.intent-panel__stat span {
  font-size: 11px;
  color: var(--ink-4);
}

.sentence-groups {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(300px, 1fr));
  gap: 12px;
}

.group-card {
  padding: 14px;
  border-radius: var(--r-l);
}

.group-card__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 10px;
}

.group-card__title-wrap {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  min-width: 0;
}

.group-card__index {
  flex: none;
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  border-radius: 8px;
  background: var(--grad-brand);
  color: #fff;
  font-size: 12px;
  font-weight: 800;
}

.group-card h3 {
  font-size: 14px;
  color: var(--ink-1);
}

.group-card p {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--ink-4);
  line-height: 1.5;
}

.group-card__direction {
  font-size: 11px;
  letter-spacing: 0.02em;
}

.group-card__narrative {
  margin-top: 6px !important;
  color: var(--ink-3, #595959) !important;
  font-size: 12.5px !important;
  line-height: 1.8 !important;
  text-align: justify;
  white-space: pre-wrap;
}

.group-card__count {
  flex: none;
  font-size: 11px;
  color: var(--ink-4);
}

.group-card__grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 7px;
}

.result-card {
  position: relative;
  min-width: 0;
  aspect-ratio: 1.1;
  padding: 0;
  overflow: hidden;
  border: 0;
  border-radius: 6px;
  background: var(--color-surface-card);
  cursor: pointer;
}

.result-card img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.35s var(--ease);
}

.result-card:hover img {
  transform: scale(1.05);
}

.result-card__meta {
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  display: flex;
  flex-direction: column;
  gap: 1px;
  padding: 16px 6px 5px;
  background: linear-gradient(transparent, rgba(30, 36, 32, 0.78));
  color: #fff;
  text-align: left;
}

.result-card__name,
.result-card__reason {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.result-card__name {
  font-size: 10px;
}

.result-card__reason {
  font-size: 9px;
  line-height: 1.35;
  opacity: 0.86;
}

.group-card__empty {
  padding: 26px 10px;
  text-align: center;
  color: var(--ink-4);
  font-size: 12px;
  border: 1px dashed var(--line);
  border-radius: 8px;
}

.group-card__keywords {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  margin-top: 10px;
}

.keyword-result {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}

.keyword-result__head {
  flex: none;
  margin-bottom: 8px;
}

.keyword-result__title {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--ink-1);
  font-size: 14px;
  font-weight: 750;
}

.keyword-result__count {
  color: var(--ink-4);
  font-size: 11.5px;
  font-weight: 500;
}

.keyword-result__scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding-right: 2px;
}

.keyword-result__pager {
  flex: none;
  display: flex;
  justify-content: center;
  padding-top: 10px;
}

@media (max-width: 900px) {
  .search-hero {
    flex-direction: column;
    align-items: flex-start;
  }

  .search-hero__tips {
    justify-content: flex-start;
  }
}
</style>
