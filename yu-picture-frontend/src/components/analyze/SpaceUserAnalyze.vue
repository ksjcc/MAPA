<template>
  <div class="panel analyze-card">
    <header class="analyze-card__head">
      <span class="analyze-card__badge analyze-card__badge--cool"><LineChartOutlined /></span>
      <div class="analyze-card__heading">
        <h3 class="analyze-card__title">空间图片用户分析</h3>
        <p class="analyze-card__desc">按{{ timeDimensionLabel }}统计用户上传图片的数量趋势</p>
      </div>
      <div class="analyze-card__tools">
        <a-segmented v-model:value="timeDimension" :options="timeDimensionOptions" />
        <a-input-search
          class="analyze-card__search"
          placeholder="请输入用户 id"
          enter-button="搜索用户"
          allow-clear
          @search="doSearch"
        />
      </div>
    </header>

    <div class="analyze-card__body">
      <EmptyState
        v-if="!dataList.length"
        compact
        :title="loading ? '正在加载上传趋势' : '暂无用户上传数据'"
        :description="
          loading ? '正在汇总用户上传记录，请稍候' : '当前筛选条件下还没有上传记录，换个时间维度或用户试试'
        "
      >
        <template #icon>
          <LoadingOutlined v-if="loading" spin />
          <LineChartOutlined v-else />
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
import { getSpaceUserAnalyzeUsingPost } from '@/api/spaceAnalyzeController.ts'
import { message } from 'ant-design-vue'
import { LineChartOutlined, LoadingOutlined } from '@ant-design/icons-vue'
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

// 时间维度选项
const timeDimension = ref<'day' | 'week' | 'month'>('day')
// 分段选择器组件的选项
const timeDimensionOptions = [
  {
    label: '日',
    value: 'day',
  },
  {
    label: '周',
    value: 'week',
  },
  {
    label: '月',
    value: 'month',
  },
]
// 用户选项
const userId = ref<string>()
const doSearch = (value: string) => {
  userId.value = value
}

// 图表数据
const dataList = ref<API.SpaceUserAnalyzeResponse[]>([])
// 加载状态
const loading = ref(true)

// 获取数据
const fetchData = async () => {
  loading.value = true
  // 转换搜索参数
  const res = await getSpaceUserAnalyzeUsingPost({
    queryAll: props.queryAll,
    queryPublic: props.queryPublic,
    spaceId: props.spaceId,
    timeDimension: timeDimension.value,
    userId: userId.value || undefined,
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

// 当前时间维度的中文描述
const timeDimensionLabel = computed(() => {
  const current = timeDimensionOptions.find((item) => item.value === timeDimension.value)
  return current ? current.label : '日'
})

// 图表选项
const options = computed(() => {
  const periods = dataList.value.map((item) => item.period) // 时间区间
  const counts = dataList.value.map((item) => item.count) // 上传数量

  return {
    tooltip: {
      trigger: 'axis',
      backgroundColor: 'rgba(255,255,255,0.96)',
      borderColor: 'rgba(19,26,66,0.08)',
      borderWidth: 1,
      textStyle: { color: '#3a4166', fontSize: 12 },
      extraCssText: 'box-shadow:0 12px 30px rgba(18,24,62,0.12);border-radius:12px;',
      axisPointer: {
        type: 'line',
        lineStyle: { color: 'rgba(109,94,252,0.32)', type: 'dashed' },
      },
    },
    grid: { left: 8, right: 18, top: 24, bottom: 8, containLabel: true },
    xAxis: {
      type: 'category',
      data: periods,
      boundaryGap: false,
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: {
        color: '#6c7595',
        fontSize: 11,
        margin: 12,
        hideOverlap: true,
        // 只显示月-日，避免窄屏被截断
        formatter: (value: string) => String(value).slice(5),
      },
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: '#6c7595', fontSize: 11 },
      splitLine: { lineStyle: { color: 'rgba(19,26,66,0.06)', type: 'dashed' } },
    },
    series: [
      {
        name: '上传数量',
        type: 'line',
        data: counts,
        smooth: true, // 平滑折线
        symbol: 'circle',
        symbolSize: 7,
        showSymbol: true,
        lineStyle: {
          width: 3,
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
          shadowBlur: 14,
          shadowColor: 'rgba(109,94,252,0.28)',
          shadowOffsetY: 8,
        },
        itemStyle: {
          color: '#ffffff',
          borderColor: '#347d70',
          borderWidth: 2,
        },
        areaStyle: {
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 0,
            y2: 1,
            colorStops: [
              { offset: 0, color: 'rgba(109,94,252,0.28)' },
              { offset: 1, color: 'rgba(109,94,252,0.02)' },
            ],
          },
        },
        emphasis: {
          focus: 'series',
          itemStyle: {
            color: '#347d70',
            borderColor: '#ffffff',
            borderWidth: 3,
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
  flex-wrap: wrap;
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

/* 头部右侧控件 */
.analyze-card__tools {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-left: auto;
  min-width: 0;
}

.analyze-card__search {
  width: 208px;
}

.analyze-card__search :deep(.ant-input) {
  font-size: 12.5px;
}

.analyze-card__search :deep(.ant-input-search-button) {
  font-size: 12.5px;
  padding-inline: 12px;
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

@media (max-width: 1200px) {
  .analyze-card__tools {
    width: 100%;
    margin-left: 0;
  }

  .analyze-card__search {
    flex: 1;
    width: auto;
  }
}

@media (max-width: 640px) {
  .analyze-card__head {
    align-items: flex-start;
  }

  .analyze-card__tools {
    flex-direction: column;
    align-items: stretch;
  }

  .analyze-card__tools :deep(.ant-segmented) {
    align-self: flex-start;
  }
}
</style>
