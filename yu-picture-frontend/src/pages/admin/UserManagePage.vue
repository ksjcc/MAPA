<template>
  <div id="userManagePage" class="page">
    <PageHeader
      eyebrow="后台管理"
      title="用户管理"
      subtitle="全平台账号与角色一览：按账号、用户名快速定位用户，及时清理违规账号。"
    >
      <template #actions>
        <span class="chip chip--ghost tnum">共 {{ total }} 位用户</span>
        <a-button type="primary" ghost @click="fetchData">
          <template #icon><ReloadOutlined /></template>
          刷新列表
        </a-button>
      </template>
    </PageHeader>

    <!-- 搜索区 -->
    <div class="console panel">
      <a-form layout="inline" :model="searchParams" class="console__form" @finish="doSearch">
        <a-form-item label="账号">
          <a-input
            v-model:value="searchParams.userAccount"
            class="fld"
            placeholder="输入账号"
            allow-clear
          />
        </a-form-item>
        <a-form-item label="用户名">
          <a-input
            v-model:value="searchParams.userName"
            class="fld"
            placeholder="输入用户名"
            allow-clear
          />
        </a-form-item>
        <a-form-item class="console__actions">
          <a-button type="primary" html-type="submit">
            <template #icon><SearchOutlined /></template>
            搜索
          </a-button>
        </a-form-item>
      </a-form>
    </div>

    <!-- 用户列表 -->
    <div class="table-panel panel">
      <a-table
        :columns="columns"
        :data-source="dataList"
        :pagination="pagination"
        row-key="id"
        @change="doTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'id'">
            <span class="mono-id tnum">#{{ record.id }}</span>
          </template>
          <template v-else-if="column.dataIndex === 'userAccount'">
            <span class="account">{{ record.userAccount }}</span>
          </template>
          <template v-else-if="column.dataIndex === 'userName'">
            <span class="name">{{ record.userName || '未命名' }}</span>
          </template>
          <template v-else-if="column.dataIndex === 'userAvatar'">
            <a-avatar :src="record.userAvatar || undefined" :size="40" class="user-avatar">
              <template #icon><UserOutlined /></template>
            </a-avatar>
          </template>
          <template v-else-if="column.dataIndex === 'userProfile'">
            <span class="note-text">{{ record.userProfile || '这位用户还没有填写简介' }}</span>
          </template>
          <template v-else-if="column.dataIndex === 'userRole'">
            <span class="chip" :class="record.userRole === 'admin' ? 'chip--grad' : 'chip--ghost'">
              {{ record.userRole === 'admin' ? '管理员' : '普通用户' }}
            </span>
          </template>
          <template v-else-if="column.dataIndex === 'createTime'">
            <span class="time tnum">{{ dayjs(record.createTime).format('YYYY-MM-DD HH:mm:ss') }}</span>
          </template>
          <template v-else-if="column.key === 'action'">
            <a-button size="small" danger @click="doDelete(record.id)">删除</a-button>
          </template>
        </template>
      </a-table>
    </div>
  </div>
</template>

<script lang="ts" setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { deleteUserUsingPost, listUserVoByPageUsingPost } from '@/api/userController.ts'
import { message } from 'ant-design-vue'
import dayjs from 'dayjs'
import { ReloadOutlined, SearchOutlined, UserOutlined } from '@ant-design/icons-vue'
import PageHeader from '@/components/ui/PageHeader.vue'

const columns = [
  {
    title: 'ID',
    dataIndex: 'id',
    width: 88,
  },
  {
    title: '账号',
    dataIndex: 'userAccount',
    width: 150,
  },
  {
    title: '用户名',
    dataIndex: 'userName',
    width: 140,
  },
  {
    title: '头像',
    dataIndex: 'userAvatar',
    width: 80,
  },
  {
    title: '简介',
    dataIndex: 'userProfile',
  },
  {
    title: '用户角色',
    dataIndex: 'userRole',
    width: 120,
  },
  {
    title: '创建时间',
    dataIndex: 'createTime',
    width: 175,
  },
  {
    title: '操作',
    key: 'action',
    width: 110,
  },
]

// 定义数据
const dataList = ref<API.UserVO[]>([])
const total = ref(0)

// 搜索条件
const searchParams = reactive<API.UserQueryRequest>({
  current: 1,
  pageSize: 10,
  sortField: 'createTime',
  sortOrder: 'ascend',
})

// 获取数据
const fetchData = async () => {
  const res = await listUserVoByPageUsingPost({
    ...searchParams,
  })
  if (res.data.code === 0 && res.data.data) {
    dataList.value = res.data.data.records ?? []
    total.value = res.data.data.total ?? 0
  } else {
    message.error('获取数据失败，' + res.data.message)
  }
}

// 页面加载时获取数据，请求一次
onMounted(() => {
  fetchData()
})

// 分页参数
const pagination = computed(() => {
  return {
    current: searchParams.current,
    pageSize: searchParams.pageSize,
    total: total.value,
    showSizeChanger: true,
    showTotal: (total: number) => `共 ${total} 条`,
  }
})

// 表格变化之后，重新获取数据
const doTableChange = (page: any) => {
  searchParams.current = page.current
  searchParams.pageSize = page.pageSize
  fetchData()
}

// 搜索数据
const doSearch = () => {
  // 重置页码
  searchParams.current = 1
  fetchData()
}

// 删除数据
const doDelete = async (id: string) => {
  if (!id) {
    return
  }
  const res = await deleteUserUsingPost({ id })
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
 * 搜索区
 * ============================================================ */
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
  width: 190px;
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
.user-avatar {
  border: 2px solid rgba(255, 255, 255, 0.95);
  background: var(--grad-brand-soft);
  color: var(--brand-1);
  box-shadow: 0 6px 16px -8px rgba(28, 26, 80, 0.45);
}

.mono-id {
  font-family: var(--font-mono);
  font-size: 12px;
  color: var(--ink-4);
}

.account {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--ink-1);
  letter-spacing: -0.01em;
}

.name {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink-2);
}

.note-text {
  display: block;
  max-width: 260px;
  font-size: 12.5px;
  line-height: 1.5;
  color: var(--ink-3);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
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
</style>
