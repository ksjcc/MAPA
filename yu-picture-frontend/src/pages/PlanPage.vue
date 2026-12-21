<template>
  <div id="planPage" class="page">
    <!-- 头部 -->
    <section class="plan-hero">
      <div class="plan-hero__copy">
        <span class="eyebrow">
          <span class="eyebrow__dot" />
          AI 配图方案 · Intent IR
        </span>
        <h1 class="plan-hero__title">
          说一句需求，<br />
          拿到<span class="grad-text">多套配图方向</span>
        </h1>
        <p class="plan-hero__desc">
          模型不直接"找图"，而是先把你的自然语言翻译成结构化检索意图：
          硬约束（你点名的要素）、氛围、以及多组不同视觉方向的检索关键词。
          下游执行器只有一套代码，就能应对模糊与明确两类输入。
        </p>
      </div>

      <div class="plan-hero__flow">
        <div class="flow">
          <div class="flow__node flow__node--in">
            <span class="flow__icon"><MessageOutlined /></span>
            <b>自然语言</b>
            <span>"秋天氛围，要有咖啡和围巾"</span>
          </div>
          <span class="flow__arrow"><ArrowRightOutlined /></span>
          <div class="flow__node flow__node--llm">
            <span class="flow__icon"><ExperimentOutlined /></span>
            <b>意图解析</b>
            <span>抽取硬约束 · 翻译具象名词</span>
          </div>
          <span class="flow__arrow"><ArrowRightOutlined /></span>
          <div class="flow__node flow__node--out">
            <span class="flow__icon"><AppstoreOutlined /></span>
            <b>检索分组</b>
            <span>温暖特写 / 生活场景</span>
          </div>
        </div>
      </div>
    </section>

    <!-- 输入区 -->
    <section class="composer panel">
      <div class="composer__head">
        <div class="section-title">描述你想要的配图</div>
        <span class="composer__hint">输入越具体，分组越少、越精准</span>
      </div>

      <a-textarea
        v-model:value="query"
        class="composer__input"
        :auto-size="{ minRows: 3, maxRows: 7 }"
        placeholder="例如：我需要一些秋天氛围的图片做成海报，要有咖啡和围巾"
        :maxlength="200"
        show-count
        @press-enter.ctrl="doParse"
      />

      <div class="composer__presets">
        <span class="composer__presets-label">试试这些</span>
        <button
          v-for="preset in presets"
          :key="preset.text"
          class="preset"
          type="button"
          @click="applyPreset(preset.text)"
        >
          {{ preset.label }}
        </button>
      </div>

      <div class="composer__actions">
        <div class="composer__tip">
          <BulbOutlined />
          解析过程会调用大模型，通常需要 1~3 秒
        </div>
        <div class="composer__buttons">
          <a-button v-if="intent" @click="reset">重新输入</a-button>
          <a-button type="primary" size="large" :loading="loading" @click="doParse">
            <template #icon><ThunderboltOutlined /></template>
            生成配图方案
          </a-button>
        </div>
      </div>

      <!-- 解析中 -->
      <transition name="fade">
        <div v-if="loading" class="composer__loading">
          <div class="steps">
            <div
              v-for="(step, index) in steps"
              :key="step.key"
              class="step"
              :class="{ 'is-active': loadingStep === index, 'is-done': loadingStep > index }"
            >
              <span class="step__dot">
                <LoadingOutlined v-if="loadingStep === index" />
                <CheckOutlined v-else-if="loadingStep > index" />
                <span v-else>{{ index + 1 }}</span>
              </span>
              <div class="step__text">
                <b>{{ step.title }}</b>
                <span>{{ step.desc }}</span>
              </div>
            </div>
          </div>
        </div>
      </transition>
    </section>

    <!-- 结果 -->
    <section v-if="intent" class="result">
      <!-- 降级提示 -->
      <div v-if="intent.fallback" class="alert">
        <WarningOutlined />
        <div>
          <b>模型解析失败，已自动降级</b>
          <span>当前结果直接用原始输入检索，主链路不会中断。</span>
        </div>
      </div>

      <!-- 意图总览 -->
      <div class="overview panel fade-up">
        <div class="overview__main">
          <div class="overview__label">意图复述</div>
          <div class="overview__intent">{{ intent.intent || intent.rawQuery }}</div>
          <div class="overview__raw">
            <span>原始输入</span>
            <code>{{ intent.rawQuery || '—' }}</code>
          </div>

          <div class="overview__chips">
            <span class="level-badge" :class="levelClass">
              {{ expandLevelText }}
            </span>
            <span v-if="intent.mood" class="chip chip--violet">氛围：{{ intent.mood }}</span>
            <span class="chip chip--ghost">{{ intent.groups?.length ?? 0 }} 个检索分组</span>
          </div>
        </div>

        <div class="overview__side">
          <div class="constraint">
            <div class="constraint__head">
              <span class="constraint__dot constraint__dot--must" />
              硬约束（必须包含）
            </div>
            <div class="constraint__body">
              <span v-for="item in intent.mustInclude" :key="item" class="chip chip--grad">
                {{ item }}
              </span>
              <span v-if="!intent.mustInclude?.length" class="constraint__empty">无，按氛围自由发挥</span>
            </div>
          </div>
          <div v-if="intent.mustExclude?.length" class="constraint">
            <div class="constraint__head">
              <span class="constraint__dot constraint__dot--exclude" />
              硬排除（不要出现）
            </div>
            <div class="constraint__body">
              <span v-for="item in intent.mustExclude" :key="item" class="chip chip--danger">
                {{ item }}
              </span>
            </div>
          </div>
          <div v-if="intent.softKeywords?.length" class="constraint">
            <div class="constraint__head">
              <span class="constraint__dot constraint__dot--soft" />
              软关键词（只影响排序）
            </div>
            <div class="constraint__body">
              <span v-for="item in intent.softKeywords" :key="item" class="chip chip--ghost">
                {{ item }}
              </span>
            </div>
          </div>
        </div>
      </div>

      <!-- 分组 -->
      <div class="groups">
        <div
          v-for="(group, index) in intent.groups"
          :key="group.id ?? index"
          class="group-card panel fade-up"
          :style="{ animationDelay: `${index * 70}ms` }"
        >
          <div class="group-card__top">
            <span class="group-card__index">{{ String(index + 1).padStart(2, '0') }}</span>
            <div class="group-card__title-wrap">
              <h3 class="group-card__title">{{ group.name }}</h3>
              <p class="group-card__rationale">{{ group.rationale || '未提供分组理由' }}</p>
            </div>
          </div>

          <div class="group-card__keywords">
            <span v-for="kw in group.keywords" :key="kw" class="kw">{{ kw }}</span>
          </div>

          <div class="group-card__foot">
            <a-button type="primary" ghost size="small" @click="goSearch(group)">
              <template #icon><SearchOutlined /></template>
              用这组词检索图库
            </a-button>
            <a-button size="small" @click="copyKeywords(group)">
              <template #icon><CopyOutlined /></template>
              复制关键词
            </a-button>
          </div>
        </div>
      </div>

      <!-- 调试 JSON -->
      <details class="debug panel">
        <summary>
          <CodeOutlined />
          查看结构化中间表示（IR）
          <span class="debug__badge">debug</span>
        </summary>
        <pre class="debug__code">{{ prettyJson }}</pre>
      </details>
    </section>

    <!-- 空态说明 -->
    <section v-else-if="!loading" class="capabilities">
      <div class="capability panel">
        <span class="capability__icon"><FilterOutlined /></span>
        <b>硬约束不被模型篡改</b>
        <span>服务端会把"包括咖啡、围巾"这类点名要素强制注入每个分组，模型不听话也不会丢。</span>
      </div>
      <div class="capability panel">
        <span class="capability__icon"><BranchesOutlined /></span>
        <b>分组数随具体度自适应</b>
        <span>模糊氛围展开 3~4 组，氛围 + 要素 2 组，需求完全明确时只给 1 组。</span>
      </div>
      <div class="capability panel">
        <span class="capability__icon"><SafetyCertificateOutlined /></span>
        <b>解析失败自动降级</b>
        <span>大模型异常时退化为"直接用原文检索"，保证主链路永不阻塞。</span>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, ref } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import {
  AppstoreOutlined,
  ArrowRightOutlined,
  BranchesOutlined,
  BulbOutlined,
  CheckOutlined,
  CodeOutlined,
  CopyOutlined,
  ExperimentOutlined,
  FilterOutlined,
  LoadingOutlined,
  MessageOutlined,
  SafetyCertificateOutlined,
  SearchOutlined,
  ThunderboltOutlined,
  WarningOutlined,
} from '@ant-design/icons-vue'
import { parseIntentUsingPost } from '@/api/planController.ts'

