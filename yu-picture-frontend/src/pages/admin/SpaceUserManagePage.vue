<template>
  <div id="spaceManagePage" class="page">
    <div class="team-head">
      <div class="team-head__left">
        <span class="team-head__icon"><TeamOutlined /></span>
        <div class="team-head__meta">
          <div class="team-head__title-row">
            <h2 class="team-head__title">{{ spaceInfo?.spaceName || '团队详情' }}</h2>
            <span class="chip chip--ghost tnum">{{ dataList.length }} 位成员</span>
          </div>
          <p class="team-head__desc">
            {{ myRoleDescription || '查看团队成员，并按你在团队中的权限管理成员。' }}
          </p>
        </div>
      </div>
      <div class="team-head__actions">
        <a-button size="small" @click="router.push('/my_team')">我的团队</a-button>
        <a-button size="small" type="primary" ghost @click="router.push(`/space/${id}`)">
          <template #icon><AppstoreOutlined /></template>
          进入空间
        </a-button>
      </div>
    </div>

    <!-- 邀请码 + 添加成员（紧凑工具条） -->
    <div v-if="canManage" class="team-toolbar panel">
      <div v-if="isTeamSpace" class="team-toolbar__invite">
        <span class="team-toolbar__label" title="邀请码可多人重复使用，加入后默认是浏览者权限">
          <LinkOutlined /> 邀请码
        </span>
        <span class="invite-code tnum">{{ inviteCode || '—' }}</span>
        <a-button size="small" :disabled="!inviteCode" @click="copyInviteCode">
          <template #icon><CopyOutlined /></template>
          复制
        </a-button>
        <a-popconfirm
          title="重置后旧邀请码会立即失效，确定重置吗？"
          ok-text="重置"
          cancel-text="取消"
          @confirm="handleResetInviteCode"
        >
          <a-button size="small" danger :loading="inviteCodeLoading">
            <template #icon><ReloadOutlined /></template>
            重置
          </a-button>
        </a-popconfirm>
      </div>
      <div class="team-toolbar__add">
        <a-input
          v-model:value="formData.userId"
          size="small"
          class="toolbar-input"
          placeholder="用户 ID"
          allow-clear
          @press-enter="handleSubmit"
        />
        <a-select
          v-model:value="formData.spaceRole"
          size="small"
          class="toolbar-role"
          placeholder="角色"
          :options="SPACE_ROLE_OPTIONS"
        />
        <a-button type="primary" size="small" @click="handleSubmit">
          <template #icon><UserAddOutlined /></template>
          添加成员
        </a-button>
      </div>
    </div>

    <!-- 成员列表 -->
    <div class="table-panel panel">
      <a-table :columns="columns" :data-source="dataList" row-key="id">
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'userInfo'">
            <div class="member">
              <a-avatar
                :src="record.user?.userAvatar || undefined"
                :size="42"
                class="member__avatar"
              >
                <template #icon><UserOutlined /></template>
              </a-avatar>
              <div class="member__meta">
                <span class="member__name">
                  {{ record.user?.userName || record.user?.userAccount || '未命名成员' }}
                  <em v-if="isCreator(record)" class="member__creator">创建者</em>
                </span>
                <span class="member__id tnum">ID · {{ record.user?.id ?? record.userId ?? '—' }}</span>
              </div>
            </div>
          </template>
          <template v-else-if="column.dataIndex === 'spaceRole'">
            <a-select
              v-if="canManage && !isCreator(record)"
              v-model:value="record.spaceRole"
              :options="SPACE_ROLE_OPTIONS"
              :title="SPACE_ROLE_DESCRIPTION_MAP[record.spaceRole || '']"
              class="role-select"
              @change="(value: any) => editSpaceRole(value, record)"
            />
            <span v-else class="chip chip--ghost">
              {{ SPACE_ROLE_MAP[record.spaceRole || ''] || '成员' }}
            </span>
          </template>
          <template v-else-if="column.dataIndex === 'createTime'">
            <span class="time tnum">{{ dayjs(record.createTime).format('YYYY-MM-DD HH:mm:ss') }}</span>
          </template>
          <template v-else-if="column.key === 'action'">
            <a-button
              v-if="canManage && !isCreator(record)"
              size="small"
              danger
              @click="doDelete(record.id)"
            >
              删除
            </a-button>
          </template>
        </template>
      </a-table>
    </div>
  </div>
