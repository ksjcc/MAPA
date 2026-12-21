<template>
  <div class="panel analyze-card">
    <div class="analyze-card__head">
      <span class="analyze-card__badge"><TagOutlined /></span>
      <div class="analyze-card__title-wrap">
        <div class="analyze-card__title">空间图片标签分析</div>
        <div class="analyze-card__subtitle">字号与色深代表该标签下的图片数量</div>
      </div>
      <span class="chip chip--ghost analyze-card__count">{{ tagList.length }} 个标签</span>
    </div>

    <div class="analyze-card__body">
      <div v-if="loading" class="tag-loading">
        <LoadingOutlined spin />
        <span>正在加载…</span>
      </div>
      <EmptyState
        v-else-if="!tagList.length"
        compact
        title="暂无标签数据"
        description="给图片补充标签后，这里会显示热度分布"
      >
        <template #icon><TagOutlined /></template>
      </EmptyState>

      <div v-else class="tag-cloud">
        <span
          v-for="(tag, index) in tagList"
          :key="tag.name"
          class="tag-bubble"
          :class="`tag-bubble--${index % 5}`"
          :style="{ '--weight': tag.weight }"
          :title="`${tag.name}：${tag.count} 张`"
        >
          <span class="tag-bubble__name">{{ tag.name }}</span>
          <span class="tag-bubble__count">{{ tag.count }}</span>
        </span>
      </div>

      <div v-if="!loading && tagList.length" class="tag-legend">
        <span class="tag-legend__label">TOP 3</span>
        <span v-for="(tag, index) in tagList.slice(0, 3)" :key="tag.name" class="tag-legend__item">
          <b>{{ index + 1 }}</b>
          {{ tag.name }} · {{ tag.count }} 张
        </span>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watchEffect } from 'vue'
import { message } from 'ant-design-vue'
import { LoadingOutlined, TagOutlined } from '@ant-design/icons-vue'
import { getSpaceTagAnalyzeUsingPost } from '@/api/spaceAnalyzeController.ts'
import EmptyState from '@/components/ui/EmptyState.vue'

interface Props {
  queryAll?: boolean
  queryPublic?: boolean
  spaceId?: number | string
}

const props = withDefaults(defineProps<Props>(), {
  queryAll: false,
  queryPublic: false,
})

// 图表数据
const dataList = ref<API.SpaceTagAnalyzeResponse[]>([])
// 加载状态
const loading = ref(true)

// 获取数据
const fetchData = async () => {
  loading.value = true
  const res = await getSpaceTagAnalyzeUsingPost({
    queryAll: props.queryAll,
    queryPublic: props.queryPublic,
    spaceId: props.spaceId,
  })
  if (res.data.code === 0 && res.data.data) {
    dataList.value = res.data.data ?? []
  } else {
    message.error('获取数据失败，' + res.data.message)
  }
  loading.value = false
}

watchEffect(() => {
  fetchData()
})

/**
 * 标签 → 气泡：
 * weight（0.35~1）映射为字号与透明度，保证最多的标签最醒目
 */
const tagList = computed(() => {
  const source = [...dataList.value]
    .map((item) => ({ name: item.tag ?? '未命名', count: item.count ?? 0 }))
    .filter((item) => item.name)
    .sort((a, b) => b.count - a.count)
    .slice(0, 24)

  if (!source.length) {
    return []
  }
  const max = source[0].count || 1
  const min = source[source.length - 1].count || 0
  const span = Math.max(1, max - min)

  return source.map((item) => ({
    ...item,
    weight: Math.round((0.35 + (0.65 * (item.count - min)) / span) * 100) / 100,
  }))
})
</script>

<style scoped>
.analyze-card {
  height: 100%;
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 18px 20px 20px;
}

.analyze-card__head {
  display: flex;
  align-items: center;
  gap: 10px;
}

.analyze-card__badge {
  width: 38px;
  height: 38px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 3px;
  background: var(--grad-warm);
  color: #fff;
  font-size: 16px;
  box-shadow: 0 8px 18px -14px rgba(52, 92, 75, 0.18);
}

.analyze-card__title-wrap {
  min-width: 0;
  flex: 1;
}

.analyze-card__title {
  font-size: 15px;
  font-weight: 750;
  letter-spacing: -0.01em;
  color: var(--ink-1);
}

.analyze-card__subtitle {
  font-size: 11.5px;
  color: var(--ink-4);
}

.analyze-card__count {
  flex: none;
}

.analyze-card__body {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.tag-loading {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: var(--ink-4);
  font-size: 12.5px;
}

/* 标签云 */
.tag-cloud {
  flex: 1;
  min-height: 220px;
  display: flex;
  flex-wrap: wrap;
  align-content: center;
  justify-content: center;
  gap: 10px 12px;
  padding: 18px 12px;
  border-radius: var(--r-m);
  background: radial-gradient(120% 100% at 50% 0%, rgba(104, 158, 136, 0.1), transparent 70%),
    rgba(255, 255, 255, 0.5);
  border: 1px solid var(--line-glass);
  overflow: hidden;
}

.tag-bubble {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: calc(4px + var(--weight) * 6px) calc(10px + var(--weight) * 8px);
  border-radius: 3px;
  font-size: calc(11px + var(--weight) * 9px);
  font-weight: calc(550 + var(--weight) * 200);
  line-height: 1.2;
  cursor: default;
  transition: transform var(--dur-2) var(--ease), box-shadow var(--dur-2) var(--ease);
  max-width: 100%;
}

.tag-bubble:hover {
  transform: translateY(-3px) scale(1.04);
  box-shadow: var(--shadow-m);
  z-index: 1;
}

.tag-bubble__name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tag-bubble__count {
  font-size: 0.72em;
  opacity: 0.7;
  font-variant-numeric: tabular-nums;
}

.tag-bubble--0 {
  background: linear-gradient(135deg, rgba(52, 125, 112, 0.14), rgba(52, 125, 112, 0.05));
  border: 1px solid rgba(52, 125, 112, 0.22);
  color: #245f55;
}

.tag-bubble--1 {
  background: linear-gradient(135deg, rgba(216, 201, 154, 0.3), rgba(216, 201, 154, 0.12));
  border: 1px solid rgba(171, 151, 91, 0.28);
  color: #be185d;
}

.tag-bubble--2 {
  background: linear-gradient(135deg, rgba(34, 211, 238, 0.2), rgba(34, 211, 238, 0.07));
  border: 1px solid rgba(34, 211, 238, 0.28);
  color: #0e7490;
}

.tag-bubble--3 {
  background: linear-gradient(135deg, rgba(255, 184, 107, 0.22), rgba(255, 184, 107, 0.08));
  border: 1px solid rgba(255, 184, 107, 0.3);
  color: #b45309;
}

.tag-bubble--4 {
  background: linear-gradient(135deg, rgba(34, 197, 94, 0.18), rgba(34, 197, 94, 0.07));
  border: 1px solid rgba(34, 197, 94, 0.26);
  color: #15803d;
}

/* TOP3 */
.tag-legend {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  padding-top: 12px;
  border-top: 1px dashed var(--line-strong);
  font-size: 11.5px;
  color: var(--ink-3);
}

.tag-legend__label {
  padding: 2px 8px;
  border-radius: 2px;
  background: var(--grad-brand-soft);
  color: var(--brand-ink);
  font-weight: 750;
  letter-spacing: 0.06em;
}

.tag-legend__item {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.tag-legend__item b {
  width: 16px;
  height: 16px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: rgba(19, 26, 66, 0.06);
  color: var(--ink-2);
  font-size: 10px;
}
</style>