const router = useRouter()

const query = ref('')
const loading = ref(false)
const intent = ref<API.SearchIntent>()

const presets = [
  { label: '秋天氛围 + 咖啡围巾', text: '我需要一些秋天氛围的图片，包括咖啡和围巾，做成朋友圈海报' },
  { label: '国庆促销海报', text: '国庆促销海报，要有中国红和烟花元素，不要人物' },
  { label: '极简咖啡', text: '咖啡' },
  { label: '治愈系黄昏', text: '想要治愈一点的黄昏氛围，适合做公众号封面' },
]

const steps = [
  { key: 'understand', title: '理解需求', desc: '识别氛围、风格与使用场景' },
  { key: 'extract', title: '抽取硬约束', desc: '锁定你明确点名 / 排除的要素' },
  { key: 'expand', title: '生成检索方向', desc: '把抽象情绪翻译成具象名词' },
]

const loadingStep = ref(0)
let stepTimer: ReturnType<typeof setInterval> | undefined

const startSteps = () => {
  loadingStep.value = 0
  stepTimer = setInterval(() => {
    if (loadingStep.value < steps.length - 1) {
      loadingStep.value += 1
    }
  }, 900)
}

const stopSteps = () => {
  if (stepTimer) {
    clearInterval(stepTimer)
    stepTimer = undefined
  }
}