</template>

<script lang="ts" setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import {
  AppstoreOutlined,
  CopyOutlined,
  LinkOutlined,
  ReloadOutlined,
  TeamOutlined,
  UserAddOutlined,
  UserOutlined,
} from '@ant-design/icons-vue'
import {
  SPACE_PERMISSION_ENUM,
  SPACE_ROLE_DESCRIPTION_MAP,
  SPACE_ROLE_MAP,
  SPACE_ROLE_OPTIONS,
  SPACE_TYPE_ENUM,
} from '../../constants/space.ts'
import {
  addSpaceUserUsingPost,
  deleteSpaceUserUsingPost,
  editSpaceUserUsingPost,
  getSpaceInviteCodeUsingPost,
  listMyTeamSpaceUsingPost,
  listSpaceUserUsingPost,
  resetSpaceInviteCodeUsingPost,
} from '@/api/spaceUserController.ts'
import { getSpaceVoByIdUsingGet } from '@/api/spaceController.ts'
import dayjs from 'dayjs'

interface Props {
  id: string
}

const props = defineProps<Props>()

const router = useRouter()

const columns = [
  {
    title: '用户',
    dataIndex: 'userInfo',
  },
  {
    title: '角色',
    dataIndex: 'spaceRole',
    width: 170,
  },
  {
    title: '创建时间',
    dataIndex: 'createTime',
    width: 190,
  },
  {
    title: '操作',
    key: 'action',
    width: 120,
  },
]

// 定义数据
const dataList = ref<API.SpaceUserVO[]>([])

// 获取数据
const fetchData = async () => {
  const spaceId = props.id
  if (!spaceId) {
    return
  }
  const res = await listSpaceUserUsingPost({
    spaceId,
  })
  if (res.data.code === 0 && res.data.data) {
    dataList.value = res.data.data ?? []
  } else {
    message.error('获取数据失败，' + res.data.message)
  }
}

// 空间信息与邀请码
const spaceInfo = ref<API.SpaceVO>()
const inviteCode = ref('')
const inviteCodeLoading = ref(false)
const isTeamSpace = computed(() => spaceInfo.value?.spaceType === SPACE_TYPE_ENUM.TEAM)
const canManage = computed(() =>
  (spaceInfo.value?.permissionList ?? []).includes(SPACE_PERMISSION_ENUM.SPACE_USER_MANAGE),
)
const myRole = ref('')
const myRoleDescription = computed(
  () => (myRole.value && SPACE_ROLE_DESCRIPTION_MAP[myRole.value]) || '',
)

const fetchMyRole = async () => {
  try {
    const res = await listMyTeamSpaceUsingPost()
    if (res.data.code === 0 && res.data.data) {
      const mine = (res.data.data ?? []).find(
        (item) => String(item.spaceId) === String(props.id),
      )
      myRole.value = mine?.spaceRole ?? ''
    }
  } catch {
    // 获取自己在团队中的角色失败时不影响成员列表展示
  }
}

const fetchInviteCode = async () => {
  inviteCodeLoading.value = true
  try {
    const res = await getSpaceInviteCodeUsingPost({ spaceId: props.id })
    if (res.data.code === 0 && res.data.data) {
      inviteCode.value = res.data.data
    } else {
      message.error('获取邀请码失败，' + res.data.message)
    }
  } catch (e: any) {
    message.error('获取邀请码失败：' + (e?.message ?? '网络异常'))
  } finally {
    inviteCodeLoading.value = false
  }
}

