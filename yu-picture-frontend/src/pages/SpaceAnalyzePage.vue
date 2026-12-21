<template>
  <div id="spaceAnalyzePage" class="page">
    <PageHeader
      eyebrow="数据洞察"
      title="空间图库分析"
      :subtitle="scopeText"
    >
      <template #actions>
        <span class="scope-chip">
          <span class="scope-chip__dot" />
          {{ scopeLabel }}
        </span>
        <a-button v-if="spaceId" @click="router.push(`/space/${spaceId}`)">
          <template #icon><AppstoreOutlined /></template>
          返回空间
        </a-button>
      </template>
    </PageHeader>

    <div class="analyze-grid">
      <SpaceUsageAnalyze :spaceId="spaceId" :queryAll="queryAll" :queryPublic="queryPublic" />
      <SpaceTagAnalyze :spaceId="spaceId" :queryAll="queryAll" :queryPublic="queryPublic" />
      <SpaceSizeAnalyze :spaceId="spaceId" :queryAll="queryAll" :queryPublic="queryPublic" />
      <SpaceUserAnalyze :spaceId="spaceId" :queryAll="queryAll" :queryPublic="queryPublic" />
      <SpaceRankAnalyze
        v-if="isAdmin"
        :spaceId="spaceId"
        :queryAll="queryAll"
        :queryPublic="queryPublic"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { AppstoreOutlined } from '@ant-design/icons-vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import SpaceUsageAnalyze from '@/components/analyze/SpaceUsageAnalyze.vue'
import SpaceTagAnalyze from '@/components/analyze/SpaceTagAnalyze.vue'
import SpaceSizeAnalyze from '@/components/analyze/SpaceSizeAnalyze.vue'
import SpaceUserAnalyze from '@/components/analyze/SpaceUserAnalyze.vue'
import SpaceRankAnalyze from '@/components/analyze/SpaceRankAnalyze.vue'
import { useLoginUserStore } from '@/stores/useLoginUserStore.ts'

const route = useRoute()
const router = useRouter()
const loginUserStore = useLoginUserStore()

const spaceId = computed(() =>
  typeof route.query?.spaceId === 'string' ? route.query.spaceId : undefined,
)
const queryAll = computed(() => !!route.query?.queryAll)
const queryPublic = computed(() => !!route.query?.queryPublic)

const scopeLabel = computed(() => {
  if (queryAll.value) return '全部空间'
  if (queryPublic.value) return '公共图库'
  return `空间 ${spaceId.value ?? '—'}`
})
const scopeText = computed(() => {
  if (queryAll.value) {
    return '汇总全平台所有空间的用量、标签与上传行为，用于容量规划与运营决策。'
  }
  if (queryPublic.value) {
    return '公共图库的整体画像：素材结构、体积分布与热门标签。'
  }
  return '这个空间的用量、标签热度与成员贡献一目了然。'
})

const isAdmin = computed(() => loginUserStore.loginUser.userRole === 'admin')
</script>

<style scoped>
.scope-chip {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 7px 14px;
  border-radius: var(--r-pill);
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line-glass);
  font-size: 12.5px;
  font-weight: 700;
  color: var(--ink-2);
  box-shadow: var(--shadow-s);
}

.scope-chip__dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--grad-brand);
  box-shadow: 0 0 0 2px rgba(52, 125, 112, 0.14);
}

.analyze-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(420px, 1fr));
  gap: var(--gap-3);
  align-items: stretch;
}

.analyze-grid > * {
  min-width: 0;
}

@media (max-width: 900px) {
  .analyze-grid {
    grid-template-columns: 1fr;
  }
}
</style>
