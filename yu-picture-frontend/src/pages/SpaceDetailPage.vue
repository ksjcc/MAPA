<template>
  <div id="spaceDetailPage" class="page space-workbench">
    <!-- 顶部：空间 + 面包屑 + 操作 -->
    <header class="space-top panel">
      <div class="space-top__left">
        <a-button type="text" class="space-top__back" title="返回我的空间" @click="router.push('/my_space')">
          <template #icon><ArrowLeftOutlined /></template>
        </a-button>
        <span class="space-top__icon"><FolderFilled /></span>
        <div class="space-top__info">
          <div class="crumbs">
            <a href="javascript:void(0)" @click="selectFolder(null)">全部文件</a>
            <template v-for="crumb in breadcrumbs" :key="crumb.id">
              <span class="crumbs__sep">/</span>
              <a href="javascript:void(0)" @click="selectFolder(crumb.id)">{{ crumb.name }}</a>
            </template>
          </div>
          <div class="space-top__meta">
            <span class="chip chip--grad">{{ SPACE_TYPE_MAP[space.spaceType ?? 0] }}</span>
            <span class="chip chip--ghost">{{ SPACE_LEVEL_MAP[space.spaceLevel ?? 0] }}</span>
            <span class="space-top__name">{{ space.spaceName || '未命名空间' }}</span>
            <span class="space-top__stat">
              {{ space.totalCount ?? 0 }} 张 · {{ formatSize(space.totalSize) }} / {{ formatSize(space.maxSize) }}
            </span>
          </div>
        </div>
      </div>

      <div class="space-top__search">
        <a-select
          v-model:value="searchMode"
          class="space-search__mode"
          :options="searchModeOptions"
        />
        <a-input
          v-model:value="searchKeyword"
          class="space-search__input"
          placeholder="在当前目录搜索名称 / 标签，或输入一句找图描述"
          allow-clear
          @press-enter="executeSearch"
          @change="onSearchChange"
        >
          <template #prefix><SearchOutlined /></template>
        </a-input>
        <a-button type="primary" :loading="searching" @click="executeSearch">搜索</a-button>
      </div>

      <div class="space-top__actions">
        <a-button
          v-if="isTeamSpace && canManageSpaceUser"
          @click="router.push(`/my_team/${spaceId}`)"
        >
          <template #icon><TeamOutlined /></template>
          成员与邀请
        </a-button>
        <a-button v-if="canUploadPicture" type="primary" @click="goUpload">
          <template #icon><PlusOutlined /></template>
          上传到当前目录
        </a-button>
      </div>
    </header>

    <!-- 主体：目录树 + 文件区 -->
    <div class="space-grid">
      <!-- 分类目录树 -->
      <aside class="folder-panel panel">
        <div class="folder-panel__head">
          <span><FolderOutlined /> 分类目录</span>
          <button class="folder-add-btn" type="button" title="在根目录新建目录" @click="openCreateFolder(0)">
            <PlusOutlined />
          </button>
        </div>

        <div class="folder-tree">
          <div
            class="folder-node folder-node--root"
            :class="{ 'is-active': currentFolderId === null }"
            role="button"
            tabindex="0"
            @click="selectFolder(null)"
            @keydown.enter.prevent="selectFolder(null)"
          >
            <FolderOpenOutlined class="folder-node__icon" />
            <span class="folder-node__name">空间根目录</span>
          </div>

          <div
            v-for="node in treeNodes"
            :key="node.folder.id"
            class="folder-node"
            :class="{ 'is-active': currentFolderId === node.folder.id }"
            :style="{ paddingLeft: `${8 + node.depth * 15}px` }"
            role="button"
            tabindex="0"
            @click="selectFolder(node.folder.id)"
            @keydown.enter.prevent="selectFolder(node.folder.id)"
          >
            <FolderOutlined class="folder-node__icon" />
            <span class="folder-node__name" :title="node.folder.name">{{ node.folder.name }}</span>
            <span class="folder-node__count">{{ node.folder.pictureCount ?? 0 }}</span>
            <span class="folder-node__ops">
              <button type="button" title="新建子目录" @click.stop="openCreateFolder(node.folder.id)">
                <PlusOutlined />
              </button>
              <button type="button" title="重命名" @click.stop="openRenameFolder(node.folder)">
                <EditOutlined />
              </button>
              <button type="button" title="删除" @click.stop="confirmDeleteFolder(node.folder)">
                <DeleteOutlined />
              </button>
            </span>
          </div>

          <div v-if="!foldersLoading && !folders.length" class="folder-tree__empty">
            <FolderOutlined />
            <span>还没有分类目录</span>
            <button type="button" @click="openCreateFolder(0)">新建第一个目录</button>
          </div>
        </div>

        <div class="folder-panel__foot">
          <div class="usage-row">
            <span>存储</span>
            <div class="usage-bar"><i :style="{ width: `${sizePercent}%` }" /></div>
            <b>{{ sizePercent }}%</b>
          </div>
          <div class="usage-row">
            <span>图片</span>
            <div class="usage-bar"><i :style="{ width: `${countPercent}%` }" /></div>
            <b>{{ countPercent }}%</b>
          </div>
        </div>
      </aside>

      <!-- 当前目录内容 -->
      <section class="files-panel panel">
        <div class="files-toolbar">
          <div class="files-title">
            <span class="files-title__name">{{ currentFolder?.name || space.spaceName || '全部图片' }}</span>
            <span class="files-title__count">{{ total }} 张</span>
          </div>
          <div v-if="activeSearch" class="files-search-state">
            <span class="chip chip--ghost">
              {{ activeSearch.mode === 'sentence' ? '语句查找' : '关键词查找' }} · {{ activeSearch.text }}
            </span>
            <span v-if="sentenceSearchError" class="files-search-error">{{ sentenceSearchError }}</span>
            <button type="button" class="files-search-clear" @click="clearSearch">清除搜索</button>
          </div>
        </div>

        <div v-if="showColor" class="color-bar">
          <span class="color-bar__label">按主色调</span>
          <div class="color-bar__palette">
            <button
              v-for="color in presetColors"
              :key="color"
              class="swatch"
              :class="{ 'is-active': activeColor.toLowerCase() === color.toLowerCase() }"
              :style="{ background: color }"
              :title="color"
              type="button"
              @click="onColorChange(color)"
            />
            <label class="swatch swatch--custom" title="自定义颜色">
              <input v-model="customColor" type="color" @change="onColorChange(customColor)" />
              <PlusOutlined />
            </label>
          </div>
          <span v-if="activeColor" class="color-bar__active">
            正在筛选 {{ activeColor }}
            <a-button type="link" size="small" @click="clearColor">清除</a-button>
          </span>
          <span v-else class="color-bar__hint"><BulbOutlined /> 选择颜色后按主色相似度排序</span>
        </div>

        <div class="files-scroll">
          <!-- 当前目录下的子目录 -->
          <div v-if="childFolders.length" class="folder-cards">
            <article
              v-for="folder in childFolders"
              :key="folder.id"
              class="folder-card"
              @click="selectFolder(folder.id)"
            >
              <FolderFilled class="folder-card__icon" />
              <div class="folder-card__text">
                <b :title="folder.name">{{ folder.name }}</b>
                <span>{{ folder.pictureCount ?? 0 }} 张图片</span>
              </div>
              <div class="folder-card__ops" @click.stop>
                <button type="button" title="重命名" @click="openRenameFolder(folder)"><EditOutlined /></button>
                <button type="button" title="删除" @click="confirmDeleteFolder(folder)"><DeleteOutlined /></button>
              </div>
            </article>
          </div>

          <!-- 当前目录图片 -->
          <PictureList
            :data-list="dataList"
            :loading="loading"
            :show-op="true"
            :can-edit="canEditPicture"
            :can-delete="canDeletePicture"
            :on-reload="runCurrentQuery"
            :on-move="canEditPicture ? openMoveModal : undefined"
            :space-id="spaceId"
            :folder-id="currentFolderId ?? undefined"
          />

          <div v-if="total > 0 && !activeColor && activeSearch?.mode !== 'sentence'" class="pager">
            <a-pagination
              v-model:current="searchParams.current"
              v-model:page-size="searchParams.pageSize"
              :total="total"
              :show-size-changer="true"
              :page-size-options="['12', '24', '36']"
              :show-total="(t: number) => `共 ${t} 张`"
              size="small"
              @change="onPageChange"
            />
          </div>
        </div>
      </section>
    </div>

    <!-- 新建 / 重命名分类目录 -->
    <a-modal
      v-model:open="folderModal.open"
      :title="folderModal.id ? '重命名分类目录' : '新建分类目录'"
      :confirm-loading="folderModal.loading"
      ok-text="确定"
      cancel-text="取消"
      @ok="submitFolder"
    >
      <a-form layout="vertical" class="folder-form">
        <a-form-item label="所在位置">
          <a-input :value="folderParentLabel" disabled />
        </a-form-item>
        <a-form-item label="目录名称" required>
          <a-input
            v-model:value="folderModal.name"
            size="large"
            placeholder="例如：海报素材 / 秋天 / 产品特写"
            :maxlength="60"
            allow-clear
            @press-enter="submitFolder"
          />
        </a-form-item>
        <p class="folder-form__tip">目录可以继续嵌套，像传统文件夹一样逐级分类。</p>
      </a-form>
    </a-modal>

    <!-- 移动图片到目录 -->
    <a-modal
      v-model:open="moveModal.open"
      title="移动图片到目录"
      :confirm-loading="moveModal.loading"
      ok-text="移动"
      cancel-text="取消"
      @ok="submitMove"
    >
      <a-form layout="vertical">
        <a-form-item label="图片">
          <a-input :value="moveModal.picture?.name || '未命名图片'" disabled />
        </a-form-item>
        <a-form-item label="目标目录">
          <a-select
            v-model:value="moveModal.folderId"
            size="large"
            :options="moveFolderOptions"
            placeholder="选择目标目录"
          />
        </a-form-item>
      </a-form>
    </a-modal>

    <BatchEditPictureModal
      ref="batchEditPictureModalRef"
      :spaceId="id"
      :pictureList="dataList"
      :onSuccess="onBatchEditPictureSuccess"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Modal, message } from 'ant-design-vue'
