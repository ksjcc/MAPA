<template>
  <div id="mySpacePage" class="page myspace-page">
    <header class="repo-head">
      <div class="repo-head__copy">
        <span class="eyebrow"><span class="eyebrow__dot" />我的仓库 · MY REPOSITORY</span>
        <h1 class="repo-head__title">我的空间</h1>
      </div>
      <div class="repo-head__actions">
        <a-button @click="openJoin">
          <template #icon><UserAddOutlined /></template>
          加入团队空间
        </a-button>
        <a-button type="primary" size="large" @click="openCreate()">
          <template #icon><PlusOutlined /></template>
          创建子空间
        </a-button>
      </div>
    </header>

    <div class="repo-tabs">
      <button
        v-for="tab in tabs"
        :key="tab.key"
        type="button"
        class="repo-tab"
        :class="{ 'is-active': activeTab === tab.key }"
        @click="activeTab = tab.key"
      >
        <component :is="tab.icon" />
        <span>{{ tab.label }}</span>
        <span class="repo-tab__count">{{ tab.count }}</span>
      </button>
    </div>

    <section class="repo-body panel">
      <div v-if="loading" class="repo-skeleton">
        <div v-for="i in 8" :key="i" class="repo-skeleton__card">
          <div class="shimmer repo-skeleton__icon" />
          <div class="shimmer repo-skeleton__line" />
          <div class="shimmer repo-skeleton__line repo-skeleton__line--short" />
        </div>
      </div>

      <div v-else-if="error" class="repo-empty">
        <CloudSyncOutlined class="repo-empty__icon" />
        <h3>仓库暂时无法加载</h3>
        <p>{{ error }}</p>
        <a-button type="primary" @click="reload">重新加载</a-button>
      </div>

      <template v-else-if="currentList.length">
        <div class="repo-grid">
          <article
            v-for="item in currentList"
            :key="item.space.id"
            class="repo-card"
            @click="openSpace(item.space.id)"
          >
            <div class="repo-card__top">
              <span class="repo-card__folder">
                <FolderFilled />
                <span class="repo-card__shine" />
              </span>
              <div class="repo-card__badges">
                <span class="chip chip--ghost">
                  {{ SPACE_TYPE_MAP[item.space.spaceType ?? 0] }}
                </span>
                <span v-if="item.role" class="chip chip--grad">{{ SPACE_ROLE_MAP[item.role] }}</span>
              </div>
            </div>
            <div class="repo-card__name" :title="item.space.spaceName">
              {{ item.space.spaceName || '未命名空间' }}
            </div>
            <div class="repo-card__meta">
              <span>{{ SPACE_LEVEL_MAP[item.space.spaceLevel ?? 0] }}</span>
              <span class="dot">·</span>
              <span>{{ item.space.totalCount ?? 0 }} 张图片</span>
              <span class="dot">·</span>
              <span>{{ formatSize(item.space.totalSize) }}</span>
            </div>
            <div class="repo-card__owner">
              <a-avatar :size="22" :src="item.space.user?.userAvatar">
                {{ (item.space.user?.userName ?? item.space.spaceName ?? '空').slice(0, 1) }}
              </a-avatar>
              <span>{{ item.space.user?.userName || item.ownerLabel }}</span>
            </div>
            <div class="repo-card__foot">
              <button class="repo-link" type="button" @click.stop="openSpace(item.space.id)">
                <FolderOpenOutlined /> 打开空间
              </button>
              <div class="repo-card__ops">
                <button
                  v-if="canManage(item)"
                  class="repo-op"
                  type="button"
                  title="重命名"
                  @click.stop="openRename(item.space)"
                >
                  <EditOutlined />
                </button>
                <button
                  v-if="canManage(item)"
                  class="repo-op repo-op--danger"
                  type="button"
                  title="删除空间"
                  @click.stop="confirmDelete(item.space)"
                >
                  <DeleteOutlined />
                </button>
              </div>
            </div>
          </article>
        </div>
      </template>

      <div v-else class="repo-empty">
        <span class="repo-empty__folder"><FolderOpenOutlined /></span>
        <h3>还没有{{ activeTab === 'private' ? '私人' : '团队' }}子空间</h3>
        <p>点击顶部「创建子空间」，创建一个{{ activeTab === 'private' ? '私人空间' : '团队空间' }}仓库文件夹。</p>
        <a-button type="primary" @click="openCreate(activeTab === 'team' ? 1 : 0)">
          <template #icon><PlusOutlined /></template>
          创建{{ activeTab === 'private' ? '私人空间' : '团队空间' }}
        </a-button>
      </div>
    </section>

    <!-- 创建子空间 -->
    <a-modal
      v-model:open="createOpen"
      title="创建子空间"
      :confirm-loading="creating"
      ok-text="创建并进入"
      cancel-text="取消"
      width="560px"
      @ok="submitCreate"
    >
      <div class="create-dialog">
        <div class="create-dialog__types">
          <button
            type="button"
            class="create-type"
            :class="{ 'is-active': createForm.spaceType === SPACE_TYPE_ENUM.PRIVATE }"
            @click="createForm.spaceType = SPACE_TYPE_ENUM.PRIVATE"
          >
            <span class="create-type__icon"><UserOutlined /></span>
            <b>私人空间</b>
            <small>仅自己可见，用来存放个人素材</small>
          </button>
          <button
            type="button"
            class="create-type"
            :class="{ 'is-active': createForm.spaceType === SPACE_TYPE_ENUM.TEAM }"
            @click="createForm.spaceType = SPACE_TYPE_ENUM.TEAM"
          >
            <span class="create-type__icon"><TeamOutlined /></span>
            <b>团队空间</b>
            <small>可邀请成员协作，共享同一份图库</small>
          </button>
        </div>

        <a-form layout="vertical" class="create-dialog__form" @submit.prevent="submitCreate">
          <a-form-item label="子空间名称" required>
            <a-input
              v-model:value="createForm.spaceName"
              size="large"
              placeholder="例如：品牌视觉素材库"
              :maxlength="30"
              allow-clear
              @press-enter="submitCreate"
            />
          </a-form-item>
          <a-form-item label="空间等级">
            <div class="create-levels">
              <button
                v-for="level in spaceLevels"
                :key="level.value"
                type="button"
                class="create-level"
                :class="{ 'is-active': createForm.spaceLevel === level.value }"
                @click="createForm.spaceLevel = level.value ?? 0"
              >
                <b>{{ level.text }}</b>
                <span>{{ formatSize(level.maxSize) }} · {{ level.maxCount }} 张</span>
              </button>
            </div>
          </a-form-item>
        </a-form>
      </div>
    </a-modal>

    <!-- 重命名子空间 -->
    <a-modal
      v-model:open="renameOpen"
      title="重命名子空间"
      :confirm-loading="renaming"
      ok-text="保存"
      cancel-text="取消"
      @ok="submitRename"
    >
      <a-form layout="vertical">
        <a-form-item label="子空间名称" required>
          <a-input
            v-model:value="renameForm.spaceName"
            size="large"
            :maxlength="30"
            placeholder="请输入新的子空间名称"
            @press-enter="submitRename"
          />
        </a-form-item>
      </a-form>
    </a-modal>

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
          请输入团队空间管理员分享的邀请码。加入后默认拥有「浏览者」权限，管理员可在成员管理中调整角色。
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
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Modal, message } from 'ant-design-vue'
import {
  CloudSyncOutlined,
  DeleteOutlined,
  EditOutlined,
  FolderFilled,
  FolderOpenOutlined,
  PlusOutlined,
  TeamOutlined,
  UserAddOutlined,
  UserOutlined,
} from '@ant-design/icons-vue'
import { useLoginUserStore } from '@/stores/useLoginUserStore.ts'
import {
  addSpaceUsingPost,
  deleteSpaceUsingPost,
  editSpaceUsingPost,
  listSpaceLevelUsingGet,
  listSpaceVoByPageUsingPost,
} from '@/api/spaceController.ts'
import { joinSpaceUsingPost, listMyTeamSpaceUsingPost } from '@/api/spaceUserController.ts'
import {
  SPACE_LEVEL_ENUM,
  SPACE_LEVEL_MAP,
  SPACE_ROLE_MAP,
  SPACE_TYPE_ENUM,
  SPACE_TYPE_MAP,
} from '@/constants/space.ts'
import { formatSize } from '@/utils'

