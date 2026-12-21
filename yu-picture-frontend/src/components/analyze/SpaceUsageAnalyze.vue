<template>
  <div class="panel analyze-card">
    <header class="analyze-card__head">
      <span class="analyze-card__badge"><DashboardOutlined /></span>
      <div class="analyze-card__heading">
        <h3 class="analyze-card__title">空间用量总览</h3>
        <p class="analyze-card__desc">存储空间与图片数量的配额消耗情况</p>
      </div>
      <span v-if="hasData && !loading" class="chip chip--ghost analyze-card__meta">
        <ThunderboltOutlined />
        实时统计
      </span>
    </header>

    <div class="analyze-card__body">
      <EmptyState
        v-if="!hasData"
        compact
        :title="loading ? '正在加载空间用量' : '暂无空间用量数据'"
        :description="
          loading ? '正在统计存储与图片配额，请稍候' : '当前范围还没有可统计的图片，上传后即可查看配额用量'
        "
      >
        <template #icon>
          <LoadingOutlined v-if="loading" spin />
          <DatabaseOutlined v-else />
        </template>
      </EmptyState>

      <div v-else class="usage-grid">
        <!-- 存储空间 -->
        <section class="usage">
          <header class="usage__head">
            <span class="usage__icon usage__icon--violet"><CloudServerOutlined /></span>
            <span class="usage__name">存储空间</span>
            <span class="usage__unit">体积配额</span>
          </header>

          <div class="usage__ring-wrap">
            <span class="ring ring--lg usage__ring usage__ring--space" :style="ringStyle(sizePercent)">
              <span class="ring__value tnum">{{ sizePercent }}<i>%</i></span>
            </span>
          </div>

          <p class="usage__figures tnum">
            <b>{{ usedSizeText }}</b>
            <span class="usage__sep">/</span>
            <span class="usage__total">{{ maxSizeText }}</span>
          </p>
          <p class="usage__caption">已用 / 总量</p>
        </section>

        <!-- 图片数量 -->
        <section class="usage">
          <header class="usage__head">
            <span class="usage__icon usage__icon--cyan"><PictureOutlined /></span>
            <span class="usage__name">图片数量</span>
            <span class="usage__unit">数量配额</span>
          </header>

          <div class="usage__ring-wrap">
            <span class="ring ring--lg usage__ring usage__ring--count" :style="ringStyle(countPercent)">
              <span class="ring__value tnum">{{ countPercent }}<i>%</i></span>
            </span>
          </div>

          <p class="usage__figures tnum">
            <b>{{ usedCountText }}</b>
            <span class="usage__sep">/</span>
            <span class="usage__total">{{ maxCountText }}</span>
          </p>
          <p class="usage__caption">已用 / 总量</p>
        </section>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watchEffect } from 'vue'
import { getSpaceUsageAnalyzeUsingPost } from '@/api/spaceAnalyzeController.ts'
import { message } from 'ant-design-vue'
import { formatSize } from '@/utils'
import {
  CloudServerOutlined,
  DashboardOutlined,
  DatabaseOutlined,
  LoadingOutlined,
  PictureOutlined,
  ThunderboltOutlined,
} from '@ant-design/icons-vue'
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
const data = ref<API.SpaceUsageAnalyzeResponse>({})
// 加载状态
const loading = ref(true)

// 获取数据
const fetchData = async () => {
  loading.value = true
  // 转换搜索参数
  const res = await getSpaceUsageAnalyzeUsingPost({
    queryAll: props.queryAll,
    queryPublic: props.queryPublic,
    spaceId: props.spaceId,
  })
  if (res.data.code === 0 && res.data.data) {
    data.value = res.data.data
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

// 是否已拿到用量数据
const hasData = computed(() => {
  const usage = data.value
  if (!usage) {
    return false
  }
  return (
    usage.usedSize != null ||
    usage.maxSize != null ||
    usage.usedCount != null ||
    usage.maxCount != null ||
    usage.sizeUsageRatio != null ||
    usage.countUsageRatio != null
  )
})

// 百分比归一化（0 ~ 100，保留一位小数）
const normalizePercent = (value?: number) => {
  if (typeof value !== 'number' || Number.isNaN(value)) {
    return 0
  }
  return Math.min(100, Math.max(0, Math.round(value * 10) / 10))
}

const sizePercent = computed(() => normalizePercent(data.value.sizeUsageRatio))
const countPercent = computed(() => normalizePercent(data.value.countUsageRatio))

// 环形进度（复用全局 .ring 的 CSS 变量）
const ringStyle = (percent: number) => ({ '--ring-percent': percent })

const usedSizeText = computed(() => (data.value.usedSize ? formatSize(data.value.usedSize) : '0 B'))
const maxSizeText = computed(() =>
  data.value.maxSize ? formatSize(data.value.maxSize) : '无限制',
)
const usedCountText = computed(() => data.value.usedCount ?? 0)
const maxCountText = computed(() => data.value.maxCount ?? '无限制')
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
  gap: 4px;
}

/* ---------------- 主体 ---------------- */
.analyze-card__body {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
  min-height: 300px;
}

.usage-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--gap-3);
}