import {
  ArrowLeftOutlined,
  BarChartOutlined,
  BgColorsOutlined,
  BulbOutlined,
  DeleteOutlined,
  EditOutlined,
  EllipsisOutlined,
  FolderAddOutlined,
  FolderFilled,
  FolderOpenOutlined,
  FolderOutlined,
  PlusOutlined,
  ReloadOutlined,
  SearchOutlined,
  TeamOutlined,
} from '@ant-design/icons-vue'
import { getSpaceVoByIdUsingGet } from '@/api/spaceController.ts'
import {
  listPictureVoByPageUsingPost,
  searchPictureByColorUsingPost,
} from '@/api/pictureController.ts'
import { parseIntentUsingPost } from '@/api/planController.ts'
import {
  addFolderUsingPost,
  deleteFolderUsingPost,
  listFoldersUsingGet,
  movePictureToFolderUsingPost,
  updateFolderUsingPost,
} from '@/api/folderController.ts'
import { formatSize } from '@/utils'
import PictureList from '@/components/PictureList.vue'
import BatchEditPictureModal from '@/components/BatchEditPictureModal.vue'
import {
  SPACE_LEVEL_MAP,
  SPACE_PERMISSION_ENUM,
  SPACE_TYPE_ENUM,
  SPACE_TYPE_MAP,
} from '@/constants/space.ts'