interface RepoSpaceItem {
  space: API.SpaceVO
  role?: string
  ownerLabel: string
}

const router = useRouter()
const loginUserStore = useLoginUserStore()

const activeTab = ref<'private' | 'team'>('private')
const loading = ref(true)
const error = ref('')
const privateSpaces = ref<RepoSpaceItem[]>([])
const teamSpaces = ref<RepoSpaceItem[]>([])
const spaceLevels = ref<API.SpaceLevel[]>([])

const tabs = computed(() => [
  { key: 'private' as const, label: '私人空间', icon: UserOutlined, count: privateSpaces.value.length },
  { key: 'team' as const, label: '团队空间', icon: TeamOutlined, count: teamSpaces.value.length },
])

const currentList = computed(() =>
  activeTab.value === 'private' ? privateSpaces.value : teamSpaces.value,
)

const canManage = (item: RepoSpaceItem) => {
  return (
    item.space.userId === loginUserStore.loginUser.id ||
    loginUserStore.loginUser.userRole === 'admin'
  )
}

const openSpace = (id?: number | string) => {
  if (id) router.push(`/space/${id}`)
}

const fetchSpaces = async () => {
  loading.value = true
  error.value = ''
  const loginUser = loginUserStore.loginUser
  if (!loginUser?.id) {
    await loginUserStore.fetchLoginUser()
  }
  const userId = loginUserStore.loginUser.id
  if (!userId) {
    router.replace('/user/login?redirect=%2Fmy_space')
    loading.value = false
    return
  }
  try {
    const [privateRes, teamRes] = await Promise.all([
      listSpaceVoByPageUsingPost({
        userId,
        spaceType: SPACE_TYPE_ENUM.PRIVATE,
        current: 1,
        pageSize: 100,
        sortField: 'createTime',
        sortOrder: 'descend',
      }),
      listMyTeamSpaceUsingPost(),
    ])
    if (privateRes.data.code === 0) {
      privateSpaces.value = (privateRes.data.data?.records ?? [])
        .filter((space) => space.spaceType === SPACE_TYPE_ENUM.PRIVATE)
        .map((space) => ({
          space,
          ownerLabel: '我',
        }))
    } else {
      throw new Error(privateRes.data.message || '加载私人空间失败')
    }
    if (teamRes.data.code === 0) {
      teamSpaces.value = (teamRes.data.data ?? [])
        .filter((item) => item.space && item.space.spaceType === SPACE_TYPE_ENUM.TEAM)
        .map((item) => ({
          space: item.space as API.SpaceVO,
          role: item.spaceRole,
          ownerLabel: '团队成员',
        }))
    } else {
      throw new Error(teamRes.data.message || '加载团队空间失败')
    }
  } catch (e: any) {
    error.value = e?.message ?? '网络异常，请稍后重试'
  } finally {
    loading.value = false
  }
}