onBeforeUnmount(stopSteps)

const applyPreset = (text: string) => {
  query.value = text
}

const doParse = async () => {
  if (!query.value.trim()) {
    message.warning('先用一句话描述你想要的图片')
    return
  }
  loading.value = true
  intent.value = undefined
  startSteps()
  try {
    const res = await parseIntentUsingPost({ query: query.value.trim() })
    if (res.data.code === 0 && res.data.data) {
      intent.value = res.data.data
      message.success('配图方案已生成')
    } else {
      message.error('解析失败，' + res.data.message)
    }
  } catch (e: any) {
    message.error('解析失败：' + (e?.message ?? '网络异常'))
  }
  stopSteps()
  loading.value = false
}

const reset = () => {
  intent.value = undefined
  query.value = ''
}

// 展开度
const expandLevelText = computed(() => {
  const map: Record<string, string> = {
    NONE: '不展开 · 需求明确',
    PARTIAL: '部分展开 · 换一种呈现',
    FULL: '充分展开 · 多方向探索',
  }
  return map[intent.value?.expandLevel ?? ''] ?? '展开度未知'
})

const levelClass = computed(() => {
  const map: Record<string, string> = {
    NONE: 'level-badge--none',
    PARTIAL: 'level-badge--partial',
    FULL: 'level-badge--full',
  }
  return map[intent.value?.expandLevel ?? ''] ?? 'level-badge--none'
})

const prettyJson = computed(() => JSON.stringify(intent.value ?? {}, null, 2))

const goSearch = (group: API.QueryGroup) => {
  const keyword = (group.keywords ?? []).join(' ')
  router.push({ path: '/gallery', query: { searchText: keyword } })
}

const copyKeywords = async (group: API.QueryGroup) => {
  const text = (group.keywords ?? []).join('、')
  try {
    await navigator.clipboard.writeText(text)
    message.success('关键词已复制')
  } catch {
    message.info(text)
  }
}
</script>

<style scoped>
#planPage {
  padding-top: var(--gap-4);
}

/* HERO */
.plan-hero {
  display: grid;
  grid-template-columns: minmax(0, 1.1fr) minmax(0, 0.9fr);
  gap: var(--gap-5);
  align-items: center;
  padding: clamp(24px, 3vw, 40px);
  margin-bottom: var(--gap-4);
  border-radius: var(--r-xl);
  background: linear-gradient(
    130deg,
    rgba(255, 255, 255, 0.9) 0%,
    rgba(255, 255, 255, 0.62) 45%,
    rgba(34, 211, 238, 0.1) 100%
  );
  border: 1px solid var(--line-glass);
  box-shadow: var(--shadow-l);
  backdrop-filter: blur(24px) saturate(1.35);
}

.plan-hero__title {
  margin-top: 16px;
  font-size: clamp(28px, 3.4vw, 44px);
  line-height: 1.16;
  letter-spacing: -0.04em;
  font-weight: 850;
}

.plan-hero__desc {
  margin-top: 14px;
  font-size: 14px;
  line-height: 1.8;
  color: var(--ink-3);
  max-width: 560px;
}

/* 流程示意 */
.flow {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 16px;
  border-radius: var(--r-l);
  background: rgba(255, 255, 255, 0.6);
  border: 1px solid var(--line-glass);
}