interface Props {
  id: string | number
}

interface FolderTreeNode {
  folder: API.SpaceFolderVO
  depth: number
}

const props = defineProps<Props>()
const route = useRoute()
const router = useRouter()

const space = ref<API.SpaceVO>({})
const folders = ref<API.SpaceFolderVO[]>([])
const foldersLoading = ref(true)
const currentFolderId = ref<string | number | null>(null)

// 路由里的 ID 保持字符串，避免 Number() 造成 19 位雪花 ID 精度丢失
const spaceId = computed(() => String(props.id))

// 权限
function createPermissionChecker(permission: string) {
  return computed(() => (space.value.permissionList ?? []).includes(permission))
}

const canManageSpaceUser = createPermissionChecker(SPACE_PERMISSION_ENUM.SPACE_USER_MANAGE)
const isTeamSpace = computed(() => space.value.spaceType === SPACE_TYPE_ENUM.TEAM)
const canUploadPicture = createPermissionChecker(SPACE_PERMISSION_ENUM.PICTURE_UPLOAD)
const canEditPicture = createPermissionChecker(SPACE_PERMISSION_ENUM.PICTURE_EDIT)
const canDeletePicture = createPermissionChecker(SPACE_PERMISSION_ENUM.PICTURE_DELETE)

// 容量百分比
const sizePercent = computed(() => {
  const total = space.value.totalSize ?? 0
  const max = space.value.maxSize ?? 0
  if (!max) return 0
  return Math.min(100, Math.round((total * 100) / max))
})

const countPercent = computed(() => {
  const total = space.value.totalCount ?? 0
  const max = space.value.maxCount ?? 0
  if (!max) return 0
  return Math.min(100, Math.round((total * 100) / max))
})

// ---------- 目录数据 ----------
const folderMap = computed(() => {
  const map = new Map<string | number, API.SpaceFolderVO>()
  folders.value.forEach((folder) => {
    if (folder.id) map.set(folder.id, folder)
  })
  return map
})

const currentFolder = computed(() =>
  currentFolderId.value ? folderMap.value.get(currentFolderId.value) : undefined,
)

const breadcrumbs = computed(() => {
  const list: API.SpaceFolderVO[] = []
  let current = currentFolder.value
  let guard = 0
  while (current && guard < 50) {
    list.unshift(current)
    current = current.parentId ? folderMap.value.get(current.parentId) : undefined
    guard++
  }
  return list
})

const childFolders = computed(() =>
  folders.value.filter((folder) => (folder.parentId ?? 0) === (currentFolderId.value ?? 0)),
)