const reload = () => {
  fetchSpaces()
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
      router.push(`/space/${res.data.data}`)
    } else {
      message.error('加入失败：' + (res.data.message || '邀请码无效'))
    }
  } catch (e: any) {
    message.error('加入失败：' + (e?.message ?? '网络异常'))
  } finally {
    joining.value = false
  }
}

// ---------- 创建子空间 ----------
const createOpen = ref(false)
const creating = ref(false)
const createForm = reactive<{
  spaceName: string
  spaceType: number
  spaceLevel: number
}>({
  spaceName: '',
  spaceType: SPACE_TYPE_ENUM.PRIVATE,
  spaceLevel: SPACE_LEVEL_ENUM.COMMON,
})

const openCreate = (type: number = 0) => {
  createForm.spaceName = ''
  createForm.spaceType = type
  createForm.spaceLevel = SPACE_LEVEL_ENUM.COMMON
  createOpen.value = true
}

const submitCreate = async () => {
  if (!createForm.spaceName.trim()) {
    message.warning('请输入子空间名称')
    return
  }
  creating.value = true
  try {
    const res = await addSpaceUsingPost({
      spaceName: createForm.spaceName.trim(),
      spaceType: createForm.spaceType,
      spaceLevel: createForm.spaceLevel,
    })
    if (res.data.code === 0 && res.data.data) {
      message.success('子空间创建成功')
      createOpen.value = false
      router.push(`/space/${res.data.data}`)
    } else {
      message.error(res.data.message || '创建失败')
    }
  } catch (e: any) {
    message.error('创建失败：' + (e?.message ?? '网络异常'))
  } finally {
    creating.value = false
  }
}

// ---------- 重命名 ----------
const renameOpen = ref(false)
const renaming = ref(false)
const renameForm = reactive({
  id: undefined as number | string | undefined,
  spaceName: '',
})

const openRename = (space: API.SpaceVO) => {
  renameForm.id = space.id
  renameForm.spaceName = space.spaceName ?? ''
  renameOpen.value = true
}

