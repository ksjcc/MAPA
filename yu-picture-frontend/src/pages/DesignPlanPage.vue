<template>
  <div id="designPlanPage" class="page design-plan-page">
    <EmptyState
      v-if="!isLoggedIn"
      title="登录后查看设计方案库"
      description="保存的配图方案会按账号持久保存，登录后即可查看与复用。"
    >
      <template #icon><BookOutlined /></template>
      <template #action>
        <a-button type="primary" @click="router.push('/user/login?redirect=/design-plan')">
          去登录
        </a-button>
      </template>
    </EmptyState>

    <template v-else>
      <div class="design-plan__toolbar panel">
        <a-input-search
          v-model:value="searchText"
          class="design-plan__search"
          placeholder="搜索方案标题或需求关键词"
          allow-clear
          enter-button="搜索"
          :loading="loading"
          @search="handleSearch"
        />
        <span class="design-plan__total">共 {{ total }} 套方案</span>
      </div>

      <a-spin :spinning="loading">
        <EmptyState
          v-if="!plans.length && !loading"
          title="还没有保存过设计方案"
          description="在配图灵感助手里生成配图方案后，点击「保存方案」即可收藏到这里。"
        >
          <template #icon><BookOutlined /></template>
          <template #action>
            <a-button type="primary" @click="router.push('/assistant')">
              去生成方案
            </a-button>
          </template>
        </EmptyState>

        <div v-else class="design-plan__list">
          <article
            v-for="plan in plans"
            :key="plan.id"
            class="plan-card panel fade-up"
          >
            <header class="plan-card__head">
              <div
                class="plan-card__toggle"
                role="button"
                tabindex="0"
                aria-label="查看方案详情"
                @click="openPlanDetail(plan)"
                @keydown.enter.prevent="openPlanDetail(plan)"
                @keydown.space.prevent="openPlanDetail(plan)"
              >
                <span class="plan-card__badge">
                  <BookOutlined />
                  设计方案
                </span>
                <h3 class="plan-card__title">{{ plan.title || plan.query || '未命名方案' }}</h3>
                <div class="plan-card__meta">
                  <span>{{ formatTime(plan.createTime) }}</span>
                  <span>{{ groupCount(plan) }} 组方案</span>
                  <span>{{ plan.pictureCount ?? 0 }} 张素材</span>
                  <span v-if="plan.spaceId">工作区 #{{ plan.spaceId }}</span>
                </div>
                <span class="plan-card__hint">
                  点击查看全部
                  <RightOutlined class="plan-card__caret" />
                </span>
              </div>
              <div class="plan-card__actions" @click.stop>
                <a-popconfirm
                  title="确定从设计方案库删除这套方案吗？"
                  ok-text="删除"
                  cancel-text="取消"
                  @confirm="removePlan(plan)"
                >
                  <a-button danger size="small" :loading="deletingId === plan.id">
                    <template #icon><DeleteOutlined /></template>
                    删除
                  </a-button>
                </a-popconfirm>
              </div>
            </header>
          </article>
        </div>
      </a-spin>

      <div v-if="total > pageSize" class="design-plan__pager">
        <a-pagination
          v-model:current="current"
          :page-size="pageSize"
          :total="total"
          show-less-items
          @change="handlePageChange"
        />
      </div>
    </template>

    <a-modal
      v-model:open="planModalOpen"
      title="设计方案详情"
      :footer="null"
      centered
      :width="920"
      @cancel="closePlanDetail"
    >
      <div v-if="activePlan" class="plan-detail">
        <h3 class="plan-detail__title">
          {{ activePlan.title || activePlan.query || '未命名方案' }}
        </h3>
        <div class="plan-card__meta plan-detail__meta">
          <span>{{ formatTime(activePlan.createTime) }}</span>
          <span>{{ groupCount(activePlan) }} 组方案</span>
          <span>{{ activePlan.pictureCount ?? 0 }} 张素材</span>
          <span v-if="activePlan.spaceId">工作区 #{{ activePlan.spaceId }}</span>
        </div>
        <div v-if="activePlan.query" class="plan-card__query">
          <span class="plan-card__label">原始需求</span>
          <span>{{ activePlan.query }}</span>
        </div>
        <div v-if="activePlan.summary" class="plan-card__summary">{{ activePlan.summary }}</div>

        <div class="plan-card__groups">
          <section
            v-for="(group, index) in activePlan.groups ?? []"
            :key="`${activePlan.id}-${group.id ?? index}`"
            class="plan-group"
          >
            <div class="plan-group__head">
              <b>
                {{ index + 1 }}.
                {{ group.title ? `《${group.title}》` : group.name || '配图方向' }}
              </b>
              <span>{{ group.pictures?.length ?? 0 }} 张</span>
            </div>
            <p v-if="group.title && group.name" class="plan-group__direction">{{ group.name }}</p>
            <p v-if="group.narrative" class="plan-group__narrative">{{ group.narrative }}</p>
            <p v-else-if="group.rationale" class="plan-group__rationale">{{ group.rationale }}</p>
            <div v-if="group.keywords?.length" class="plan-group__keywords">
              <span
                v-for="keyword in group.keywords"
                :key="keyword"
                class="plan-group__keyword"
              >
                {{ keyword }}
              </span>
            </div>
            <div v-if="group.pictures?.length" class="plan-group__grid">
              <button
                v-for="(picture, picIndex) in group.pictures"
                :key="picture.id ?? `${group.id}-${picIndex}`"
                class="plan-picture"
                type="button"
                :title="picture.matchReason || picture.name || '图库图片'"
                @click="openPicture(picture)"
              >
                <img
                  v-if="picture.thumbnailUrl || picture.url"
                  :src="picture.thumbnailUrl ?? picture.url"
                  :alt="picture.name ?? '图库图片'"
                  loading="lazy"
                />
                <div class="plan-picture__meta">
                  <span class="plan-picture__name">{{ picture.name || '查看图片' }}</span>
                  <span v-if="picture.matchReason" class="plan-picture__reason">
                    {{ picture.matchReason }}
                  </span>
                </div>
              </button>
            </div>
            <div v-else class="plan-group__empty">
              {{ group.coverage || '保存时该方向暂无匹配素材' }}
            </div>
          </section>
        </div>
      </div>
    </a-modal>

    <PictureDetailModal ref="detailModalRef" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import dayjs from 'dayjs'