const treeNodes = computed<FolderTreeNode[]>(() => {
  const byParent = new Map<string | number, API.SpaceFolderVO[]>()
  folders.value.forEach((folder) => {
    const parentId = folder.parentId ?? 0
    if (!byParent.has(parentId)) byParent.set(parentId, [])
    byParent.get(parentId)!.push(folder)
  })
  const result: FolderTreeNode[] = []
  const walk = (parentId: string | number, depth: number) => {
    ;(byParent.get(parentId) ?? []).forEach((folder) => {
      result.push({ folder, depth })
      if (folder.id) walk(folder.id, depth + 1)
    })
  }
  walk(0, 0)
  return result
})

const getFolderPath = (id?: string | number) => {
  if (!id) return '空间根目录'
  const names: string[] = []
  let current = folderMap.value.get(id)
  let guard = 0
  while (current && guard < 50) {
    names.unshift(current.name ?? '未命名目录')
    current = current.parentId ? folderMap.value.get(current.parentId) : undefined
    guard++
  }
  return names.length ? names.join(' / ') : '空间根目录'
}

// ---------- 分类目录接口 ----------
const fetchFolders = async () => {
  foldersLoading.value = true
  try {
    const res = await listFoldersUsingGet({ spaceId: spaceId.value })
    if (res.data.code === 0 && res.data.data) {
      folders.value = res.data.data
    } else {
      message.error('获取目录失败：' + (res.data.message || '未知错误'))
    }
  } catch (e: any) {
    message.error('获取目录失败：' + (e?.message ?? '网络异常'))
  } finally {
    foldersLoading.value = false
  }
}

const selectFolder = (id?: string | number | null) => {
  currentFolderId.value = id ?? null
  searchParams.value.current = 1
  activeColor.value = ''
  runCurrentQuery()
}

// 新建 / 重命名
const folderModal = reactive({
  open: false,
  loading: false,
  id: undefined as string | number | undefined,
  parentId: 0 as string | number,
  name: '',
})

const folderParentLabel = computed(() => {
  if (folderModal.id) {
    const folder = folderMap.value.get(folderModal.id)
    return getFolderPath(folder?.parentId)
  }
  return getFolderPath(folderModal.parentId)
})

const openCreateFolder = (parentId?: string | number | null) => {
  folderModal.id = undefined
  folderModal.parentId = parentId ?? currentFolderId.value ?? 0
  folderModal.name = ''
  folderModal.open = true
}

const openRenameFolder = (folder: API.SpaceFolderVO) => {
  folderModal.id = folder.id
  folderModal.parentId = folder.parentId ?? 0
  folderModal.name = folder.name ?? ''
  folderModal.open = true
}

const submitFolder = async () => {
  const name = folderModal.name.trim()
  if (!name) {
    message.warning('请输入目录名称')
    return
  }
  folderModal.loading = true
  try {
    const res = folderModal.id
      ? await updateFolderUsingPost({ id: folderModal.id, name })
      : await addFolderUsingPost({ spaceId: spaceId.value, parentId: folderModal.parentId, name })
    if (res.data.code === 0) {
      message.success(folderModal.id ? '重命名成功' : '目录创建成功')
      folderModal.open = false
      await fetchFolders()
    } else {
      message.error(res.data.message || '操作失败')
    }
  } catch (e: any) {
    message.error('操作失败：' + (e?.message ?? '网络异常'))
  } finally {
    folderModal.loading = false
  }
}

const confirmDeleteFolder = (folder: API.SpaceFolderVO) => {
  if (!folder.id) return
  Modal.confirm({
    title: `删除分类目录「${folder.name || '未命名'}」？`,
    content: '仅空目录可以删除；如果目录下还有图片或子目录，请先移动或删除它们。',
    okText: '删除',
    okType: 'danger',
    cancelText: '取消',
    async onOk() {
      const res = await deleteFolderUsingPost({ id: folder.id })
      if (res.data.code === 0) {
        message.success('目录已删除')
        if (currentFolderId.value === folder.id) {
          currentFolderId.value = folder.parentId || null
        }
        await fetchFolders()
        await fetchData()
      } else {
        message.error(res.data.message || '删除失败')
        throw new Error(res.data.message || '删除失败')
      }
    },
  })
}

// ---------- 空间详情 ----------
const fetchSpaceDetail = async () => {
  try {
    const res = await getSpaceVoByIdUsingGet({ id: props.id })
    if (res.data.code === 0 && res.data.data) {
      space.value = res.data.data
    } else {
      message.error('获取空间详情失败，' + res.data.message)
    }
  } catch (e: any) {
    message.error('获取空间详情失败：' + e.message)
  }
}

// ---------- 图片列表 ----------
const dataList = ref<API.PictureVO[]>([])
const total = ref(0)
const loading = ref(true)
const activeColor = ref('')
const customColor = ref('#7359ee')
const showColor = ref(false)
const presetColors = ['#7359ee', '#68a28e', '#b6a9f1', '#b3c9bd', '#8eaaa3', '#83988a']