.flow__node {
  display: grid;
  grid-template-columns: 34px 1fr;
  grid-template-rows: auto auto;
  column-gap: 10px;
  align-items: center;
  padding: 10px 12px;
  border-radius: var(--r-m);
  background: rgba(255, 255, 255, 0.8);
  border: 1px solid var(--line);
}

.flow__icon {
  grid-row: span 2;
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 3px;
  background: var(--grad-brand-soft);
  color: var(--brand-1);
  font-size: 15px;
}

.flow__node b {
  font-size: 12.5px;
  color: var(--ink-1);
}

.flow__node span:not(.flow__icon) {
  font-size: 11.5px;
  color: var(--ink-4);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.flow__node--llm .flow__icon {
  background: var(--grad-brand);
  color: #fff;
  box-shadow: 0 10px 20px -12px rgba(168, 85, 247, 0.95);
}

.flow__arrow {
  display: flex;
  justify-content: center;
  align-items: center;
  color: var(--ink-4);
  font-size: 11px;
  transform: rotate(90deg);
  padding: 2px 0;
}

/* 输入区 */
.composer {
  padding: 20px 22px;
  margin-bottom: var(--gap-4);
}

.composer__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}

.composer__hint {
  font-size: 12px;
  color: var(--ink-4);
}

.composer__input {
  border-radius: var(--r-m) !important;
  padding: 14px 16px !important;
  font-size: 14.5px;
  line-height: 1.7;
  background: rgba(255, 255, 255, 0.92) !important;
}

.composer__presets {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 12px;
}

.composer__presets-label {
  font-size: 12px;
  font-weight: 700;
  color: var(--ink-4);
}

.preset {
  padding: 5px 12px;
  border-radius: var(--r-pill);
  border: 1px dashed rgba(109, 94, 252, 0.35);
  background: rgba(109, 94, 252, 0.05);
  color: var(--brand-ink);
  font-size: 12px;
  font-weight: 650;
  cursor: pointer;
  transition: all var(--dur-2) var(--ease);
}

.preset:hover {
  background: rgba(109, 94, 252, 0.12);
  border-style: solid;
  transform: translateY(-1px);
}

.composer__actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-top: 16px;
}

.composer__tip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--ink-4);
}

.composer__tip :deep(svg) {
  color: var(--brand-5);
}

.composer__buttons {
  display: flex;
  gap: 10px;
}

/* 解析中步骤 */
.composer__loading {
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px dashed var(--line-strong);
}

.steps {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.step {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: var(--r-m);
  background: rgba(19, 26, 66, 0.03);
  border: 1px solid transparent;
  transition: all var(--dur-2) var(--ease);
}

.step.is-active {
  background: rgba(109, 94, 252, 0.08);
  border-color: rgba(109, 94, 252, 0.25);
  box-shadow: var(--shadow-s);
}

.step.is-done {
  background: rgba(22, 163, 74, 0.06);
  border-color: rgba(22, 163, 74, 0.2);
}

.step__dot {
  width: 26px;
  height: 26px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: rgba(19, 26, 66, 0.07);
  color: var(--ink-3);
  font-size: 11px;
  font-weight: 700;
}

.step.is-active .step__dot {
  background: var(--grad-brand);
  color: #fff;
}

.step.is-done .step__dot {
  background: rgba(22, 163, 74, 0.16);
  color: #15803d;
}

.step__text {
  display: flex;
  flex-direction: column;
  line-height: 1.4;
  min-width: 0;
}

.step__text b {
  font-size: 12.5px;
  color: var(--ink-1);
}

.step__text span {
  font-size: 11px;
  color: var(--ink-4);
}

/* 结果 */
.result {
  display: flex;
  flex-direction: column;
  gap: var(--gap-3);
}

.alert {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 12px 16px;
  border-radius: var(--r-m);
  background: rgba(245, 158, 11, 0.1);
  border: 1px solid rgba(245, 158, 11, 0.28);
  color: #92400e;
}

.alert b {
  display: block;
  font-size: 13px;
}

.alert span {
  font-size: 12px;
  opacity: 0.85;
}

.overview {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 0.95fr);
  gap: var(--gap-4);
  padding: 22px;
}

.overview__label {
  font-size: 11px;
  font-weight: 750;
  letter-spacing: 0.14em;
  text-transform: uppercase;
  color: var(--ink-4);
}

