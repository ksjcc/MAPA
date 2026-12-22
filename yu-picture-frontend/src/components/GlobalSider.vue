<template>
  <aside class="workspace">
    <div class="workspace__section">
      <div class="workspace__label">我的图库</div>
      <router-link to="/my_space" class="ws-item" :class="{ 'is-active': route.path === '/my_space' }">
        <span class="ws-item__icon"><UserOutlined /></span>
        <span class="ws-item__text">我的空间</span>
      </router-link>
      <router-link
        to="/design-plan"
        class="ws-item"
        :class="{ 'is-active': route.path === '/design-plan' }"
      >
        <span class="ws-item__icon"><BookOutlined /></span>
        <span class="ws-item__text">设计方案库</span>
      </router-link>
    </div>

    <div class="workspace__section">
      <div class="workspace__label">我的团队</div>
      <router-link
        to="/my_team"
        class="ws-item ws-item--team"
        :class="{ 'is-active': route.path === '/my_team' }"
      >
        <span class="ws-item__icon"><TeamOutlined /></span>
        <span class="ws-item__text">我的团队</span>
        <span v-if="teamSpaces.length" class="ws-item__role">{{ teamSpaces.length }}</span>
      </router-link>
    </div>

    <div class="workspace__promo" @click="router.push('/assistant')">
      <div class="workspace__promo-glow" />
      <span class="workspace__promo-badge">AI</span>
      <div class="workspace__promo-title">配图灵感助手</div>
      <div class="workspace__promo-desc">聊聊你的主题，为你挑选合适的素材</div>
      <span class="workspace__promo-link">立即体验 <ArrowRightOutlined /></span>
    </div>
  </aside>
</template>
<script lang="ts" setup>
import { onMounted, onUnmounted, ref, watchEffect } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowRightOutlined,
  BookOutlined,
  TeamOutlined,
  UserOutlined,
} from '@ant-design/icons-vue'
import { message } from 'ant-design-vue'
import { useLoginUserStore } from '@/stores/useLoginUserStore.ts'
import { listMyTeamSpaceUsingPost } from '@/api/spaceUserController.ts'

const route = useRoute()
const router = useRouter()
const loginUserStore = useLoginUserStore()

const teamSpaces = ref<API.SpaceUserVO[]>([])

const fetchTeamSpaceList = async () => {
  if (!loginUserStore.loginUser.id) {
    return
  }
  const res = await listMyTeamSpaceUsingPost()
  if (res.data.code === 0 && res.data.data) {
    teamSpaces.value = res.data.data
  } else {
    message.error('加载我的团队空间失败，' + res.data.message)
  }
}

watchEffect(() => {
  if (loginUserStore.loginUser.id) {
    fetchTeamSpaceList()
  } else {
    teamSpaces.value = []
  }
})

// 通过邀请码加入团队空间后，通知侧边栏刷新团队列表
onMounted(() => window.addEventListener('team-space-joined', fetchTeamSpaceList))
onUnmounted(() => window.removeEventListener('team-space-joined', fetchTeamSpaceList))
</script>

<style scoped>
.workspace {
  position: sticky;
  top: calc(var(--header-h) + var(--gap-4));
  flex: none;
  width: 232px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 14px;
  border-radius: var(--r-l);
  background: var(--surface);
  border: 1px solid var(--color-hairline-soft);
  box-shadow: none;
}

.workspace__section {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.workspace__label {
  padding: 6px 10px 4px;
  font-size: 11px;
  font-weight: 750;
  letter-spacing: 0.14em;
  text-transform: uppercase;
  color: var(--ink-4);
}

.ws-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 10px;
  border-radius: var(--r-m);
  color: var(--ink-2);
  font-weight: 600;
  font-size: 13.5px;
  transition: all var(--dur-2) var(--ease);
  min-width: 0;
}

.ws-item:hover {
  background: var(--color-surface-card);
  color: var(--color-ink);
  transform: translateX(2px);
}

.ws-item.is-active {
  background: var(--color-surface-card);
  color: var(--color-primary);
  box-shadow: none;
}

.ws-item__icon {
  width: 26px;
  height: 26px;
  display: grid;
  place-items: center;
  border-radius: var(--r-pill);
  background: var(--color-surface-card);
  color: var(--brand-1);
  font-size: 13px;
  flex: none;
}

.ws-item.is-active .ws-item__icon {
  background: var(--color-primary);
  color: #fff;
  box-shadow: none;
}

.ws-item__text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ws-item__role {
  margin-left: auto;
  font-size: 10px;
  font-weight: 700;
  color: var(--ink-4);
  background: rgba(19, 26, 66, 0.05);
  border-radius: 2px;
  padding: 1px 7px;
  flex: none;
}

/* 推广卡 */
.workspace__promo {
  position: relative;
  overflow: hidden;
  padding: 16px;
  border-radius: var(--r-m);
  background: var(--color-surface-card);
  color: var(--color-ink);
  cursor: pointer;
  isolation: isolate;
  transition: transform var(--dur-2) var(--ease), box-shadow var(--dur-2) var(--ease);
}

.workspace__promo:hover {
  transform: translateY(-1px);
  box-shadow: none;
}

.workspace__promo-glow {
  display: none;
}

.workspace__promo-badge {
  display: inline-block;
  padding: 1px 8px;
  margin-bottom: 8px;
  border-radius: 2px;
  background: var(--color-primary);
  border: 1px solid var(--color-primary);
  color: #fff;
  font-size: 10px;
  font-weight: 800;
  letter-spacing: 0.1em;
}

.workspace__promo-title {
  font-size: 14px;
  font-weight: 750;
  letter-spacing: -0.01em;
}

.workspace__promo-desc {
  margin-top: 4px;
  font-size: 11.5px;
  line-height: 1.55;
  color: var(--color-mute);
}

.workspace__promo-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  margin-top: 10px;
  font-size: 11.5px;
  font-weight: 700;
  color: var(--color-primary);
}

@media (max-width: 1080px) {
  .workspace {
    display: none;
  }
}

/* Light mineral rail with fine separators and a calm green feature panel. */
.workspace {
  width: 224px;
  padding: 17px 13px;
  border-radius: 3px;
  background: #f8f9f5;
  border: 1px solid #d5ded7;
  box-shadow: 0 8px 24px rgba(34, 35, 51, 0.05);
}
.workspace__label { color: #829087; }
.ws-item { color: #585b6e; border-radius: 2px; }
.ws-item:hover { background: #edf3ee; color: #5943d2; }
.ws-item.is-active { background: #f3efff; color: #5943d2; box-shadow: inset 2px 0 #7359ee; }
.ws-item__icon { background: #edf2ed; color: #7359ee; border-radius: 2px; }
.ws-item.is-active .ws-item__icon { background: #7359ee; color: #fffefa; }
.ws-item__role { color: #767a8e; background: #edf2ed; border-radius: 2px; }
.workspace__promo {
  border: 1px solid #c8d8cd;
  border-radius: 3px;
  background: #eaf1eb;
  color: #222333;
}
.workspace__promo-badge { background: #b6a9f1; border-color: #b6a9f1; color: #303144; border-radius: 2px; }
.workspace__promo-desc { color: #65766d; }
.workspace__promo-link { color: #5943d2; }
</style>