type SpaceSearchMode = 'keyword' | 'sentence'
const searchMode = ref<SpaceSearchMode>('keyword')
const searchKeyword = ref('')
const activeSearch = ref<{ mode: SpaceSearchMode; text: string } | null>(null)
const searching = ref(false)
const sentenceSearchError = ref('')
const searchModeOptions = [
  { label: '关键词', value: 'keyword' },
  { label: '语句', value: 'sentence' },
]

const searchParams = ref<API.PictureQueryRequest>({
  current: 1,
  pageSize: 12,
  sortField: 'createTime',
  sortOrder: 'descend',
})

const currentFolderScope = () => ({
  spaceId: spaceId.value,
  ...(currentFolderId.value
    ? { folderId: currentFolderId.value }
    : { nullFolderId: true }),
})

// 搜索范围：当前目录及其所有子目录；位于根目录时覆盖整个空间
const descendantFolderIds = (parentId?: string | number | null): (string | number)[] => {
  const ids: (string | number)[] = []
  folders.value
    .filter((folder) => (folder.parentId ?? 0) === (parentId ?? 0))
    .forEach((folder) => {
      if (!folder.id) {
        return
      }
      ids.push(folder.id)
      ids.push(...descendantFolderIds(folder.id))
    })
  return ids
}

const searchScope = (): Partial<API.PictureQueryRequest> => {
  if (currentFolderId.value) {
    return {
      spaceId: spaceId.value,
      folderIds: [currentFolderId.value, ...descendantFolderIds(currentFolderId.value)],
    }
  }
  const folderIds = descendantFolderIds(null)
  return {
    spaceId: spaceId.value,
    ...(folderIds.length ? { folderIds } : {}),
    nullFolderId: true,
  }
}

const fetchData = async () => {
  loading.value = true
  activeColor.value = ''
  try {
    const params: API.PictureQueryRequest = {
      ...searchParams.value,
      ...(activeSearch.value?.mode === 'keyword' ? searchScope() : currentFolderScope()),
    }
    if (activeSearch.value?.mode === 'keyword') {
      params.searchText = activeSearch.value.text
    } else {
      params.searchText = undefined
    }
    const res = await listPictureVoByPageUsingPost(params)
    if (res.data.code === 0 && res.data.data) {
      dataList.value = res.data.data.records ?? []
      total.value = res.data.data.total ?? 0
    } else {
      message.error('获取数据失败，' + res.data.message)
    }
  } catch (e: any) {
    message.error('获取数据失败：' + (e?.message ?? '网络异常'))
  } finally {
    loading.value = false
  }
}

// 语句查找：先解析意图，再在各检索方向内按当前目录范围查询并合并去重
const runSentenceSearch = async (text: string) => {
  loading.value = true
  activeColor.value = ''
  sentenceSearchError.value = ''
  try {
    let keywords: string[] = []
    try {
      const parsed = await parseIntentUsingPost({ query: text })
      if (parsed.data.code === 0 && parsed.data.data) {
        const intent = parsed.data.data
        const keywordSet = new Set<string>()
        intent.mustInclude?.filter(Boolean).forEach((keyword) => keywordSet.add(keyword))
        intent.groups
          ?.slice(0, 3)
          .forEach((group) => {
            group.keywords
              ?.filter(Boolean)
              .slice(0, 3)
              .forEach((keyword) => keywordSet.add(keyword))
          })
        keywords = [...keywordSet]
      }
    } catch {
      // 意图解析不可用时，回退为按原语句直接查询
    }
    if (!keywords.length) {
      keywords = [text]
    }
    keywords = keywords.slice(0, 6)
    const scope = searchScope()
    const fetched = await Promise.all(
      keywords.map(async (keyword) => {
        const searches: API.PictureQueryRequest[] = [
          { searchText: keyword },
          { tags: [keyword] },
        ]
        const results = await Promise.all(
          searches.map(async (search) => {
            try {
              const res = await listPictureVoByPageUsingPost({
                current: 1,
                pageSize: 36,
                ...search,
                ...scope,
              })
              return res.data.code === 0 ? res.data.data?.records ?? [] : []
            } catch {
              return []
            }
          }),
        )
        return results.flat()
      }),
    )
    const unique = new Map<string | number, API.PictureVO>()
    fetched.flat().forEach((picture) => {
      if (picture.id) unique.set(picture.id, picture)
    })
    dataList.value = [...unique.values()].slice(0, 60)
    total.value = dataList.value.length
    if (!dataList.value.length) {
      sentenceSearchError.value = '当前目录下没有找到匹配的图片'
    }
  } catch (e: any) {
    dataList.value = []
    total.value = 0
    sentenceSearchError.value = e?.message ?? '语句查找失败，请稍后重试'
    message.error('搜索失败：' + sentenceSearchError.value)
  } finally {
    loading.value = false
  }
}

