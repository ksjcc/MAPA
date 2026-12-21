<template>
  <div id="spaceManagePage" class="page">
    <PageHeader
      eyebrow="后台管理"
      title="空间管理"
      subtitle="查看全平台空间的等级、类别与容量占用；按名称、级别、类别或用户快速筛选。"
    >
      <template #actions>
        <a-button type="primary" @click="router.push('/add_space')">
          <template #icon><PlusOutlined /></template>
          创建空间
        </a-button>
        <a-button type="primary" ghost @click="router.push('/space_analyze?queryPublic=1')">
          <template #icon><PieChartOutlined /></template>
          分析公共图库
        </a-button>
        <a-button type="primary" ghost @click="router.push('/space_analyze?queryAll=1')">
          <template #icon><BarChartOutlined /></template>
          分析全部空间
        </a-button>
      </template>
    </PageHeader>

    <!-- 搜索区 -->
    <div class="console panel">
      <a-form layout="inline" :model="searchParams" class="console__form" @finish="doSearch">
        <a-form-item label="空间名称">
          <a-input
            v-model:value="searchParams.spaceName"
            class="fld"
            placeholder="请输入空间名称"
            allow-clear
          />
        </a-form-item>
        <a-form-item name="spaceLevel" label="空间级别">
          <a-select
            v-model:value="searchParams.spaceLevel"
            class="fld"
            placeholder="请选择空间级别"
            :options="SPACE_LEVEL_OPTIONS"
            allow-clear
          />
        </a-form-item>
        <a-form-item label="空间类别" name="spaceType">
          <a-select
            v-model:value="searchParams.spaceType"
            class="fld"
            :options="SPACE_TYPE_OPTIONS"
            placeholder="请输入空间类别"
            allow-clear
          />
        </a-form-item>
        <a-form-item label="用户 id">
          <a-input
            v-model:value="searchParams.userId"
            class="fld"
            placeholder="请输入用户 id"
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

    <!-- 空间列表 -->
    <div class="table-panel panel">
      <a-table
        :columns="columns"
        :data-source="dataList"
        :pagination="pagination"
        row-key="id"
        :scroll="{ x: 1340 }"
        @change="doTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'id'">
            <span class="mono-id tnum">#{{ record.id }}</span>
          </template>
          <template v-else-if="column.dataIndex === 'spaceName'">
            <span class="space-name">{{ record.spaceName || '未命名空间' }}</span>
          </template>
          <template v-else-if="column.dataIndex === 'spaceLevel'">
            <span class="chip" :class="levelChipClass(record.spaceLevel)">
              {{ SPACE_LEVEL_MAP[record.spaceLevel] || '普通版' }}
            </span>
          </template>
          <template v-else-if="column.dataIndex === 'spaceType'">
            <span class="chip" :class="typeChipClass(record.spaceType)">
              {{ SPACE_TYPE_MAP[record.spaceType] || '私有空间' }}
            </span>
          </template>
          <template v-else-if="column.dataIndex === 'spaceUseInfo'">
            <div class="usage">
              <div class="usage__item">
                <div class="usage__head">
                  <span class="usage__label">大小</span>
                  <span class="usage__value tnum">
                    {{ formatSize(record.totalSize) }} / {{ formatSize(record.maxSize) }}
                  </span>
                </div>
                <a-progress
                  :percent="usagePercent(record.totalSize, record.maxSize)"
                  size="small"
                  stroke-color="#347d70"
                  :show-info="false"
                />
              </div>
              <div class="usage__item">
                <div class="usage__head">
                  <span class="usage__label">数量</span>
                  <span class="usage__value tnum">
                    {{ record.totalCount }} / {{ record.maxCount }}
                  </span>
                </div>
                <a-progress
                  :percent="usagePercent(record.totalCount, record.maxCount)"
                  size="small"
                  stroke-color="#8ab8a6"
                  :show-info="false"
                />
              </div>
            </div>
          </template>
          <template v-else-if="column.dataIndex === 'userId'">
            <span class="mono-id tnum">{{ record.userId }}</span>
          </template>
          <template v-else-if="column.dataIndex === 'createTime'">
            <span class="time tnum">{{ dayjs(record.createTime).format('YYYY-MM-DD HH:mm:ss') }}</span>
          </template>
          <template v-else-if="column.dataIndex === 'editTime'">
            <span class="time tnum">{{ dayjs(record.editTime).format('YYYY-MM-DD HH:mm:ss') }}</span>
          </template>
          <template v-else-if="column.key === 'action'">
            <div class="row-actions">
              <a-button
                size="small"
                type="text"
                :href="`/space_analyze?spaceId=${record.id}`"
                target="_blank"
              >
                分析
              </a-button>
              <a-button size="small" type="text" :href="`/add_space?id=${record.id}`" target="_blank">
                编辑
              </a-button>
              <a-button size="small" type="text" danger @click="doDelete(record.id)">删除</a-button>
            </div>
          </template>
        </template>
      </a-table>
    </div>
  </div>