const fetchSpaceInfo = async () => {
  if (!props.id) {
    return
  }
  try {
    const res = await getSpaceVoByIdUsingGet({ id: props.id })
    if (res.data.code === 0 && res.data.data) {
      spaceInfo.value = res.data.data
      if (
        spaceInfo.value.spaceType === SPACE_TYPE_ENUM.TEAM &&
        (spaceInfo.value.permissionList ?? []).includes(SPACE_PERMISSION_ENUM.SPACE_USER_MANAGE)
      ) {
        await fetchInviteCode()
      }
    }
  } catch {
    // 空间信息获取失败时不影响成员列表的已有提示
  }
}

const copyInviteCode = async () => {
  if (!inviteCode.value) {
    return
  }
  try {
    await navigator.clipboard.writeText(inviteCode.value)
    message.success('邀请码已复制')
  } catch {
    message.info('复制失败，请手动复制：' + inviteCode.value)
  }
}

const handleResetInviteCode = async () => {
  inviteCodeLoading.value = true
  try {
    const res = await resetSpaceInviteCodeUsingPost({ spaceId: props.id })
    if (res.data.code === 0 && res.data.data) {
      inviteCode.value = res.data.data
      message.success('邀请码已重置，旧邀请码已失效')
    } else {
      message.error('重置失败，' + res.data.message)
    }
  } catch (e: any) {
    message.error('重置失败：' + (e?.message ?? '网络异常'))
  } finally {
    inviteCodeLoading.value = false
  }
}

// 页面加载时获取数据，请求一次
onMounted(() => {
  fetchSpaceInfo()
  fetchMyRole()
  fetchData()
})

// 添加成员表单
const formData = reactive<API.SpaceUserAddRequest>({ spaceRole: 'viewer' })

// 是否为团队创建者（创建者不可被修改角色或移除）
const isCreator = (record: API.SpaceUserVO) =>
  spaceInfo.value?.userId !== undefined &&
  spaceInfo.value?.userId !== null &&
  String(record.userId) === String(spaceInfo.value.userId)

// 创建成员
const handleSubmit = async () => {
  const spaceId = props.id
  if (!spaceId) {
    return
  }
  if (!formData.userId) {
    message.warning('请输入用户 ID')
    return
  }
  const res = await addSpaceUserUsingPost({
    spaceId,
    ...formData,
    userId: formData.userId || undefined,
  })
  if (res.data.code === 0) {
    message.success('添加成功')
    formData.userId = undefined
    formData.spaceRole = 'viewer'
    // 刷新数据
    fetchData()
  } else {
    message.error('添加失败，' + res.data.message)
  }
}

// 编辑成员角色
const editSpaceRole = async (value: any, record: API.SpaceUserVO) => {
  const res = await editSpaceUserUsingPost({
    id: record.id,
    spaceRole: value,
  })
  if (res.data.code === 0) {
    message.success('修改成功')
  } else {
    message.error('修改失败，' + res.data.message)
  }
}

// 删除数据
const doDelete = async (id: string | number) => {
  if (!id) {
    return
  }
  const res = await deleteSpaceUserUsingPost({ id })
  if (res.data.code === 0) {
    message.success('删除成功')
    // 刷新数据
    fetchData()
  } else {
    message.error('删除失败')
  }
}
</script>

<style scoped>
/* ============================================================
 * 添加成员区
 * ============================================================ */
.invite-panel {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  padding: 16px 18px;
  margin-bottom: var(--gap-3);
}

.invite-panel__copy {
  flex: 1 1 320px;
  min-width: 0;
}

.invite-panel__label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 700;
  color: var(--ink-1);
}

.invite-panel__desc {
  margin: 6px 0 0;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--ink-3);
}

.invite-panel__code {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.invite-code {
  padding: 6px 14px;
  border-radius: var(--r-s);
  background: rgba(52, 125, 112, 0.1);
  border: 1px dashed rgba(52, 125, 112, 0.35);
  font-size: 16px;
  font-weight: 700;
  letter-spacing: 0.14em;
  color: var(--brand-ink);
}

.console {
  padding: 16px 18px;
  margin-bottom: var(--gap-3);
}

.console__form {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px 16px;
}

.console__form :deep(.ant-form-item) {
  margin: 0;
}

.console__form :deep(.ant-form-item-label) {
  padding-inline-end: 8px;
}

.console__form :deep(.ant-form-item-label > label) {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink-3);
}