const runCurrentQuery = async () => {
  const search = activeSearch.value
  searching.value = true
  try {
    if (search?.mode === 'sentence') {
      await runSentenceSearch(search.text)
    } else {
      await fetchData()
    }
  } finally {
    searching.value = false
  }
}

const executeSearch = async () => {
  const text = searchKeyword.value.trim()
  if (!text) {
    await clearSearch()
    return
  }
  activeSearch.value = { mode: searchMode.value, text }
  searchParams.value.current = 1
  sentenceSearchError.value = ''
  await runCurrentQuery()
}

const clearSearch = async () => {
  activeSearch.value = null
  searchKeyword.value = ''
  sentenceSearchError.value = ''
  searchParams.value.current = 1
  await fetchData()
}

const onSearchChange = (e: any) => {
  if (!e?.target?.value && activeSearch.value) {
    clearSearch()
  }
}

const onPageChange = (page: number, pageSize: number) => {
  searchParams.value.current = page
  searchParams.value.pageSize = pageSize
  runCurrentQuery()
}

// 颜色搜索
const onColorChange = async (color: string) => {
  loading.value = true
  activeColor.value = color
  try {
    const res = await searchPictureByColorUsingPost({
      picColor: color,
      spaceId: spaceId.value,
    })
    if (res.data.code === 0 && res.data.data) {
      const list = res.data.data ?? []
      const filtered = currentFolderId.value
        ? list.filter((picture) => picture.folderId === currentFolderId.value)
        : list.filter((picture) => !picture.folderId)
      dataList.value = filtered
      total.value = filtered.length
    } else {
      message.error('获取数据失败，' + res.data.message)
    }
  } catch (e: any) {
    message.error('获取数据失败：' + (e?.message ?? '网络异常'))
  } finally {
    loading.value = false
  }
}

const clearColor = () => {
  showColor.value = false
  fetchData()
}

// 移动图片
const moveModal = reactive({
  open: false,
  loading: false,
  picture: undefined as API.PictureVO | undefined,
  folderId: 0 as string | number,
})

const moveFolderOptions = computed(() => [
  { label: '空间根目录', value: 0 },
  ...treeNodes.value.map((node) => ({
    label: `${'　'.repeat(node.depth)}${node.depth ? '└ ' : ''}${node.folder.name}`,
    value: node.folder.id,
  })),
])

const openMoveModal = (picture: API.PictureVO) => {
  moveModal.picture = picture
  moveModal.folderId = picture.folderId ?? 0
  moveModal.open = true
}

const submitMove = async () => {
  if (!moveModal.picture?.id) return
  moveModal.loading = true
  try {
    const res = await movePictureToFolderUsingPost({
      pictureId: moveModal.picture.id,
      folderId: moveModal.folderId || undefined,
    })
    if (res.data.code === 0) {
      message.success('图片已移动')
      moveModal.open = false
      await fetchFolders()
      await fetchData()
    } else {
      message.error(res.data.message || '移动失败')
    }
  } catch (e: any) {
    message.error('移动失败：' + (e?.message ?? '网络异常'))
  } finally {
    moveModal.loading = false
  }
}

// 上传
const goUpload = () => {
  router.push({
    path: '/add_picture',
    query: {
      spaceId: String(spaceId.value),
      ...(currentFolderId.value ? { folderId: String(currentFolderId.value) } : {}),
    },
  })
}

// 更多操作
const onMoreMenu = (info: { key?: string | number }) => {
  const key = String(info?.key ?? '')
  if (key === 'members') router.push(`/my_team/${spaceId.value}`)
  if (key === 'analyze') router.push(`/space_analyze?spaceId=${spaceId.value}`)
  if (key === 'batch') doBatchEdit()
  if (key === 'mySpace') router.push('/my_space')
}

// 批量编辑
const batchEditPictureModalRef = ref()
const onBatchEditPictureSuccess = () => {
  fetchData()
  fetchSpaceDetail()
}
const doBatchEdit = () => {
  batchEditPictureModalRef.value?.openModal()
}

const refreshAll = () => {
  fetchSpaceDetail()
  fetchFolders()
  fetchData()
}

onMounted(() => {
  const folderId =
    typeof route.query.folderId === 'string' ? route.query.folderId : ''
  if (folderId) {
    currentFolderId.value = folderId
  }
  refreshAll()
})

watch(
  () => props.id,
  () => {
    currentFolderId.value = null
    searchKeyword.value = ''
    searchMode.value = 'keyword'
    activeSearch.value = null
    sentenceSearchError.value = ''
    searchParams.value.current = 1
    refreshAll()
  },
)
</script>

<style scoped>
.space-workbench {
  max-width: none;
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  padding: 4px 2px 8px;
}

