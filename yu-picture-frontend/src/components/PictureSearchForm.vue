<template>
  <div class="search-form panel">
    <div class="search-form__mode-row">
      <a-segmented
        v-model:value="mode"
        size="small"
        :options="[
          { label: '关键词查找', value: 'keyword' },
          { label: '语句查找', value: 'sentence' },
        ]"
        @change="onModeChange"
      />
      <span class="search-form__mode-tip">
        {{ mode === 'sentence' ? '用一句话描述画面、氛围或用途' : '按名称、简介和标签精确筛选' }}
      </span>
    </div>

    <div v-if="mode === 'keyword'" class="search-form__main">
      <a-input
        v-model:value="searchParams.searchText"
        class="search-form__keyword"
        size="large"
        allow-clear
        placeholder="搜索名称、简介或标签，例如：秋天 / 咖啡"
        @press-enter="doSearch"
      >
        <template #prefix><SearchOutlined /></template>
      </a-input>

      <a-select
        v-model:value="searchParams.tags"
        class="search-form__select"
        size="large"
        mode="tags"
        placeholder="标签"
        :options="tagOptions"
        allow-clear
      />

      <a-button type="primary" size="large" @click="doSearch">搜索</a-button>
      <a-button size="large" @click="doClear">重置</a-button>
      <a-button type="link" class="search-form__toggle" @click="advanced = !advanced">
        {{ advanced ? '收起筛选' : '更多筛选' }}
        <DownOutlined :class="{ 'is-open': advanced }" />
      </a-button>
    </div>

    <div v-else class="search-form__main">
      <a-input
        v-model:value="sentenceText"
        class="search-form__keyword"
        size="large"
        allow-clear
        placeholder="用一句话描述你想找的图片，例如：秋天氛围、适合做海报，要有咖啡和围巾"
        @press-enter="doSentenceSearch"
      >
        <template #prefix><SearchOutlined /></template>
      </a-input>
      <a-button type="primary" size="large" @click="doSentenceSearch">语句查找</a-button>
    </div>

    <!-- 高级筛选 -->
    <transition name="expand">
      <div v-show="mode === 'keyword' && advanced" class="search-form__advanced">
        <div class="field">
          <label>名称</label>
          <a-input v-model:value="searchParams.name" placeholder="图片名称" allow-clear />
        </div>
        <div class="field">
          <label>简介</label>
          <a-input v-model:value="searchParams.introduction" placeholder="简介关键词" allow-clear />
        </div>
        <div class="field">
          <label>格式</label>
          <a-input v-model:value="searchParams.picFormat" placeholder="jpg / png" allow-clear />
        </div>
        <div class="field">
          <label>宽度</label>
          <a-input-number v-model:value="searchParams.picWidth" class="field__number" />
        </div>
        <div class="field">
          <label>高度</label>
          <a-input-number v-model:value="searchParams.picHeight" class="field__number" />
        </div>
        <div class="field field--range">
          <label>编辑时间</label>
          <a-range-picker
            v-model:value="dateRange"
            show-time
            class="field__range"
            :placeholder="['开始时间', '结束时间']"
            format="YYYY/MM/DD HH:mm"
            :presets="rangePresets"
            @change="onRangeChange"
          />
        </div>
      </div>
    </transition>
  </div>
</template>
<script lang="ts" setup>
import { onMounted, reactive, ref, watch } from 'vue'
import dayjs from 'dayjs'
import { message } from 'ant-design-vue'
import { DownOutlined, SearchOutlined } from '@ant-design/icons-vue'
import { listPictureTagCategoryUsingGet } from '@/api/pictureController.ts'

interface Props {
  onSearch?: (searchParams: API.PictureQueryRequest) => void
  onSentenceSearch?: (text: string) => void
  initialSearchText?: string
}

const props = defineProps<Props>()
const mode = ref<'keyword' | 'sentence'>('keyword')
const sentenceText = ref(props.initialSearchText ?? '')

