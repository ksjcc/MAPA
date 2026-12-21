<template>
  <div id="pictureManagePage" class="page">
    <PageHeader
      eyebrow="后台管理"
      title="图片管理"
      subtitle="审核、编辑与清理全平台图片：逐条查看图片信息与审核记录，一键通过或拒绝。"
    >
      <template #actions>
        <a-button @click="router.push('/search?mode=keyword')">
          <template #icon><SearchOutlined /></template>
          智能搜索
        </a-button>
        <a-button type="primary" @click="router.push('/add_picture')">
          <template #icon><PlusOutlined /></template>
          创建图片
        </a-button>
      </template>
    </PageHeader>

    <!-- 搜索区 -->
    <div class="console panel">
      <a-form layout="inline" :model="searchParams" class="console__form" @finish="doSearch">
        <a-form-item label="关键词">
          <a-input
            v-model:value="searchParams.searchText"
            class="fld"
            placeholder="从名称和简介搜索"
            allow-clear
          />
        </a-form-item>
        <a-form-item label="标签">
          <a-select
            v-model:value="searchParams.tags"
            class="fld"
            mode="tags"
            placeholder="请输入标签"
            allow-clear
          />
        </a-form-item>
        <a-form-item name="reviewStatus" label="审核状态">
          <a-select
            v-model:value="searchParams.reviewStatus"
            class="fld"
            placeholder="请选择审核状态"
            :options="PIC_REVIEW_STATUS_OPTIONS"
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

    <!-- 图片列表 -->
    <div class="table-panel panel">
      <a-table
        :columns="columns"
        :data-source="dataList"
        :pagination="pagination"
        row-key="id"
        :scroll="{ x: 1580 }"
        @change="doTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'id'">
            <span class="mono-id tnum">#{{ record.id }}</span>
          </template>
          <template v-else-if="column.dataIndex === 'url'">
            <div class="thumb">
              <a-image v-if="record.url" :src="record.url" />
              <span v-else class="thumb__empty"><PictureOutlined /></span>
            </div>
          </template>
          <template v-else-if="column.dataIndex === 'name'">
            <span class="pic-name">{{ record.name || '未命名图片' }}</span>
          </template>
          <template v-else-if="column.dataIndex === 'introduction'">
            <div class="note">
              <span class="note__label">简介</span>
              <span class="note__text">{{ record.introduction || '暂无简介' }}</span>
            </div>
          </template>
          <template v-else-if="column.dataIndex === 'tags'">
            <div v-if="parseTagList(record.tags).length" class="tags">
              <span v-for="tag in parseTagList(record.tags)" :key="tag" class="chip chip--ghost">
                {{ tag }}
              </span>
            </div>
            <span v-else class="empty-dash">—</span>
          </template>
          <template v-else-if="column.dataIndex === 'picInfo'">
            <dl class="meta">
              <div class="meta__row">
                <dt>格式</dt>
                <dd>{{ record.picFormat || '—' }}</dd>
              </div>
              <div class="meta__row">
                <dt>尺寸</dt>
                <dd>{{ record.picWidth }} × {{ record.picHeight }}</dd>
              </div>
              <div class="meta__row">
                <dt>比例</dt>
                <dd>{{ record.picScale || '—' }}</dd>
              </div>
              <div class="meta__row">
                <dt>大小</dt>
                <dd>{{ (record.picSize / 1024).toFixed(2) }} KB</dd>
              </div>
            </dl>
          </template>
          <template v-else-if="column.dataIndex === 'owner'">
            <div class="owner">
              <span class="mono-id tnum">用户 {{ record.userId ?? '—' }}</span>
              <span class="mono-id tnum">{{ record.spaceId ? `空间 ${record.spaceId}` : '公共图库' }}</span>
            </div>
          </template>
          <template v-else-if="column.dataIndex === 'reviewMessage'">
            <div class="review">
              <span class="chip" :class="reviewChipClass(record.reviewStatus)">
                {{ PIC_REVIEW_STATUS_MAP[record.reviewStatus] ?? '待审核' }}
              </span>
              <dl class="meta">
                <div class="meta__row">
                  <dt>审核信息</dt>
                  <dd>{{ record.reviewMessage || '—' }}</dd>
                </div>
                <div class="meta__row">
                  <dt>审核人</dt>
                  <dd>{{ record.reviewerId ?? '—' }}</dd>
                </div>
                <div v-if="record.reviewTime" class="meta__row">
                  <dt>审核时间</dt>
                  <dd>{{ dayjs(record.reviewTime).format('YYYY-MM-DD HH:mm:ss') }}</dd>
                </div>
              </dl>
            </div>
          </template>
          <template v-else-if="column.dataIndex === 'createTime'">
            <span class="time tnum">{{ dayjs(record.createTime).format('YYYY-MM-DD HH:mm:ss') }}</span>
          </template>
          <template v-else-if="column.key === 'action'">
            <div class="row-actions">
              <a-button
                v-if="record.reviewStatus !== PIC_REVIEW_STATUS_ENUM.PASS"
                type="primary"
                size="small"
                @click="handleReview(record, PIC_REVIEW_STATUS_ENUM.PASS)"
              >
                通过
              </a-button>
              <a-button
                v-if="record.reviewStatus !== PIC_REVIEW_STATUS_ENUM.REJECT"
                danger
                size="small"
                @click="handleReview(record, PIC_REVIEW_STATUS_ENUM.REJECT)"
              >
                拒绝
              </a-button>
              <a-button
                size="small"
                type="primary"
                ghost
                :href="`/add_picture?id=${record.id}`"
                target="_blank"
              >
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
import {
  deletePictureUsingPost,
  doPictureReviewUsingPost,
  listPictureByPageUsingPost,
} from '@/api/pictureController.ts'
import { message } from 'ant-design-vue'
import {
  PIC_REVIEW_STATUS_ENUM,
  PIC_REVIEW_STATUS_MAP,
  PIC_REVIEW_STATUS_OPTIONS,
} from '../../constants/picture.ts'
import dayjs from 'dayjs'
import {
  PictureOutlined,
  PlusOutlined,
  SearchOutlined,
} from '@ant-design/icons-vue'
import PageHeader from '@/components/ui/PageHeader.vue'