</template>

<script lang="ts" setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { deleteSpaceUsingPost, listSpaceByPageUsingPost } from '@/api/spaceController.ts'
import { message } from 'ant-design-vue'
import dayjs from 'dayjs'
import {
  BarChartOutlined,
  PieChartOutlined,
  PlusOutlined,
  SearchOutlined,
} from '@ant-design/icons-vue'
import {
  SPACE_LEVEL_ENUM,
  SPACE_LEVEL_MAP,
  SPACE_LEVEL_OPTIONS,
  SPACE_TYPE_ENUM,
  SPACE_TYPE_MAP,
  SPACE_TYPE_OPTIONS,
} from '../../constants/space.ts'
import { formatSize } from '../../utils'
import PageHeader from '@/components/ui/PageHeader.vue'

const router = useRouter()

const columns = [
  {
    title: 'ID',
    dataIndex: 'id',
    width: 86,
  },
  {
    title: '空间名称',
    dataIndex: 'spaceName',
    width: 190,
  },
  {
    title: '空间级别',
    dataIndex: 'spaceLevel',
    width: 110,
  },
  {
    title: '空间类别',
    dataIndex: 'spaceType',
    width: 110,
  },
  {
    title: '使用情况',
    dataIndex: 'spaceUseInfo',
    width: 230,
  },
  {
    title: '用户 id',
    dataIndex: 'userId',
    width: 90,
  },
  {
    title: '创建时间',
    dataIndex: 'createTime',
    width: 172,
  },
  {
    title: '编辑时间',
    dataIndex: 'editTime',
    width: 172,
  },
  {
    title: '操作',
    key: 'action',
    width: 180,
  },
]

// 空间级别 → 药丸标签配色
const levelChipClass = (spaceLevel?: number): string => {
  if (spaceLevel === SPACE_LEVEL_ENUM.FLAGSHIP) {
    return 'chip chip--grad'
  }
  if (spaceLevel === SPACE_LEVEL_ENUM.PROFESSIONAL) {
    return 'chip'
  }
  return 'chip chip--ghost'
}

// 空间类别 → 药丸标签配色
const typeChipClass = (spaceType?: number): string => {
  return spaceType === SPACE_TYPE_ENUM.TEAM ? 'chip chip--violet' : 'chip chip--ghost'
}

// 用量百分比（0 ~ 100）
const usagePercent = (used?: number, max?: number): number => {
  if (!max || max <= 0) {
    return 0
  }
  const percent = ((used ?? 0) / max) * 100
  return Math.min(100, Math.max(0, Math.round(percent * 10) / 10))
}

// 定义数据
const dataList = ref<API.Space[]>([])
const total = ref(0)

// 搜索条件
const searchParams = reactive<API.SpaceQueryRequest>({
  current: 1,
  pageSize: 10,
  sortField: 'createTime',
  sortOrder: 'descend',
})

// 获取数据
const fetchData = async () => {
  const res = await listSpaceByPageUsingPost({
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
  const res = await deleteSpaceUsingPost({ id })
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
  width: 180px;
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
  background: rgba(216, 201, 154, 0.2);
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
.mono-id {
  font-family: var(--font-mono);
  font-size: 12px;
  color: var(--ink-4);
}

.space-name {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--ink-1);
  letter-spacing: -0.01em;
}

.time {
  font-family: var(--font-mono);
  font-size: 12px;
  color: var(--ink-3);
  white-space: nowrap;
}

/* 用量：已用 / 总量 + 细进度条 */
.usage {
  display: grid;
  gap: 8px;
  width: 196px;
}

.usage__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 2px;
}

.usage__label {
  font-size: 11px;
  font-weight: 600;
  color: var(--ink-4);
}

.usage__value {
  font-size: 12px;
  font-weight: 650;
  color: var(--ink-2);
  white-space: nowrap;
}

.usage__item :deep(.ant-progress) {
  margin: 0;
  line-height: 1;
}

.usage__item :deep(.ant-progress-inner) {
  background: rgba(19, 26, 66, 0.08);
}

.row-actions {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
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
