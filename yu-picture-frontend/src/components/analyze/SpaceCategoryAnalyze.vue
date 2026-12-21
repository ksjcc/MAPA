<template>
  <div class="panel analyze-card">
    <header class="analyze-card__head">
      <span class="analyze-card__badge analyze-card__badge--cool"><AppstoreOutlined /></span>
      <div class="analyze-card__heading">
        <h3 class="analyze-card__title">空间图片分类分析</h3>
        <p class="analyze-card__desc">按图片分类对比「数量」与「总体积」的分布</p>
      </div>
      <span v-if="dataList.length" class="chip chip--ghost analyze-card__meta">
        {{ dataList.length }} 个分类
      </span>
    </header>

    <div class="analyze-card__body">
      <EmptyState
        v-if="!dataList.length"
        compact
        :title="loading ? '正在加载分类数据' : '暂无分类分析数据'"
        :description="
          loading ? '正在汇总空间内的图片分类，请稍候' : '当前范围还没有可统计的图片，上传后即可查看分类分布'
        "
      >
        <template #icon>
          <LoadingOutlined v-if="loading" spin />
          <AppstoreOutlined v-else />
        </template>
      </EmptyState>
      <v-chart
        v-else
        class="analyze-card__chart"
        :option="options"
        :loading="loading"
        autoresize
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import VChart from 'vue-echarts'
import 'echarts'
import { computed, ref, watchEffect } from 'vue'
import { getSpaceCategoryAnalyzeUsingPost } from '@/api/spaceAnalyzeController.ts'
import { message } from 'ant-design-vue'
import { AppstoreOutlined, LoadingOutlined } from '@ant-design/icons-vue'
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
const dataList = ref<API.SpaceCategoryAnalyzeResponse[]>([])
// 加载状态
const loading = ref(true)

// 获取数据
const fetchData = async () => {
  loading.value = true
  // 转换搜索参数
  const res = await getSpaceCategoryAnalyzeUsingPost({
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

/**
 * 监听变量，参数改变时触发数据的重新加载
 */
watchEffect(() => {
  fetchData()
})

// 图表选项
const options = computed(() => {
  const categories = dataList.value.map((item) => item.category)
  const countData = dataList.value.map((item) => item.count)
  const sizeData = dataList.value.map((item) =>
    ((item.totalSize ?? 0) / (1024 * 1024)).toFixed(2),
  ) // 转为 MB

  return {
    color: ['#347d70', '#83988a', '#d8c99a', '#8eaaa3'],
    tooltip: {
      trigger: 'axis',
      backgroundColor: 'rgba(255,255,255,0.96)',
      borderColor: 'rgba(19,26,66,0.08)',
      borderWidth: 1,
      textStyle: { color: '#3a4166', fontSize: 12 },
      extraCssText: 'box-shadow:0 12px 30px rgba(18,24,62,0.12);border-radius:12px;',
      axisPointer: {
        type: 'shadow',
        shadowStyle: { color: 'rgba(109,94,252,0.06)' },
      },
    },
    legend: {
      data: ['图片数量', '图片总大小'],
      bottom: 0,
      icon: 'roundRect',
      itemWidth: 10,
      itemHeight: 10,
      itemGap: 22,
      textStyle: { color: '#6c7595', fontSize: 12 },
    },
    grid: { left: 8, right: 8, top: 30, bottom: 38, containLabel: true },
    xAxis: {
      type: 'category',
      data: categories,
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: '#6c7595', fontSize: 11, interval: 0, hideOverlap: true, margin: 12 },
    },
    yAxis: [
      {
        type: 'value',
        name: '数量',
        nameTextStyle: { color: '#98a0bd', fontSize: 11, padding: [0, 0, 4, 0] },
        axisLine: { show: false },
        axisTick: { show: false },
        axisLabel: { color: '#6c7595', fontSize: 11 },
        splitLine: { lineStyle: { color: 'rgba(19,26,66,0.06)', type: 'dashed' } },
        minInterval: 1,
      },
      {
        type: 'value',
        name: '体积 (MB)',
        nameTextStyle: { color: '#98a0bd', fontSize: 11, padding: [0, 0, 4, 0] },
        axisLine: { show: false },
        axisTick: { show: false },
        axisLabel: { color: '#6c7595', fontSize: 11 },
        splitLine: { show: false },
      },
    ],
    series: [
      {
        name: '图片数量',
        type: 'bar',
        data: countData,
        yAxisIndex: 0,
        barWidth: 12,
        barGap: '30%',
        itemStyle: {
          borderRadius: [8, 8, 0, 0],
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 0,
            y2: 1,
            colorStops: [
              { offset: 0, color: '#8b7cff' },
              { offset: 1, color: '#817f6d' },
            ],
          },
        },
        emphasis: {
          itemStyle: { shadowBlur: 16, shadowColor: 'rgba(109,94,252,0.35)' },
        },
      },
      {
        name: '图片总大小',
        type: 'bar',
        data: sizeData,
        yAxisIndex: 1,
        barWidth: 12,
        itemStyle: {
          borderRadius: [8, 8, 0, 0],
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 0,
            y2: 1,
            colorStops: [
              { offset: 0, color: '#67e8f9' },
              { offset: 1, color: '#8eaaa3' },
            ],
          },
        },
        emphasis: {
          itemStyle: { shadowBlur: 16, shadowColor: 'rgba(34,211,238,0.4)' },
        },
      },
    ],
  }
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

/* ---------------- 头部 ---------------- */
.analyze-card__head {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-bottom: 14px;
  border-bottom: 1px solid rgba(19, 26, 66, 0.07);
}

.analyze-card__badge {
  width: 38px;
  height: 38px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 3px;
  font-size: 17px;
  color: #fff;
  background: var(--grad-brand);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.45),
    0 10px 20px -14px rgba(52, 92, 75, 0.18);
}

.analyze-card__badge--cool {
  background: var(--grad-cool);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.45),
    0 12px 22px -14px rgba(34, 211, 238, 0.95);
}

.analyze-card__heading {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.analyze-card__title {
  font-size: 16px;
  font-weight: 750;
  line-height: 1.35;
  letter-spacing: -0.02em;
  color: var(--ink-1);
}

.analyze-card__desc {
  margin-top: 2px;
  font-size: 12px;
  line-height: 1.5;
  color: var(--ink-3);
}

.analyze-card__meta {
  margin-left: auto;
}

/* ---------------- 主体 ---------------- */
.analyze-card__body {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
  min-height: 300px;
}

.analyze-card__chart {
  width: 100%;
  height: 316px;
}
</style>