const router = useRouter()

const columns = [
  {
    title: 'ID',
    dataIndex: 'id',
    width: 74,
  },
  {
    title: '图片',
    dataIndex: 'url',
    width: 120,
  },
  {
    title: '名称',
    dataIndex: 'name',
    width: 150,
  },
  {
    title: '简介',
    dataIndex: 'introduction',
    width: 160,
  },
  {
    title: '标签',
    dataIndex: 'tags',
    width: 140,
  },
  {
    title: '图片信息',
    dataIndex: 'picInfo',
    width: 168,
  },
  {
    title: '归属',
    dataIndex: 'owner',
    width: 120,
  },
  {
    title: '审核信息',
    dataIndex: 'reviewMessage',
    width: 200,
  },
  {
    title: '创建时间',
    dataIndex: 'createTime',
    width: 158,
  },
  {
    title: '操作',
    key: 'action',
    width: 214,
    fixed: 'right',
  },
]

// 解析标签 JSON，异常时降级为空数组
const parseTagList = (tags?: string): string[] => {
  try {
    const parsed = JSON.parse(tags || '[]')
    return Array.isArray(parsed) ? (parsed as string[]) : []
  } catch (e) {
    return []
  }
}

// 审核状态 → 药丸标签配色
const reviewChipClass = (reviewStatus?: number): string => {
  if (reviewStatus === PIC_REVIEW_STATUS_ENUM.PASS) {
    return 'chip chip--grad'
  }
  if (reviewStatus === PIC_REVIEW_STATUS_ENUM.REJECT) {
    return 'chip chip--danger'
  }
  return 'chip chip--ghost'
}

// 定义数据
const dataList = ref<API.Picture[]>([])
const total = ref(0)

// 搜索条件
const searchParams = reactive<API.PictureQueryRequest>({
  current: 1,
  pageSize: 10,
  sortField: 'createTime',
  sortOrder: 'descend',
})