const submitRename = async () => {
  if (!renameForm.id || !renameForm.spaceName.trim()) {
    message.warning('请输入空间名称')
    return
  }
  renaming.value = true
  try {
    const res = await editSpaceUsingPost({ id: renameForm.id, spaceName: renameForm.spaceName.trim() })
    if (res.data.code === 0) {
      message.success('重命名成功')
      renameOpen.value = false
      fetchSpaces()
    } else {
      message.error(res.data.message || '重命名失败')
    }
  } catch (e: any) {
    message.error('重命名失败：' + (e?.message ?? '网络异常'))
  } finally {
    renaming.value = false
  }
}

// ---------- 删除 ----------
const confirmDelete = (space: API.SpaceVO) => {
  if (!space.id) return
  Modal.confirm({
    title: `删除子空间「${space.spaceName || '未命名'}」？`,
    content: '删除后该空间将从仓库中移除，此操作不可撤销。',
    okText: '删除',
    okType: 'danger',
    cancelText: '取消',
    async onOk() {
      const res = await deleteSpaceUsingPost({ id: space.id })
      if (res.data.code === 0) {
        message.success('已删除')
        fetchSpaces()
      } else {
        message.error(res.data.message || '删除失败')
        throw new Error(res.data.message || '删除失败')
      }
    },
  })
}

const fetchLevels = async () => {
  const res = await listSpaceLevelUsingGet()
  if (res.data.code === 0 && res.data.data) {
    spaceLevels.value = res.data.data
  }
}

onMounted(() => {
  fetchLevels()
  fetchSpaces()
})
</script>

<style scoped>
.myspace-page {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  padding-top: 14px;
  padding-bottom: 16px;
}

.repo-head {
  flex: none;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 18px;
  margin-bottom: 12px;
}

.repo-head__title {
  margin-top: 6px;
  font-size: clamp(24px, 2.2vw, 34px);
  font-weight: 800;
  letter-spacing: -0.035em;
  color: var(--ink-1);
  line-height: 1.15;
}

.repo-head__desc {
  margin-top: 6px;
  color: var(--ink-3);
  font-size: 13px;
  max-width: 760px;
}

.repo-head__actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: none;
  padding-bottom: 4px;
}

.repo-tabs {
  flex: none;
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}

.repo-tab {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 40px;
  padding: 0 16px;
  border-radius: var(--r-m);
  border: 1px solid var(--line-glass);
  background: rgba(255, 255, 255, 0.72);
  color: var(--ink-2);
  font-size: 13.5px;
  font-weight: 700;
  cursor: pointer;
  transition: all var(--dur-2) var(--ease);
}

.repo-tab:hover {
  color: var(--ink-1);
  border-color: rgba(115, 89, 238, 0.35);
}

.repo-tab.is-active {
  color: #fff;
  background: var(--grad-brand);
  border-color: transparent;
  box-shadow: 0 10px 22px -14px rgba(52, 125, 112, 0.65);
}

.repo-tab__count {
  min-width: 22px;
  padding: 0 7px;
  border-radius: var(--r-pill);
  background: rgba(19, 26, 66, 0.06);
  color: inherit;
  font-size: 11px;
  text-align: center;
  line-height: 20px;
}

.repo-tab.is-active .repo-tab__count {
  background: rgba(255, 255, 255, 0.22);
}

.repo-tabs__hint {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--ink-4);
  font-size: 12px;
}

.repo-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 18px;
  border-radius: var(--r-l);
}

.repo-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(230px, 1fr));
  gap: 14px;
}

.repo-card {
  position: relative;
  display: flex;
  flex-direction: column;
  min-height: 188px;
  padding: 16px;
  border-radius: var(--r-m);
  border: 1px solid var(--line-glass);
  background: linear-gradient(160deg, #fffefa 0%, #f7f8f3 100%);
  cursor: pointer;
  transition: transform var(--dur-2) var(--ease), box-shadow var(--dur-2) var(--ease),
    border-color var(--dur-2) var(--ease);
}

.repo-card:hover {
  transform: translateY(-3px);
  border-color: rgba(115, 89, 238, 0.35);
  box-shadow: 0 18px 32px -24px rgba(36, 50, 44, 0.35);
}

.repo-card__top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
}