/* 顶部 */
.space-top {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
  padding: 8px 12px;
  border-radius: var(--r-l);
}

.space-top__left {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.space-top__back {
  flex: none;
}

.space-top__icon {
  display: grid;
  place-items: center;
  width: 38px;
  height: 34px;
  flex: none;
  border-radius: 7px 7px 4px 4px;
  background: linear-gradient(160deg, #f1c75f, #e0a93a);
  color: #7a571d;
  font-size: 20px;
}

.space-top__info {
  min-width: 0;
}

.crumbs {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px;
  font-size: 13px;
  font-weight: 700;
  color: var(--ink-1);
  line-height: 1.35;
}

.crumbs a {
  color: var(--ink-2);
  text-decoration: none;
}

.crumbs a:hover {
  color: var(--brand-ink);
}

.crumbs__sep {
  color: var(--ink-4);
  font-weight: 500;
}

.space-top__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 3px;
  color: var(--ink-4);
  font-size: 11.5px;
}

.space-top__meta .chip {
  padding: 1px 8px;
  font-size: 10.5px;
}

.space-top__name {
  color: var(--ink-2);
  font-weight: 650;
}

.space-top__actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: none;
}

.space-top__search {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 1;
  min-width: 0;
  max-width: 760px;
  margin-left: auto;
}

.space-search__mode {
  width: 88px;
  flex: none;
}

.space-search__input {
  flex: 1;
  min-width: 0;
}

.files-search-state {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  min-width: 0;
}

.files-search-error {
  font-size: 12px;
  color: #b45309;
}

.files-search-clear {
  border: 0;
  background: transparent;
  color: var(--brand-ink);
  font-size: 12px;
  cursor: pointer;
}

@media (max-width: 1180px) {
  .space-top {
    flex-wrap: wrap;
  }

  .space-top__search {
    order: 3;
    flex-basis: 100%;
    max-width: none;
    margin-left: 0;
  }
}

/* 布局 */
.space-grid {
  flex: 1;
  min-height: 0;
  display: grid;
  grid-template-columns: 218px minmax(0, 1fr);
  gap: 10px;
}

/* 目录树 */
.folder-panel {
  display: flex;
  flex-direction: column;
  min-height: 0;
  padding: 10px 8px 8px;
  overflow: hidden;
  border-radius: var(--r-l);
}

.folder-panel__head {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 2px 6px 8px;
  color: var(--ink-2);
  font-size: 12.5px;
  font-weight: 750;
}

.folder-panel__head > span {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.folder-add-btn {
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  border: 0;
  border-radius: 6px;
  background: rgba(115, 89, 238, 0.1);
  color: var(--brand-ink);
  cursor: pointer;
}

.folder-add-btn:hover {
  background: rgba(115, 89, 238, 0.2);
}

.folder-tree {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding-right: 2px;
}

.folder-node {
  display: flex;
  align-items: center;
  gap: 6px;
  min-height: 32px;
  padding: 6px 8px;
  border-radius: 6px;
  color: var(--ink-2);
  font-size: 12.5px;
  cursor: pointer;
  user-select: none;
  transition: background var(--dur-2) var(--ease), color var(--dur-2) var(--ease);
}

.folder-node:hover {
  background: rgba(115, 89, 238, 0.07);
}

.folder-node.is-active {
  background: var(--grad-brand-soft);
  color: var(--brand-ink);
  font-weight: 700;
  box-shadow: inset 2px 0 var(--brand-1);
}

.folder-node__icon {
  flex: none;
  color: #d8a53a;
  font-size: 15px;
}

.folder-node__name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.folder-node__count {
  flex: none;
  color: var(--ink-4);
  font-size: 10.5px;
  font-variant-numeric: tabular-nums;
}

.folder-node__ops {
  display: none;
  align-items: center;
  gap: 2px;
  flex: none;
}

.folder-node:hover .folder-node__ops {
  display: inline-flex;
}

.folder-node__ops button {
  display: grid;
  place-items: center;
  width: 20px;
  height: 20px;
  padding: 0;
  border: 0;
  border-radius: 4px;
  background: transparent;
  color: var(--ink-3);
  font-size: 11px;
  cursor: pointer;
}

.folder-node__ops button:hover {
  background: rgba(115, 89, 238, 0.14);
  color: var(--brand-ink);
}

.folder-tree__empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 26px 8px;
  text-align: center;
  color: var(--ink-4);
  font-size: 12px;
}

.folder-tree__empty > svg {
  font-size: 26px;
  color: #d8a53a;
  opacity: 0.65;
}

.folder-tree__empty button {
  border: 0;
  background: transparent;
  color: var(--brand-ink);
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}

.folder-panel__foot {
  flex: none;
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 9px 6px 2px;
  border-top: 1px dashed var(--line);
}

