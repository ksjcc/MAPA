<template>
  <div class="panel analyze-card">
    <header class="analyze-card__head">
      <span class="analyze-card__badge analyze-card__badge--warm"><TrophyOutlined /></span>
      <div class="analyze-card__heading">
        <h3 class="analyze-card__title">空间使用排行分析</h3>
        <p class="analyze-card__desc">按空间已用容量降序排列的 Top {{ dataList.length || 10 }}</p>
      </div>
      <span v-if="dataList.length" class="chip chip--ghost analyze-card__meta">容量排行</span>
    </header>

    <div class="analyze-card__body">
      <EmptyState
        v-if="!dataList.length"
        compact
        :title="loading ? '正在加载空间排行' : '暂无空间排行数据'"
        :description="
          loading ? '正在统计各空间已用容量，请稍候' : '当前还没有可参与排行的空间，创建空间并上传图片后即可查看'
        "
      >
        <template #icon>
          <LoadingOutlined v-if="loading" spin />
          <TrophyOutlined v-else />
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
import { getSpaceRankAnalyzeUsingPost } from '@/api/spaceAnalyzeController.ts'
import { message } from 'ant-design-vue'
import { LoadingOutlined, TrophyOutlined } from '@ant-design/icons-vue'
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
const dataList = ref<API.Space[]>([])
// 加载状态
const loading = ref(true)

// 获取数据
const fetchData = async () => {
  loading.value = true
  // 转换搜索参数
  const res = await getSpaceRankAnalyzeUsingPost({
    queryAll: props.queryAll,
    queryPublic: props.queryPublic,
    spaceId: props.spaceId,
    topN: 10, // 后端默认是 10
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
  const spaceNames = dataList.value.map((item) => item.spaceName)
  const usageData = dataList.value.map((item) =>
    Number(((item.totalSize ?? 0) / (1024 * 1024)).toFixed(2)),
  ) // 转为 MB

  return {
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
      valueFormatter: (value: any) => `${value} MB`,
    },
    grid: { left: 8, right: 56, top: 8, bottom: 8, containLabel: true },
    xAxis: {
      type: 'value',
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: '#6c7595', fontSize: 11 },
      splitLine: { lineStyle: { color: 'rgba(19,26,66,0.06)', type: 'dashed' } },
    },
    yAxis: {
      type: 'category',
      data: spaceNames,
      inverse: true,
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: {
        color: '#6c7595',
        fontSize: 12,
        width: 96,
        overflow: 'truncate',
        margin: 12,
      },
    },
    series: [
      {
        name: '空间使用量 (MB)',
        type: 'bar',
        data: usageData,
        barWidth: 14,
        showBackground: true,
        backgroundStyle: {
          color: 'rgba(19,26,66,0.045)',
          borderRadius: [0, 8, 8, 0],
        },
        itemStyle: {
          borderRadius: [0, 8, 8, 0],
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 1,
            y2: 0,
            colorStops: [
              { offset: 0, color: '#8ab8a6' },
              { offset: 1, color: '#347d70' },
            ],
          },
        },
        label: {
          show: true,
          position: 'right',
          distance: 8,
          color: '#6c7595',
          fontSize: 11,
          formatter: '{c} MB',
        },
        emphasis: {
          itemStyle: {
            shadowBlur: 16,
            shadowColor: 'rgba(109,94,252,0.4)',
          },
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

.analyze-card__badge--warm {
  background: var(--grad-warm);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.45),
    0 10px 20px -14px rgba(52, 92, 75, 0.18);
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