.overview__intent {
  margin-top: 8px;
  font-size: clamp(18px, 1.7vw, 23px);
  font-weight: 780;
  line-height: 1.45;
  letter-spacing: -0.02em;
  color: var(--ink-1);
}

.overview__raw {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 12px;
  font-size: 12px;
  color: var(--ink-4);
  flex-wrap: wrap;
}

.overview__raw code {
  padding: 2px 8px;
  border-radius: 6px;
  background: rgba(19, 26, 66, 0.05);
  color: var(--ink-2);
  font-size: 11.5px;
}

.overview__chips {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 14px;
}

.level-badge {
  display: inline-flex;
  align-items: center;
  padding: 4px 12px;
  border-radius: var(--r-pill);
  font-size: 12px;
  font-weight: 700;
}

.level-badge--none {
  background: rgba(34, 211, 238, 0.12);
  color: #0e7490;
}

.level-badge--partial {
  background: rgba(109, 94, 252, 0.12);
  color: var(--brand-ink);
}

.level-badge--full {
  background: var(--grad-brand);
  color: #fff;
}

.constraint {
  padding: 12px 14px;
  border-radius: var(--r-m);
  background: rgba(255, 255, 255, 0.6);
  border: 1px solid var(--line-glass);
}

.constraint + .constraint {
  margin-top: 10px;
}

.constraint__head {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 12px;
  font-weight: 700;
  color: var(--ink-2);
  margin-bottom: 8px;
}

.constraint__dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}

.constraint__dot--must {
  background: var(--grad-brand);
}

.constraint__dot--exclude {
  background: #f43f5e;
}

.constraint__dot--soft {
  background: var(--brand-4);
}

.constraint__body {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.constraint__empty {
  font-size: 12px;
  color: var(--ink-4);
}

/* 分组卡片 */
.groups {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: var(--gap-3);
}

.group-card {
  position: relative;
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  overflow: hidden;
  transition: transform var(--dur-2) var(--ease), box-shadow var(--dur-2) var(--ease);
}

.group-card::before {
  content: '';
  position: absolute;
  inset: 0 0 auto 0;
  height: 3px;
  background: var(--grad-brand);
  opacity: 0.75;
}

.group-card:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow-l);
}

.group-card__top {
  display: flex;
  gap: 12px;
  align-items: flex-start;
}

.group-card__index {
  font-family: var(--font-mono);
  font-size: 22px;
  font-weight: 800;
  line-height: 1;
  background: var(--grad-brand);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
  flex: none;
}

.group-card__title {
  font-size: 16px;
  font-weight: 780;
  letter-spacing: -0.02em;
  color: var(--ink-1);
}

.group-card__rationale {
  margin-top: 4px;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--ink-3);
}

.group-card__keywords {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
}

.kw {
  padding: 5px 12px;
  border-radius: 3px;
  background: rgba(19, 26, 66, 0.04);
  border: 1px solid rgba(19, 26, 66, 0.06);
  font-size: 12.5px;
  font-weight: 650;
  color: var(--ink-1);
}

.group-card__foot {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: auto;
  padding-top: 4px;
}

/* 调试 */
.debug {
  padding: 14px 18px;
  font-size: 13px;
}

.debug summary {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  font-weight: 650;
  color: var(--ink-2);
  list-style: none;
}

.debug summary::-webkit-details-marker {
  display: none;
}

.debug__badge {
  padding: 0 7px;
  border-radius: 2px;
  background: rgba(19, 26, 66, 0.06);
  color: var(--ink-4);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.08em;
}

.debug__code {
  margin: 12px 0 0;
  padding: 14px;
  border-radius: var(--r-s);
  background: #16122e;
  color: #d8d6ff;
  font-size: 12px;
  line-height: 1.7;
  overflow: auto;
  max-height: 340px;
}

/* 能力说明 */
.capabilities {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
  gap: var(--gap-3);
}

.capability {
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.capability__icon {
  width: 40px;
  height: 40px;
  display: grid;
  place-items: center;
  border-radius: 3px;
  background: var(--grad-brand-soft);
  color: var(--brand-1);
  font-size: 18px;
}

.capability b {
  font-size: 14px;
  color: var(--ink-1);
}

.capability span:not(.capability__icon) {
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--ink-3);
}

@media (max-width: 1000px) {
  .plan-hero {
    grid-template-columns: 1fr;
  }

  .overview {
    grid-template-columns: 1fr;
  }

  .steps {
    grid-template-columns: 1fr;
  }
}
</style>
