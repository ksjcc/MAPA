<template>
  <div class="panel analyze-card">
    <header class="analyze-card__head">
      <span class="analyze-card__badge"><PieChartOutlined /></span>
      <div class="analyze-card__heading">
        <h3 class="analyze-card__title">空间图片大小分析</h3>
        <p class="analyze-card__desc">各体积区间的图片数量占比</p>
      </div>
      <span v-if="dataList.length" class="chip chip--ghost analyze-card__meta tnum">
        {{ dataList.length }} 个体积区间
      </span>
    </header>

    <div class="analyze-card__body">
      <EmptyState
        v-if="!dataList.length"
        compact
        :title="loading ? '正在加载体积数据' : '暂无体积分析数据'"
        :description="
          loading ? '正在统计图片体积区间，请稍候' : '当前范围还没有可统计的图片，上传后即可查看体积分布'
        "
      >
        <template #icon>
          <LoadingOutlined v-if="loading" spin />
          <PieChartOutlined v-else />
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
import { getSpaceSizeAnalyzeUsingPost } from '@/api/spaceAnalyzeController.ts'
import { message } from 'ant-design-vue'
import { LoadingOutlined, PieChartOutlined } from '@ant-design/icons-vue'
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
const dataList = ref<API.SpaceSizeAnalyzeResponse[]>([])
// 加载状态
const loading = ref(true)

// 获取数据
const fetchData = async () => {
  loading.value = true
  // 转换搜索参数
  const res = await getSpaceSizeAnalyzeUsingPost({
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

// 品牌五色，环形图按顺序取色
const SIZE_COLORS = ['#347d70', '#d8c99a', '#83988a', '#b3c9bd', '#8eaaa3']

// 图片总张数（用于环心文案）
const totalCount = computed(() =>
  dataList.value.reduce((total, item) => total + Number(item.count ?? 0), 0),
)

// 图表选项
const options = computed(() => {
  const pieData = dataList.value.map((item) => ({
    name: item.sizeRange,
    value: item.count,
  }))

  return {
    color: SIZE_COLORS,
    tooltip: {
      trigger: 'item',
      backgroundColor: 'rgba(255,255,255,0.96)',
      borderColor: 'rgba(19,26,66,0.08)',
      borderWidth: 1,
      textStyle: { color: '#3a4166', fontSize: 12 },
      extraCssText: 'box-shadow:0 12px 30px rgba(18,24,62,0.12);border-radius:12px;',
      formatter: '{a} <br/>{b}: {c} 张 ({d}%)',
    },
    title: {
      text: String(totalCount.value),
      subtext: '张图片',
      left: 'center',
      top: '36%',
      textStyle: {
        color: '#0f1533',
        fontSize: 22,
        fontWeight: 800,
        lineHeight: 26,
      },
      subtextStyle: {
        color: '#98a0bd',
        fontSize: 11,
      },
      itemGap: 2,
    },
    legend: {
      bottom: 0,
      icon: 'circle',
      itemWidth: 8,
      itemHeight: 8,
      itemGap: 14,
      textStyle: { color: '#6c7595', fontSize: 12 },
    },
    series: [
      {
        name: '图片大小',
        type: 'pie',
        radius: ['46%', '72%'],
        center: ['50%', '46%'],
        avoidLabelOverlap: true,
        minAngle: 4,
        itemStyle: {
          borderRadius: 8,
          borderColor: '#fff',
          borderWidth: 2,
        },
        label: {
          show: true,
          formatter: '{b}\n{d}%',
          color: '#6c7595',
          fontSize: 11,
          lineHeight: 15,
        },
        labelLine: {
          length: 8,
          length2: 10,
          smooth: true,
          lineStyle: { color: 'rgba(19,26,66,0.16)', width: 1 },
        },
        emphasis: {
          itemStyle: {
            shadowBlur: 20,
            shadowColor: 'rgba(109,94,252,0.35)',
          },
          label: { color: '#0f1533', fontWeight: 700 },
        },
        data: pieData,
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