/* ---------------- 用量卡片 ---------------- */
.usage {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 16px 14px 18px;
  border-radius: var(--r-m);
  border: 1px solid var(--line-glass);
  background: linear-gradient(160deg, rgba(255, 255, 255, 0.9), rgba(255, 255, 255, 0.56));
  box-shadow: var(--shadow-s);
  transition: transform var(--dur-2) var(--ease), box-shadow var(--dur-2) var(--ease),
    border-color var(--dur-2) var(--ease);
}

.usage:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow-m);
  border-color: rgba(52, 125, 112, 0.2);
}

.usage__head {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  min-width: 0;
}

.usage__icon {
  width: 28px;
  height: 28px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 9px;
  font-size: 14px;
}

.usage__icon--violet {
  background: rgba(52, 125, 112, 0.1);
  color: var(--brand-1);
}

.usage__icon--cyan {
  background: rgba(216, 201, 154, 0.3);
  color: #9a793c;
}

.usage__name {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--ink-1);
  white-space: nowrap;
}

.usage__unit {
  margin-left: auto;
  font-size: 11px;
  font-weight: 600;
  color: var(--ink-4);
  white-space: nowrap;
}

.usage__ring-wrap {
  position: relative;
  display: grid;
  place-items: center;
  padding: 14px 0 8px;
}

.usage__ring-wrap::before {
  content: '';
  position: absolute;
  width: 156px;
  height: 156px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(104, 158, 136, 0.16), transparent 68%);
  filter: blur(4px);
  pointer-events: none;
}

/* 复用全局 .ring / .ring--lg，仅覆盖尺寸与渐变配色 */
.usage__ring {
  --ring-size: 146px;
  position: relative;
  z-index: 1;
}

.usage__ring::before {
  inset: 14px;
  background: linear-gradient(160deg, rgba(255, 255, 255, 0.99), rgba(255, 255, 255, 0.86));
  box-shadow: inset 0 1px 4px rgba(18, 24, 62, 0.08);
}

.usage__ring--space {
  background: conic-gradient(
    from -90deg,
    #347d70 0%,
    #68a28e calc(var(--ring-percent) * 0.55%),
    #d8c99a calc(var(--ring-percent) * 1%),
    rgba(19, 26, 66, 0.07) 0
  );
}

.usage__ring--count {
  background: conic-gradient(
    from -90deg,
    #d7c27d 0%,
    #68a28e calc(var(--ring-percent) * 0.7%),
    #347d70 calc(var(--ring-percent) * 1%),
    rgba(19, 26, 66, 0.07) 0
  );
}

.usage__ring .ring__value {
  display: flex;
  align-items: baseline;
  gap: 1px;
  font-size: 28px;
  font-weight: 800;
  letter-spacing: -0.035em;
  color: var(--ink-1);
}

.usage__ring .ring__value i {
  font-style: normal;
  font-size: 12px;
  font-weight: 700;
  color: var(--brand-1);
}

.usage__figures {
  display: flex;
  align-items: baseline;
  gap: 5px;
  max-width: 100%;
  font-size: 12.5px;
  color: var(--ink-3);
}

.usage__figures b {
  font-size: 15px;
  font-weight: 750;
  color: var(--ink-1);
  letter-spacing: -0.01em;
  white-space: nowrap;
}

.usage__sep {
  color: var(--ink-4);
}

.usage__total {
  white-space: nowrap;
}

.usage__caption {
  font-size: 11.5px;
  color: var(--ink-4);
  letter-spacing: 0.02em;
}

@media (max-width: 640px) {
  .usage-grid {
    grid-template-columns: 1fr;
  }
}
</style>