// 获取数据
const fetchData = async () => {
  const res = await listPictureByPageUsingPost({
    ...searchParams,
    nullSpaceId: true,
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
  const res = await deletePictureUsingPost({ id })
  if (res.data.code === 0) {
    message.success('删除成功')
    // 刷新数据
    fetchData()
  } else {
    message.error('删除失败')
  }
}

// 审核图片
const handleReview = async (record: API.Picture, reviewStatus: number) => {
  const reviewMessage =
    reviewStatus === PIC_REVIEW_STATUS_ENUM.PASS ? '管理员操作通过' : '管理员操作拒绝'
  const res = await doPictureReviewUsingPost({
    id: record.id,
    reviewStatus,
    reviewMessage,
  })
  if (res.data.code === 0) {
    message.success('审核操作成功')
    // 重新获取列表数据
    fetchData()
  } else {
    message.error('审核操作失败，' + res.data.message)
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
  background: rgba(216, 201, 154, 0.2);
}

.table-panel :deep(.ant-table-tbody > tr > td) {
  padding: 12px 16px;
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

/* 宽表横向滚动时，空数据提示停在可视区左侧，避免跑到屏幕外 */
.table-panel :deep(.ant-table-placeholder) {
  text-align: left;
}

.table-panel :deep(.ant-table-placeholder .ant-empty) {
  margin-inline: 0;
  text-align: left;
}

/* ============================================================
 * 单元格
 * ============================================================ */
.mono-id {
  font-family: var(--font-mono);
  font-size: 12px;
  color: var(--ink-4);
}

.owner {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.pic-name {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--ink-1);
  letter-spacing: -0.01em;
}

/* 缩略图 96 × 64 · 圆角 10px · hover 轻微放大 */
.thumb {
  width: 96px;
  height: 64px;
  border-radius: 2px;
  overflow: hidden;
  background: rgba(19, 26, 66, 0.05);
  border: 1px solid var(--line);
  box-shadow: var(--shadow-xs);
  transition: box-shadow var(--dur-2) var(--ease), border-color var(--dur-2) var(--ease);
}

.thumb:hover {
  border-color: rgba(52, 125, 112, 0.38);
  box-shadow: var(--shadow-s);
}

.thumb :deep(.ant-image) {
  display: block;
  width: 100%;
  height: 100%;
}

.thumb :deep(.ant-image-img) {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform var(--dur-2) var(--ease);
}

.thumb:hover :deep(.ant-image-img) {
  transform: scale(1.06);
}

.thumb :deep(.ant-image-mask) {
  border-radius: 2px;
}

.thumb__empty {
  display: grid;
  place-items: center;
  width: 100%;
  height: 100%;
  color: var(--ink-4);
  font-size: 20px;
}

/* 简介：一行标注 + 小字 */
.note {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
  max-width: 148px;
}

.note__label {
  font-size: 11px;
  font-weight: 600;
  color: var(--ink-4);
  letter-spacing: 0.02em;
}

.note__text {
  font-size: 13px;
  color: var(--ink-1);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 标签 */
.tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.tags .chip {
  padding: 1px 9px;
  font-size: 11px;
  font-weight: 600;
}

.empty-dash {
  color: var(--ink-4);
  font-size: 13px;
}

/* 两列小字：label 灰色 11px + value 深色 13px */
.meta {
  margin: 0;
  display: grid;
  gap: 3px;
  min-width: 0;
}

.meta__row {
  display: flex;
  align-items: baseline;
  gap: 8px;
  min-width: 0;
}

.meta__row dt {
  flex: none;
  width: 48px;
  font-size: 11px;
  font-weight: 600;
  color: var(--ink-4);
  letter-spacing: 0.02em;
}

.meta__row dd {
  margin: 0;
  min-width: 0;
  font-size: 13px;
  color: var(--ink-1);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.review {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
  max-width: 208px;
}

.time {
  font-family: var(--font-mono);
  font-size: 12px;
  color: var(--ink-3);
  white-space: nowrap;
}

.row-actions {
  display: flex;
  align-items: center;
  gap: 6px;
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