import {
  BookOutlined,
  DeleteOutlined,
  RightOutlined,
} from '@ant-design/icons-vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import PictureDetailModal from '@/components/PictureDetailModal.vue'
import {
  deleteDesignPlanUsingPost,
  pageDesignPlanUsingPost,
} from '@/api/designPlanController.ts'
import { useLoginUserStore } from '@/stores/useLoginUserStore.ts'

const router = useRouter()
const loginUserStore = useLoginUserStore()
const isLoggedIn = computed(() => Boolean(loginUserStore.loginUser.id))

const loading = ref(false)
const plans = ref<API.DesignPlanVO[]>([])
const total = ref(0)
const current = ref(1)
const pageSize = ref(10)
const searchText = ref('')
const deletingId = ref<number | string | null>(null)
const planModalOpen = ref(false)
const activePlan = ref<API.DesignPlanVO | null>(null)

const openPlanDetail = (plan: API.DesignPlanVO) => {
  activePlan.value = plan
  planModalOpen.value = true
}

const closePlanDetail = () => {
  planModalOpen.value = false
}

const fetchPlans = async () => {
  if (!isLoggedIn.value) {
    plans.value = []
    total.value = 0
    return
  }
  loading.value = true
  try {
    const res = await pageDesignPlanUsingPost({
      current: current.value,
      pageSize: pageSize.value,
      searchText: searchText.value.trim() || undefined,
    })
    if (res.data.code === 0 && res.data.data) {
      plans.value = res.data.data.records ?? []
      total.value = res.data.data.total ?? 0
      // 删除最后一页的最后一条后，自动回退到上一页
      if (!plans.value.length && total.value > 0 && current.value > 1) {
        current.value -= 1
        await fetchPlans()
      }
    } else {
      message.error(res.data.message || '加载设计方案失败')
    }
  } catch {
    message.error('加载设计方案失败，请稍后重试')
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  current.value = 1
  fetchPlans()
}

const handlePageChange = (page: number) => {
  current.value = page
  fetchPlans()
}

const removePlan = async (plan: API.DesignPlanVO) => {
  if (!plan.id || deletingId.value !== null) {
    return
  }
  deletingId.value = plan.id
  try {
    const res = await deleteDesignPlanUsingPost({ id: plan.id })
    if (res.data.code === 0) {
      message.success('已从设计方案库移除')
      await fetchPlans()
    } else {
      message.error(res.data.message || '删除失败')
    }
  } catch {
    message.error('删除失败，请稍后重试')
  } finally {
    deletingId.value = null
  }
}

const formatTime = (value?: string) => (value ? dayjs(value).format('YYYY-MM-DD HH:mm') : '')

const groupCount = (plan: API.DesignPlanVO) =>
  plan.groupCount ?? plan.groups?.length ?? 0

const detailModalRef = ref()
const openPicture = (picture: API.PictureVO) => {
  const allPictures = (activePlan.value?.groups ?? []).flatMap((group) => group.pictures ?? [])
  detailModalRef.value?.open(picture, allPictures.length ? allPictures : [picture])
}

onMounted(fetchPlans)
</script>

<style scoped>
.design-plan-page {
  padding-top: var(--gap-4);
}

.design-plan__toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
  padding: 14px 16px;
  margin-bottom: var(--gap-3);
}

.design-plan__search {
  flex: 1;
  min-width: 220px;
  max-width: 520px;
}

.design-plan__total {
  font-size: 12px;
  color: var(--ink-4);
  white-space: nowrap;
}

.design-plan__list {
  display: flex;
  flex-direction: column;
  gap: var(--gap-3);
}

.plan-card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px 18px;
  transition: border-color var(--dur-2) var(--ease), box-shadow var(--dur-2) var(--ease);
}