.console__form :deep(.ant-form-item.console__actions) {
  margin-left: auto;
}

.fld {
  width: 220px;
}

/* ============================================================
 * 表格
 * ============================================================ */
.table-panel {
  padding: 0;
  overflow: hidden;
  border-radius: var(--r-l);
}

.table-panel :deep(.ant-table) {
  border-radius: var(--r-l);
}

.table-panel :deep(.ant-table-thead > tr > th) {
  padding: 13px 16px;
  background: rgba(52, 125, 112, 0.08);
}

.table-panel :deep(.ant-table-tbody > tr > td) {
  padding: 13px 16px;
}

.table-panel :deep(.ant-table-thead > tr > th:first-child),
.table-panel :deep(.ant-table-tbody > tr > td:first-child) {
  padding-inline-start: 20px;
}

.table-panel :deep(.ant-table-thead > tr > th:last-child),
.table-panel :deep(.ant-table-tbody > tr > td:last-child) {
  padding-inline-end: 20px;
}

.table-panel :deep(.ant-table-pagination.ant-pagination) {
  margin: 14px 20px 16px !important;
}

/* ============================================================
 * 单元格
 * ============================================================ */
.member {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.member__avatar {
  flex: none;
  border: 2px solid rgba(255, 255, 255, 0.95);
  background: var(--grad-brand-soft);
  color: var(--brand-1);
  box-shadow: 0 6px 16px -8px rgba(28, 26, 80, 0.45);
}

.member__meta {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.45;
}

.member__name {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13.5px;
  font-weight: 700;
  color: var(--ink-1);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.member__creator {
  flex: none;
  padding: 1px 7px;
  border-radius: var(--r-pill);
  background: rgba(139, 195, 180, 0.18);
  color: var(--brand-ink);
  font-size: 10.5px;
  font-style: normal;
  font-weight: 700;
}

.member__id {
  font-size: 11px;
  color: var(--ink-4);
  letter-spacing: 0.02em;
}

.role-select {
  width: 132px;
}

.time {
  font-family: var(--font-mono);
  font-size: 12px;
  color: var(--ink-3);
  white-space: nowrap;
}

@media (max-width: 760px) {
  .fld {
    width: 100%;
  }

  .console__form {
    gap: 10px;
    flex-direction: column;
    align-items: stretch;
  }

  .console__form :deep(.ant-form-item),
  .console__form :deep(.ant-form-item.console__actions) {
    margin-left: 0;
    width: 100%;
  }
}

/* ============================================================
 * 紧凑顶部：团队标题 + 邀请码/添加成员工具条
 * ============================================================ */
.team-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px 16px;
  flex-wrap: wrap;
  margin-bottom: 10px;
}

.team-head__left {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  flex: 1;
}

.team-head__icon {
  flex: none;
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: var(--r-s);
  background: var(--grad-brand-soft);
  color: var(--brand-1);
  font-size: 16px;
}

.team-head__meta {
  min-width: 0;
}

.team-head__title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.team-head__title {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
  line-height: 1.3;
  color: var(--ink-1);
  word-break: break-word;
}

.team-head__desc {
  margin: 3px 0 0;
  font-size: 12px;
  line-height: 1.5;
  color: var(--ink-3);
}

.team-head__actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: none;
}

.team-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px 18px;
  flex-wrap: wrap;
  padding: 10px 14px;
  margin-bottom: 10px;
}

.team-toolbar__invite,
.team-toolbar__add {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.team-toolbar__label {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  font-weight: 700;
  color: var(--ink-2);
  white-space: nowrap;
}

.team-toolbar .invite-code {
  padding: 3px 10px;
  font-size: 13px;
  letter-spacing: 0.1em;
}

.toolbar-input {
  width: 140px;
}

.toolbar-role {
  width: 104px;
}
</style>