.usage-row {
  display: flex;
  align-items: center;
  gap: 7px;
  color: var(--ink-4);
  font-size: 10.5px;
}

.usage-row > span {
  width: 26px;
  flex: none;
}

.usage-row > b {
  width: 32px;
  flex: none;
  text-align: right;
  color: var(--ink-2);
  font-size: 10.5px;
  font-weight: 650;
}

.usage-bar {
  flex: 1;
  height: 5px;
  border-radius: 999px;
  background: rgba(19, 26, 66, 0.07);
  overflow: hidden;
}

.usage-bar i {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: var(--grad-brand);
}

/* 文件区 */
.files-panel {
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
  padding: 10px 12px 8px;
  overflow: hidden;
  border-radius: var(--r-l);
}

.files-toolbar {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 8px;
  flex-wrap: wrap;
}

.files-title {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.files-title__name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 15px;
  font-weight: 750;
  color: var(--ink-1);
}

.files-title__count {
  flex: none;
  padding: 1px 8px;
  border-radius: 3px;
  background: rgba(216, 201, 154, 0.22);
  color: var(--brand-ink);
  font-size: 11px;
  font-weight: 700;
}

.files-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex: none;
}

.files-search {
  width: 190px;
  border-radius: var(--r-pill) !important;
}

.color-bar {
  flex: none;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 6px 10px;
  margin-bottom: 8px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.65);
  border: 1px solid var(--line-glass);
  font-size: 11.5px;
  color: var(--ink-3);
}

.color-bar__label {
  font-weight: 700;
  color: var(--ink-2);
}

.color-bar__palette {
  display: flex;
  align-items: center;
  gap: 7px;
}

.swatch {
  position: relative;
  width: 21px;
  height: 21px;
  padding: 0;
  border-radius: 6px;
  border: 2px solid #fff;
  box-shadow: 0 0 0 1px var(--line-strong);
  cursor: pointer;
  transition: transform var(--dur-2) var(--ease), box-shadow var(--dur-2) var(--ease);
}

.swatch:hover {
  transform: translateY(-1px) scale(1.06);
}

.swatch.is-active {
  box-shadow: 0 0 0 2px var(--brand-1);
  transform: scale(1.06);
}

.swatch--custom {
  display: grid;
  place-items: center;
  background: rgba(255, 255, 255, 0.9);
  color: var(--ink-2);
  font-size: 10px;
  overflow: hidden;
}

.swatch--custom input {
  position: absolute;
  inset: 0;
  opacity: 0;
  cursor: pointer;
  border: 0;
  padding: 0;
}

.color-bar__active {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.color-bar__hint {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  margin-left: auto;
  color: var(--ink-4);
}

.files-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding-right: 2px;
}

.folder-cards {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: 8px;
  margin-bottom: 10px;
}

.folder-card {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  padding: 9px 10px;
  border-radius: 8px;
  border: 1px solid var(--line-glass);
  background: linear-gradient(155deg, #fffefa, #f8f8f2);
  cursor: pointer;
  transition: transform var(--dur-2) var(--ease), border-color var(--dur-2) var(--ease);
}

.folder-card:hover {
  transform: translateY(-2px);
  border-color: rgba(115, 89, 238, 0.32);
}

.folder-card__icon {
  flex: none;
  color: #d8a53a;
  font-size: 22px;
}

.folder-card__text {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.35;
}

.folder-card__text b {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--ink-1);
  font-size: 12.5px;
}

.folder-card__text span {
  color: var(--ink-4);
  font-size: 10.5px;
}

.folder-card__ops {
  display: none;
  align-items: center;
  gap: 2px;
  margin-left: auto;
  flex: none;
}

.folder-card:hover .folder-card__ops {
  display: inline-flex;
}

.folder-card__ops button {
  display: grid;
  place-items: center;
  width: 22px;
  height: 22px;
  padding: 0;
  border: 0;
  border-radius: 4px;
  background: transparent;
  color: var(--ink-3);
  font-size: 11px;
  cursor: pointer;
}

.folder-card__ops button:hover {
  background: rgba(115, 89, 238, 0.12);
  color: var(--brand-ink);
}

.pager {
  display: flex;
  justify-content: center;
  padding: 10px 0 2px;
}

.folder-form__tip {
  color: var(--ink-4);
  font-size: 12px;
}

@media (max-width: 1000px) {
  .space-grid {
    grid-template-columns: 180px minmax(0, 1fr);
  }
}

@media (max-width: 760px) {
  .space-grid {
    grid-template-columns: 1fr;
    grid-template-rows: 160px minmax(0, 1fr);
  }

  .space-top {
    flex-direction: column;
    align-items: stretch;
  }

  .space-top__actions {
    justify-content: flex-end;
  }

  .files-search {
    width: 140px;
  }
}
</style>