// 搜索条件（搜索关键词会随路由变化同步，例如从首页跳到图库搜索）
const searchParams = reactive<API.PictureQueryRequest>({
  searchText: props.initialSearchText ?? '',
})
const advanced = ref(false)

watch(
  () => props.initialSearchText,
  (value) => {
    searchParams.searchText = value ?? ''
    sentenceText.value = value ?? ''
  },
)

const doSearch = () => {
  props.onSearch?.({ ...searchParams })
}

const onModeChange = (value: string | number) => {
  mode.value = value === 'sentence' ? 'sentence' : 'keyword'
}

const doSentenceSearch = () => {
  const text = sentenceText.value.trim()
  if (!text) {
    message.warning('请输入一句找图需求')
    return
  }
  props.onSentenceSearch?.(text)
}

// 标签选项
const tagOptions = ref<{ value: string; label: string }[]>([])

const getTagCategoryOptions = async () => {
  const res = await listPictureTagCategoryUsingGet()
  if (res.data.code === 0 && res.data.data) {
    tagOptions.value = (res.data.data.tagList ?? []).map((data: string) => ({
      value: data,
      label: data,
    }))
  } else {
    message.error('获取标签列表失败，' + res.data.message)
  }
}

onMounted(getTagCategoryOptions)

// 时间范围
const dateRange = ref<[]>([])
const onRangeChange = (dates: any[]) => {
  if (dates?.length >= 2) {
    searchParams.startEditTime = dates[0].toDate()
    searchParams.endEditTime = dates[1].toDate()
  } else {
    searchParams.startEditTime = undefined
    searchParams.endEditTime = undefined
  }
}

const rangePresets = ref([
  { label: '过去 7 天', value: [dayjs().add(-7, 'd'), dayjs()] },
  { label: '过去 14 天', value: [dayjs().add(-14, 'd'), dayjs()] },
  { label: '过去 30 天', value: [dayjs().add(-30, 'd'), dayjs()] },
  { label: '过去 90 天', value: [dayjs().add(-90, 'd'), dayjs()] },
])

// 重置
const doClear = () => {
  Object.keys(searchParams).forEach((key) => {
    ;(searchParams as any)[key] = undefined
  })
  dateRange.value = []
  props.onSearch?.({})
}
</script>

<style scoped>
.search-form {
  padding: 14px 16px;
  margin-bottom: var(--gap-3);
}

.search-form__mode-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}

.search-form__mode-tip {
  font-size: 11.5px;
  color: var(--ink-4);
}

.search-form__main {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.search-form__keyword {
  flex: 1 1 280px;
  min-width: 200px;
  border-radius: var(--r-pill) !important;
  padding-inline: 16px !important;
}

.search-form__select {
  flex: 0 1 160px;
}

.search-form__select :deep(.ant-select-selector) {
  border-radius: var(--r-pill) !important;
}

.search-form__toggle {
  margin-left: auto;
  font-weight: 650;
}

.search-form__toggle :deep(svg) {
  transition: transform var(--dur-2) var(--ease);
}

.search-form__toggle :deep(svg.is-open) {
  transform: rotate(180deg);
}

.search-form__advanced {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(180px, 1fr));
  gap: 12px;
  margin-top: 14px;
  padding-top: 14px;
  border-top: 1px dashed var(--line-strong);
}

.field {
  display: flex;
  flex-direction: column;
  gap: 5px;
  min-width: 0;
}

.field label {
  font-size: 11.5px;
  font-weight: 700;
  color: var(--ink-4);
  letter-spacing: 0.04em;
}

.field__number {
  width: 100%;
}

.field--range {
  grid-column: span 2;
}

.field__range {
  width: 100%;
}

.expand-enter-active,
.expand-leave-active {
  transition: opacity 0.25s var(--ease), transform 0.25s var(--ease);
}

.expand-enter-from,
.expand-leave-to {
  opacity: 0;
  transform: translateY(-6px);
}

@media (max-width: 640px) {
  .field--range {
    grid-column: span 1;
  }
}
</style>