.plan-card:hover {
  border-color: rgba(52, 125, 112, 0.28);
  box-shadow: 0 10px 24px rgba(54, 67, 59, 0.06);
}

.plan-card__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
}

.plan-card__toggle {
  flex: 1;
  min-width: 0;
  cursor: pointer;
  outline: none;
}

.plan-card__toggle:focus-visible {
  outline: 2px solid rgba(52, 125, 112, 0.35);
  outline-offset: 4px;
  border-radius: var(--r-s);
}

.plan-card__actions {
  flex: none;
}

.plan-card__hint {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  margin-top: 8px;
  font-size: 11px;
  font-weight: 600;
  color: var(--ink-4);
  transition: color var(--dur-2) var(--ease);
}

.plan-card__toggle:hover .plan-card__hint {
  color: var(--brand-1);
}

.plan-card__caret {
  font-size: 10px;
}

.plan-detail {
  display: flex;
  flex-direction: column;
  gap: 14px;
  max-height: 68vh;
  padding-right: 4px;
  overflow-y: auto;
}

.plan-detail__title {
  margin: 0;
  font-size: 18px;
  font-weight: 780;
  line-height: 1.45;
  color: var(--ink-1);
  word-break: break-word;
}

.plan-detail__meta {
  margin-top: -6px;
}

.plan-card__badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 2px 9px;
  border-radius: var(--r-pill);
  background: rgba(52, 125, 112, 0.09);
  color: #245f55;
  font-size: 10.5px;
  font-weight: 700;
}

.plan-card__title {
  margin-top: 8px;
  font-size: 16px;
  font-weight: 780;
  line-height: 1.45;
  color: var(--ink-1);
  word-break: break-word;
}

.plan-card__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 6px;
  font-size: 11px;
  color: var(--ink-4);
}

.plan-card__query {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 10px 12px;
  border-radius: var(--r-m);
  background: rgba(247, 247, 242, 0.85);
  font-size: 12px;
  line-height: 1.6;
  color: var(--ink-2);
  word-break: break-word;
}

.plan-card__label {
  flex: none;
  font-weight: 700;
  color: var(--ink-4);
}

.plan-card__summary {
  padding: 12px;
  border-radius: var(--r-m);
  background: rgba(255, 254, 250, 0.92);
  border: 1px solid var(--line-glass);
  font-size: 12.5px;
  line-height: 1.75;
  color: var(--ink-2);
  white-space: pre-wrap;
  word-break: break-word;
}

.plan-card__groups {
  display: grid;
  gap: 10px;
}

.plan-group {
  padding: 12px;
  border: 1px solid var(--line-glass);
  border-radius: 10px;
  background: rgba(255, 254, 250, 0.92);
}

.plan-group__head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  color: var(--ink-2);
  font-size: 12.5px;
  font-weight: 700;
}

.plan-group__head span {
  color: var(--ink-4);
  font-size: 11px;
  font-weight: 500;
}

.plan-group__direction {
  margin: 4px 0 0;
  color: var(--ink-4);
  font-size: 11px;
  line-height: 1.5;
}

.plan-group__narrative {
  margin: 8px 0;
  color: var(--ink-3, #595959);
  font-size: 12.5px;
  line-height: 1.85;
  text-align: justify;
  white-space: pre-wrap;
}

.plan-group__rationale {
  margin: 6px 0 8px;
  color: var(--ink-3, var(--ink-4));
  font-size: 11.5px;
  line-height: 1.6;
}

.plan-group__keywords {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 8px;
}

.plan-group__keyword {
  padding: 2px 8px;
  border-radius: var(--r-pill);
  background: rgba(52, 125, 112, 0.09);
  color: #245f55;
  font-size: 10.5px;
  line-height: 1.5;
}

.plan-group__grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(112px, 1fr));
  gap: 8px;
}

.plan-picture {
  position: relative;
  min-width: 0;
  aspect-ratio: 1.25;
  padding: 0;
  overflow: hidden;
  border: 0;
  border-radius: 2px;
  background: var(--color-surface-card);
  cursor: pointer;
}

.plan-picture img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.35s var(--ease);
}

.plan-picture:hover img {
  transform: scale(1.045);
}

.plan-picture__meta {
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  display: flex;
  flex-direction: column;
  gap: 1px;
  padding: 18px 8px 7px;
  background: linear-gradient(transparent, rgba(39, 49, 44, 0.8));
  color: #fffefa;
  text-align: left;
}

.plan-picture__name,
.plan-picture__reason {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.plan-picture__name {
  font-size: 10px;
}

.plan-picture__reason {
  font-size: 9px;
  line-height: 1.35;
  opacity: 0.86;
}

.plan-group__empty {
  padding: 14px 8px;
  border-radius: 8px;
  background: rgba(247, 247, 242, 0.85);
  color: var(--ink-4);
  font-size: 11.5px;
  text-align: center;
}

.design-plan__pager {
  display: flex;
  justify-content: flex-end;
  margin-top: var(--gap-3);
}

@media (max-width: 640px) {
  .plan-card {
    padding: 14px;
  }

  .plan-group__grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