.repo-card__folder {
  position: relative;
  display: grid;
  place-items: center;
  width: 52px;
  height: 44px;
  border-radius: 8px 8px 4px 4px;
  background: linear-gradient(160deg, #f1c75f, #e0a93a);
  color: #7a571d;
  font-size: 26px;
  box-shadow: inset 0 -3px 0 rgba(122, 87, 29, 0.16);
}

.repo-card__shine {
  position: absolute;
  top: 5px;
  left: 7px;
  width: 14px;
  height: 4px;
  border-radius: 4px;
  background: rgba(255, 255, 255, 0.45);
}

.repo-card__badges {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  justify-content: flex-end;
}

.repo-card__badges .chip {
  font-size: 10px;
  padding: 2px 8px;
}

.repo-card__name {
  margin-top: 14px;
  font-size: 16px;
  font-weight: 750;
  color: var(--ink-1);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.repo-card__meta {
  margin-top: 5px;
  display: flex;
  align-items: center;
  gap: 5px;
  flex-wrap: wrap;
  color: var(--ink-4);
  font-size: 11.5px;
}

.repo-card__meta .dot {
  opacity: 0.5;
}

.repo-card__owner {
  margin-top: 10px;
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--ink-3);
  font-size: 11.5px;
}

.repo-card__foot {
  margin-top: auto;
  padding-top: 12px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-top: 1px dashed var(--line);
}

.repo-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--brand-ink);
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}

.repo-card__ops {
  display: flex;
  align-items: center;
  gap: 4px;
  opacity: 0.35;
  transition: opacity var(--dur-2) var(--ease);
}

.repo-card:hover .repo-card__ops {
  opacity: 1;
}

.repo-op {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--ink-3);
  cursor: pointer;
}

.repo-op:hover {
  background: rgba(115, 89, 238, 0.1);
  color: var(--brand-ink);
}

.repo-op--danger:hover {
  background: rgba(200, 60, 60, 0.1);
  color: #b83c3c;
}

.repo-empty {
  min-height: 300px;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  text-align: center;
  color: var(--ink-3);
}

.repo-empty__folder {
  display: grid;
  place-items: center;
  width: 72px;
  height: 72px;
  margin-bottom: 6px;
  border-radius: 16px;
  background: linear-gradient(160deg, #f6efd7, #eef3ee);
  color: #c79a36;
  font-size: 34px;
}

.repo-empty__icon {
  font-size: 38px;
  color: #c79a36;
  margin-bottom: 6px;
}

.repo-empty h3 {
  font-size: 17px;
  color: var(--ink-1);
}

.repo-empty p {
  font-size: 13px;
  margin-bottom: 8px;
}

.repo-skeleton {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(230px, 1fr));
  gap: 14px;
}

.repo-skeleton__card {
  min-height: 188px;
  padding: 16px;
  border-radius: var(--r-m);
  border: 1px solid var(--line-glass);
  background: rgba(255, 255, 255, 0.6);
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.repo-skeleton__icon {
  width: 52px;
  height: 44px;
  border-radius: 8px;
}

.repo-skeleton__line {
  width: 70%;
  height: 14px;
  border-radius: 4px;
}

.repo-skeleton__line--short {
  width: 45%;
  height: 11px;
}

/* 创建弹窗 */
.create-dialog__types {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
  margin-bottom: 16px;
}

.create-type {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 3px;
  padding: 12px;
  border-radius: var(--r-m);
  border: 1px solid var(--line-strong);
  background: rgba(255, 255, 255, 0.8);
  text-align: left;
  cursor: pointer;
  transition: all var(--dur-2) var(--ease);
}

.create-type:hover {
  border-color: rgba(115, 89, 238, 0.45);
}

.create-type.is-active {
  border-color: var(--brand-1);
  background: var(--grad-brand-soft);
  box-shadow: inset 0 0 0 1px var(--brand-1);
}

.create-type__icon {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 8px;
  background: rgba(115, 89, 238, 0.1);
  color: var(--brand-1);
  font-size: 16px;
  margin-bottom: 4px;
}

.create-type b {
  color: var(--ink-1);
  font-size: 14px;
}

.create-type small {
  color: var(--ink-4);
  font-size: 11.5px;
  line-height: 1.45;
}

.create-levels {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.create-level {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 10px;
  border-radius: var(--r-s);
  border: 1px solid var(--line-strong);
  background: rgba(255, 255, 255, 0.8);
  text-align: left;
  cursor: pointer;
}

.create-level b {
  color: var(--ink-1);
  font-size: 13px;
}

.create-level span {
  color: var(--ink-4);
  font-size: 11px;
}

.create-level.is-active {
  border-color: var(--brand-1);
  background: var(--grad-brand-soft);
  box-shadow: inset 0 0 0 1px var(--brand-1);
}

@media (max-width: 760px) {
  .repo-head {
    flex-direction: column;
    align-items: flex-start;
  }

  .repo-tabs__hint {
    display: none;
  }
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
</style>
