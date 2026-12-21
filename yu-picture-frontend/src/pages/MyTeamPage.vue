<template>
  <div id="myTeamPage" class="page my-team-page">
    <PageHeader eyebrow="TEAM WORKSPACE" title="我的团队">
      <template #actions>
        <span class="chip chip--ghost tnum">共 {{ teams.length }} 个团队</span>
        <a-button type="primary" @click="openJoin">
          <template #icon><UserAddOutlined /></template>
          加入团队空间
        </a-button>
      </template>
    </PageHeader>

    <div v-if="loading" class="team-state panel">
      <a-spin size="large" />
    </div>

    <EmptyState
      v-else-if="!teams.length"
      title="还没有加入团队"
      description="用邀请码加入一个团队，或者去「我的空间」创建一个团队空间。"
    >
      <template #icon><TeamOutlined /></template>
      <template #action>
        <a-button type="primary" @click="openJoin">
          <template #icon><UserAddOutlined /></template>
          通过邀请码加入
        </a-button>
        <a-button @click="router.push('/my_space')">去创建团队空间</a-button>
      </template>
    </EmptyState>

    <div v-else class="team-list">
      <section
        v-for="team in teams"
        :key="team.id ?? team.spaceId"
        class="team-card panel"
        role="button"
        tabindex="0"
        @click="openTeam(team)"
        @keydown.enter="openTeam(team)"
      >
        <div class="team-card__info">
          <span class="team-card__icon"><TeamOutlined /></span>
          <div class="team-card__meta">
            <div class="team-card__name-row">
              <h3 class="team-card__name">{{ team.space?.spaceName || '未命名团队' }}</h3>
              <span class="chip chip--grad">{{ roleText(team.spaceRole) }}</span>
            </div>
            <div class="team-card__members tnum">
              共 {{ memberCountMap[String(team.spaceId)] ?? 0 }} 位成员
            </div>
          </div>
        </div>
        <span class="team-card__enter">查看成员 <ArrowRightOutlined /></span>
      </section>
    </div>

    <!-- 通过邀请码加入团队空间 -->
    <a-modal
      v-model:open="joinOpen"
      title="加入团队空间"
      :confirm-loading="joining"
      ok-text="加入"
      cancel-text="取消"
      @ok="submitJoin"
    >
      <div class="join-dialog">
        <p class="join-dialog__tip">
          请输入团队空间管理员分享的邀请码。加入后默认拥有「浏览者」权限，管理员可在团队详情中调整角色。
        </p>
        <a-input
          v-model:value="joinCode"
          size="large"
          placeholder="请输入邀请码，例如 AB12CD34"
          allow-clear
          @press-enter="submitJoin"
        />
      </div>
    </a-modal>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { ArrowRightOutlined, TeamOutlined, UserAddOutlined } from '@ant-design/icons-vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import {
  joinSpaceUsingPost,
  listMyTeamSpaceUsingPost,
  listSpaceUserUsingPost,
} from '@/api/spaceUserController.ts'
import { SPACE_ROLE_MAP } from '@/constants/space.ts'
import { useLoginUserStore } from '@/stores/useLoginUserStore.ts'

const router = useRouter()
const loginUserStore = useLoginUserStore()

const loading = ref(true)
const teams = ref<API.SpaceUserVO[]>([])
const memberCountMap = reactive<Record<string, number>>({})

const roleText = (role?: string) => (role && SPACE_ROLE_MAP[role]) || '成员'

// 团队卡片只展示总成员数，这里并行获取各团队成员数量
const fetchMemberCounts = async () => {
  await Promise.all(
    teams.value.map(async (team) => {
      const spaceId = String(team.spaceId ?? '')
      if (!spaceId) {
        return
      }
      try {
        const res = await listSpaceUserUsingPost({ spaceId })
        if (res.data.code === 0 && res.data.data) {
          memberCountMap[spaceId] = res.data.data.length
        }
      } catch {
        // 单个团队人数加载失败不影响其他团队展示
      }
    }),
  )
}

const fetchTeams = async () => {
  loading.value = true
  try {
    if (!loginUserStore.loginUser?.id) {
      await loginUserStore.fetchLoginUser()
    }
    if (!loginUserStore.loginUser?.id) {
      router.replace('/user/login?redirect=%2Fmy_team')
      return
    }
    const res = await listMyTeamSpaceUsingPost()
    if (res.data.code === 0 && res.data.data) {
      teams.value = res.data.data ?? []
      await fetchMemberCounts()
    } else {
      message.error('加载我的团队失败：' + (res.data.message || '未知错误'))
    }
  } catch (e: any) {
    message.error('加载我的团队失败：' + (e?.message ?? '网络异常'))
  } finally {
    loading.value = false
  }
}

// 点击团队框进入团队详情页（展示团队成员与权限管理）
const openTeam = (team: API.SpaceUserVO) => {
  if (team.spaceId) {
    router.push(`/my_team/${team.spaceId}`)
  }
}

// ---------- 通过邀请码加入团队空间 ----------
const joinOpen = ref(false)
const joining = ref(false)
const joinCode = ref('')

const openJoin = () => {
  joinCode.value = ''
  joinOpen.value = true
}

const submitJoin = async () => {
  const code = joinCode.value.trim()
  if (!code) {
    message.warning('请输入邀请码')
    return
  }
  joining.value = true
  try {
    const res = await joinSpaceUsingPost({ inviteCode: code })
    if (res.data.code === 0 && res.data.data) {
      message.success('加入团队空间成功')
      joinOpen.value = false
      window.dispatchEvent(new CustomEvent('team-space-joined'))
      await fetchTeams()
    } else {
      message.error('加入失败：' + (res.data.message || '邀请码无效'))
    }
  } catch (e: any) {
    message.error('加入失败：' + (e?.message ?? '网络异常'))
  } finally {
    joining.value = false
  }
}

onMounted(fetchTeams)
</script>

<style scoped>
.my-team-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.team-state {
  display: grid;
  place-items: center;
  min-height: 260px;
}

.team-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(360px, 1fr));
  gap: 14px;
}

.team-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 18px;
  cursor: pointer;
  transition: transform var(--dur-2) var(--ease), box-shadow var(--dur-2) var(--ease),
    border-color var(--dur-2) var(--ease);
}

.team-card:hover,
.team-card:focus-visible {
  transform: translateY(-3px);
  border-color: rgba(52, 125, 112, 0.35);
  box-shadow: var(--shadow-m);
  outline: none;
}

.team-card__info {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  min-width: 0;
  flex: 1;
}

.team-card__icon {
  flex: none;
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  border-radius: var(--r-m);
  background: var(--grad-brand-soft);
  color: var(--brand-1);
  font-size: 19px;
}

.team-card__meta {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.team-card__name-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.team-card__name {
  margin: 0;
  font-size: 16px;
  font-weight: 800;
  color: var(--ink-1);
  word-break: break-word;
}

.team-card__members {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink-3);
}

.team-card__enter {
  flex: none;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12.5px;
  font-weight: 700;
  color: var(--brand-ink);
  white-space: nowrap;
}

.join-dialog {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.join-dialog__tip {
  margin: 0;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--ink-3);
}

@media (max-width: 640px) {
  .team-list {
    grid-template-columns: 1fr;
  }
}
</style>
