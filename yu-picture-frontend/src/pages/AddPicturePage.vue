<template>
  <div id="addPicturePage" class="page">
    <PageHeader
      eyebrow="素材入库"
      :title="isEdit ? '编辑图片信息' : '创建图片'"
      subtitle="支持一次上传多张图片；上传完成后在左侧列表中选择图片，在右侧补充名称、简介与标签并保存。"
    >
      <template #actions>
        <a-button
          v-if="spaceId"
          @click="router.push({ path: `/space/${spaceId}`, query: folderId ? { folderId: String(folderId) } : {} })"
        >
          <template #icon><AppstoreOutlined /></template>
          前往空间
        </a-button>
        <a-button @click="router.push('/gallery')">
          <template #icon><PictureOutlined /></template>
          返回图库
        </a-button>
      </template>
    </PageHeader>

    <div v-if="space" class="space-hint">
      <span class="chip chip--grad">{{ SPACE_TYPE_MAP[space.spaceType ?? 0] }}</span>
      <span class="space-hint__text">
        正在上传到空间
        <router-link :to="`/space/${space.id}`">{{ space.spaceName }}</router-link>
      </span>
    </div>

    <div class="upload-layout">
      <!-- 左侧：批量上传 + 上传目录 -->
      <section class="upload-panel panel">
        <div class="upload-panel__head">
          <div class="seg">
            <button
              class="seg__item"
              :class="{ 'is-active': uploadType === 'file' }"
              type="button"
              @click="uploadType = 'file'"
            >
              <UploadOutlined /> 本地文件
            </button>
            <button
              class="seg__item"
              :class="{ 'is-active': uploadType === 'url' }"
              type="button"
              @click="uploadType = 'url'"
            >
              <LinkOutlined /> URL 上传
            </button>
          </div>
          <span class="upload-panel__hint">支持多选 · JPG / PNG / WEBP · 单张 ≤ 2MB</span>
        </div>

        <template v-if="uploadType === 'file'">
          <div
            class="batch-dropzone"
            :class="{ 'is-active': dragActive, 'is-uploading': batchUploading }"
            @click="triggerFilePicker"
            @dragover.prevent="onDragOver"
            @dragleave.prevent="dragActive = false"
            @drop.prevent="onDropFiles"
          >
            <input
              ref="fileInputRef"
              type="file"
              accept="image/jpeg,image/png,image/webp"
              multiple
              hidden
              @click.stop
              @change="onFilesPicked"
            />
            <span class="batch-dropzone__icon">
              <LoadingOutlined v-if="batchUploading" spin />
              <CloudUploadOutlined v-else />
            </span>
            <b class="batch-dropzone__title">
              {{
                batchUploading
                  ? `正在上传 ${uploadProgress.done} / ${uploadProgress.total}`
                  : '点击选择多张图片，或拖拽到这里'
              }}
            </b>
            <span class="batch-dropzone__desc">
              上传完成的图片会出现在下方「上传目录」，点击即可在右侧查看并编辑信息
            </span>
          </div>
        </template>
        <UrlPictureUpload
          v-else
          :spaceId="spaceId"
          :folderId="folderId"
          :onSuccess="onUrlUploaded"
        />

        <div class="uploaded-list">
          <div class="uploaded-list__head">
            <span class="section-title">上传目录</span>
            <span class="uploaded-list__count">{{ uploadedItems.length }} 张</span>
          </div>
          <div v-if="!uploadedItems.length" class="uploaded-list__empty">
            上传完成后会在这里形成图片列表
          </div>
          <div v-else class="uploaded-list__items">
            <button
              v-for="item in uploadedItems"
              :key="item.uid"
              type="button"
              class="uploaded-item"
              :class="{
                'is-active': item.uid === selectedUid,
                'is-error': item.status === 'error',
              }"
              @click="selectItem(item)"
            >
              <span class="uploaded-item__thumb">
                <img v-if="itemPreview(item)" :src="itemPreview(item)" :alt="item.fileName" />
                <LoadingOutlined v-else-if="item.status === 'uploading'" spin />
                <PictureOutlined v-else />
              </span>
              <span class="uploaded-item__body">
                <b>{{ itemTitle(item) }}</b>
                <small v-if="item.status === 'uploading'">上传中…</small>
                <small v-else-if="item.status === 'error'">{{ item.error || '上传失败' }}</small>
                <small v-else>{{ item.saved ? '已保存' : '已上传 · 点击查看和编辑' }}</small>
              </span>
              <span v-if="item.status === 'uploading'" class="uploaded-item__status">
                <LoadingOutlined spin />
              </span>
              <span
                v-else-if="item.status === 'error'"
                class="uploaded-item__status uploaded-item__status--error"
              >
                <CloseCircleOutlined />
              </span>
              <span v-else class="uploaded-item__status uploaded-item__status--ok">
                <CheckCircleOutlined />
              </span>
            </button>
          </div>
        </div>
      </section>

      <!-- 右侧：当前选中图片信息 -->
      <section class="form-panel panel">
        <div class="form-panel__head">
          <div class="section-title">图片信息</div>
          <span v-if="picture" class="form-status">{{ selectedItem?.saved ? '已保存' : '已上传' }}</span>
        </div>

        <template v-if="picture">
          <div v-if="picture.url" class="detail-preview">
            <img :src="picture.url" :alt="picture.name || '已上传图片'" />
          </div>

          <div class="edit-actions">
            <a-button @click="doEditPicture">
              <template #icon><EditOutlined /></template>
              裁剪 / 旋转
            </a-button>
            <a-button type="primary" ghost @click="doImagePainting">
              <template #icon><FullscreenOutlined /></template>
              AI 扩图
            </a-button>
          </div>

          <a-form
            name="pictureForm"
            layout="vertical"
            :model="pictureForm"
            @finish="handleSubmit"
          >
            <a-form-item name="name" label="名称">
              <a-input
                v-model:value="pictureForm.name"
                placeholder="给这张图起个名字"
                allow-clear
                @change="markDirty"
              />
            </a-form-item>
            <a-form-item name="introduction" label="简介">
              <a-textarea
                v-model:value="pictureForm.introduction"
                placeholder="描述一下画面内容，方便检索"
                :auto-size="{ minRows: 3, maxRows: 6 }"
                allow-clear
                @change="markDirty"
              />
            </a-form-item>
            <a-form-item name="tags" label="标签">
              <a-select
                v-model:value="pictureForm.tags"
                mode="tags"
                placeholder="回车创建标签"
                :options="tagOptions"
                allow-clear
                @change="markDirty"
              />
            </a-form-item>
            <a-button
              type="primary"
              html-type="submit"
              block
              size="large"
              class="submit-btn"
              :loading="saving"
            >
              {{ isEdit ? '保存修改' : '保存当前图片' }}
            </a-button>
          </a-form>

          <div class="preview-meta">
            <div class="preview-meta__item">
              <span>尺寸</span>
              <b>{{ picture.picWidth ?? '—' }} × {{ picture.picHeight ?? '—' }}</b>
            </div>
            <div class="preview-meta__item">
              <span>格式</span>
              <b>{{ (picture.picFormat ?? '—').toUpperCase() }}</b>
            </div>
            <div class="preview-meta__item">
              <span>体积</span>
              <b>{{ formatSize(picture.picSize) }}</b>
            </div>
          </div>
        </template>

        <div v-else class="form-empty">
          <div class="form-empty__icon"><PictureOutlined /></div>
          <b>先上传图片</b>
          <span>上传完成后点击左侧「上传目录」中的图片，在这里查看并编辑信息</span>
        </div>
      </section>
    </div>

    <ImageCropper
      ref="imageCropperRef"
      :imageUrl="picture?.url"
      :picture="picture"
      :spaceId="spaceId"
      :space="space"
      :onSuccess="onCropSuccess"
    />
    <ImageOutPainting
      ref="imageOutPaintingRef"
      :picture="picture"
      :spaceId="spaceId"
      :onSuccess="onImageOutPaintingSuccess"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watchEffect } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import {
  AppstoreOutlined,
  CheckCircleOutlined,
  CloseCircleOutlined,
  CloudUploadOutlined,
  EditOutlined,
  FullscreenOutlined,
  LinkOutlined,
  LoadingOutlined,
  PictureOutlined,
  UploadOutlined,
} from '@ant-design/icons-vue'
import UrlPictureUpload from '@/components/UrlPictureUpload.vue'
import ImageCropper from '@/components/ImageCropper.vue'
import ImageOutPainting from '@/components/ImageOutPainting.vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import {
  editPictureUsingPost,
  getPictureVoByIdUsingGet,
  listPictureTagCategoryUsingGet,
  uploadPictureUsingPost,
} from '@/api/pictureController.ts'
import { getSpaceVoByIdUsingGet } from '@/api/spaceController.ts'
import { SPACE_TYPE_MAP } from '@/constants/space.ts'
import { formatSize } from '@/utils'

const router = useRouter()
const route = useRoute()

interface PictureFormValues {
  name?: string
  introduction?: string
  tags?: string[]
}

interface UploadItem {
  uid: string
  fileName: string
  picture?: API.PictureVO
  status: 'uploading' | 'success' | 'error'
  error?: string
  localPreviewUrl?: string
  form: PictureFormValues
  saved: boolean
}

const MAX_FILE_SIZE = 2 * 1024 * 1024
const ALLOWED_MIME_TYPES = ['image/jpeg', 'image/png', 'image/webp']

const pictureForm = reactive<PictureFormValues>({})
const uploadType = ref<'file' | 'url'>('file')
const space = ref<API.SpaceVO>()
const uploadedItems = ref<UploadItem[]>([])
const selectedUid = ref('')
const selectedItem = computed(() =>
  uploadedItems.value.find((item) => item.uid === selectedUid.value),
)
const picture = computed(() => selectedItem.value?.picture)

const fileInputRef = ref<HTMLInputElement>()
const dragActive = ref(false)
const batchUploading = ref(false)
const uploadProgress = reactive({ done: 0, total: 0 })
const saving = ref(false)
let itemSeq = 0

const spaceId = computed(() =>
  typeof route.query?.spaceId === 'string' ? route.query.spaceId : undefined,
)
const folderId = computed(() =>
  typeof route.query?.folderId === 'string' ? route.query.folderId : undefined,
)
const isEdit = computed(() => !!route.query?.id)

const nextUid = () => `picture-item-${Date.now()}-${++itemSeq}`
const nextPreviewUrl = (file: File) => URL.createObjectURL(file)
const itemPreview = (item: UploadItem) =>
  item.picture?.thumbnailUrl || item.picture?.url || item.localPreviewUrl
const itemTitle = (item: UploadItem) => item.picture?.name || item.fileName

const formFromPicture = (data: API.PictureVO): PictureFormValues => ({
  name: data.name,
  introduction: data.introduction,
  tags: data.tags ? [...data.tags] : [],
})

const loadForm = (item: UploadItem) => {
  const source = item.form
  pictureForm.name = source.name
  pictureForm.introduction = source.introduction
  pictureForm.tags = source.tags ? [...source.tags] : []
}

const persistCurrentForm = () => {
  const item = selectedItem.value
  if (!item || item.status !== 'success') {
    return
  }
  item.form = {
    name: pictureForm.name,
    introduction: pictureForm.introduction,
    tags: pictureForm.tags ? [...pictureForm.tags] : [],
  }
}

const markDirty = () => {
  const item = selectedItem.value
  if (item && item.saved) {
    item.saved = false
  }
}

const selectItem = (item: UploadItem) => {
  if (item.status !== 'success' || !item.picture) {
    return
  }
  if (selectedItem.value && selectedItem.value.uid !== item.uid) {
    persistCurrentForm()
  }
  selectedUid.value = item.uid
  loadForm(item)
}

const createUploadItem = (
  fileName: string,
  data?: API.PictureVO,
  localPreviewUrl?: string,
): UploadItem =>
  reactive({
    uid: nextUid(),
    fileName,
    picture: data,
    status: data ? 'success' : 'uploading',
    localPreviewUrl,
    form: data ? formFromPicture(data) : {},
    saved: false,
  })

// ---------- 上传后轮询多模态分析结果，自动回填简介与标签 ----------
const ANALYSIS_POLL_INTERVAL = 2000
const ANALYSIS_POLL_MAX_ATTEMPTS = 30

const isAnalysisCompleted = (data: API.PictureVO) =>
  (data.aiDescription !== undefined && data.aiDescription !== null) ||
  (data.aiTags !== undefined && data.aiTags !== null)

// 将 AI 分析结果回填到条目与表单。
// force=false：仅在用户尚未填写简介/标签时覆盖；force=true：图片被裁剪/扩图替换后，用新识别结果重写简介与标签。
const applyAnalysisResult = (item: UploadItem, data: API.PictureVO, force = false) => {
  item.picture = { ...(item.picture ?? {}), ...data } as API.PictureVO
  const form = item.form
  if (force) {
    form.introduction = data.introduction ?? ''
    form.tags = data.tags ? [...data.tags] : []
    if (selectedItem.value?.uid === item.uid) {
      pictureForm.introduction = form.introduction
      pictureForm.tags = [...form.tags]
    }
    return
  }
  if (!form.introduction && data.introduction) {
    form.introduction = data.introduction
  }
  if ((!form.tags || form.tags.length === 0) && data.tags?.length) {
    form.tags = [...data.tags]
  }
  if (selectedItem.value?.uid === item.uid) {
    if (!pictureForm.introduction && data.introduction) {
      pictureForm.introduction = data.introduction
    }
    if ((!pictureForm.tags || pictureForm.tags.length === 0) && data.tags?.length) {
      pictureForm.tags = [...data.tags]
    }
  }
}

const pollAnalysisResult = async (item: UploadItem, force = false) => {
  const pictureId = item.picture?.id
  if (!pictureId || !item.picture || (!force && isAnalysisCompleted(item.picture))) {
    return
  }
  for (let attempt = 0; attempt < ANALYSIS_POLL_MAX_ATTEMPTS; attempt++) {
    await new Promise((resolve) => setTimeout(resolve, ANALYSIS_POLL_INTERVAL))
    // 页面已重置或条目被移除时停止轮询
    if (!uploadedItems.value.some((uploaded) => uploaded.uid === item.uid)) {
      return
    }
    try {
      const res = await getPictureVoByIdUsingGet({ id: pictureId })
      if (res.data.code !== 0 || !res.data.data) {
        continue
      }
      const data = res.data.data
      if (isAnalysisCompleted(data)) {
        applyAnalysisResult(item, data, force)
        return
      }
    } catch {
      // 分析尚未完成或网络异常时继续重试
    }
  }
  if (force) {
    message.warning('图片识别暂未完成，简介和标签稍后仍未更新时可手动刷新页面重试')
  }
}

const addUploadedPicture = (
  data: API.PictureVO,
  fileName?: string,
  select = true,
  pollAnalysis = true,
) => {
  if (!data) {
    return
  }
  const item = createUploadItem(data.name || fileName || '未命名图片', data)
  uploadedItems.value.push(item)
  if (select || !selectedUid.value) {
    selectItem(item)
  }
  if (pollAnalysis) {
    void pollAnalysisResult(item)
  }
}

const triggerFilePicker = () => {
  if (!batchUploading.value) {
    fileInputRef.value?.click()
  }
}

const onDragOver = () => {
  if (!batchUploading.value) {
    dragActive.value = true
  }
}

const isAllowedFile = (file: File) =>
  ALLOWED_MIME_TYPES.includes(file.type) || /\.(jpe?g|png|webp)$/i.test(file.name)

const uploadFiles = async (files: File[]) => {
  if (!files.length || batchUploading.value) {
    return
  }
  const validFiles: File[] = []
  files.forEach((file) => {
    if (!isAllowedFile(file)) {
      message.error(`${file.name} 格式不支持，仅支持 JPG / PNG / WEBP`)
      return
    }
    if (file.size > MAX_FILE_SIZE) {
      message.error(`${file.name} 超过 2MB`)
      return
    }
    validFiles.push(file)
  })
  if (!validFiles.length) {
    return
  }

  uploadType.value = 'file'
  batchUploading.value = true
  uploadProgress.done = 0
  uploadProgress.total = validFiles.length
  try {
    for (const file of validFiles) {
      const item = createUploadItem(file.name, undefined, nextPreviewUrl(file))
      uploadedItems.value.push(item)
      try {
        const params: API.PictureUploadRequest = {}
        if (spaceId.value) {
          params.spaceId = spaceId.value
        }
        if (folderId.value) {
          params.folderId = folderId.value
        }
        const res = await uploadPictureUsingPost(params, {}, file)
        if (res.data.code === 0 && res.data.data) {
          const data = res.data.data
          item.picture = data
          item.status = 'success'
          item.fileName = data.name || file.name
          item.form = formFromPicture(data)
          if (!selectedUid.value) {
            selectItem(item)
          }
          void pollAnalysisResult(item)
        } else {
          item.status = 'error'
          item.error = res.data.message || '上传失败'
          message.error(`${file.name} 上传失败：${item.error}`)
        }
      } catch (error: any) {
        item.status = 'error'
        item.error = error?.message || '上传失败'
        message.error(`${file.name} 上传失败：${item.error}`)
      } finally {
        uploadProgress.done += 1
      }
    }
  } finally {
    batchUploading.value = false
  }
}

const onFilesPicked = async (e: Event) => {
  const target = e.target as HTMLInputElement
  const files = Array.from(target.files ?? [])
  target.value = ''
  await uploadFiles(files)
}

const onDropFiles = async (e: DragEvent) => {
  dragActive.value = false
  if (batchUploading.value) {
    return
  }
  await uploadFiles(Array.from(e.dataTransfer?.files ?? []))
}

const onUrlUploaded = (newPicture: API.PictureVO) => {
  addUploadedPicture(newPicture)
}

// 保存成功后清空当前页面，回到空白新增状态
const resetPage = () => {
  uploadedItems.value.forEach((item) => {
    if (item.localPreviewUrl?.startsWith('blob:')) {
      URL.revokeObjectURL(item.localPreviewUrl)
    }
  })
  uploadedItems.value = []
  selectedUid.value = ''
  pictureForm.name = undefined
  pictureForm.introduction = undefined
  pictureForm.tags = []
  // 编辑页进入时去掉 id，保证刷新后仍是空白新增页
  if (route.query?.id) {
    const nextQuery = { ...route.query }
    delete nextQuery.id
    router.replace({ path: route.path, query: nextQuery })
  }
}

const handleSubmit = async (values: any) => {
  const item = selectedItem.value
  const pictureId = item?.picture?.id
  if (!item || !pictureId) {
    message.warning('请先选择一张已上传的图片')
    return
  }
  saving.value = true
  try {
    const res = await editPictureUsingPost({
      id: pictureId,
      name: values.name,
      introduction: values.introduction,
      tags: values.tags,
    })
    if (res.data.code === 0) {
      item.form = {
        name: values.name,
        introduction: values.introduction,
        tags: values.tags ? [...values.tags] : [],
      }
      item.picture = {
        ...item.picture,
        name: values.name,
        introduction: values.introduction,
        tags: values.tags,
      }
      item.fileName = values.name || item.fileName
      item.saved = true
      message.success('保存成功')
      resetPage()
    } else {
      message.error('保存失败，' + res.data.message)
    }
  } catch (error: any) {
    message.error('保存失败：' + (error?.message ?? '网络异常'))
  } finally {
    saving.value = false
  }
}

// 标签选项
const tagOptions = ref<{ value: string; label: string }[]>([])

const getTagCategoryOptions = async () => {
  const res = await listPictureTagCategoryUsingGet()
  if (res.data.code === 0 && res.data.data) {
    tagOptions.value = (res.data.data.tagList ?? []).map((data: string) => ({
      value: data,
      label: data,
    }))
  } else {
    message.error('获取标签列表失败，' + res.data.message)
  }
}

// 回填旧数据
const getOldPicture = async () => {
  const id = route.query?.id ? String(route.query.id) : ''
  if (!id) {
    return
  }
  const res = await getPictureVoByIdUsingGet({ id })
  if (res.data.code === 0 && res.data.data) {
    addUploadedPicture(res.data.data, res.data.data.name, true, false)
  }
}

// 空间信息
const fetchSpace = async () => {
  if (!spaceId.value) {
    return
  }
  const res = await getSpaceVoByIdUsingGet({ id: spaceId.value })
  if (res.data.code === 0 && res.data.data) {
    space.value = res.data.data
  }
}

onMounted(() => {
  getTagCategoryOptions()
  getOldPicture()
})
watchEffect(fetchSpace)

onBeforeUnmount(() => {
  uploadedItems.value.forEach((item) => {
    if (item.localPreviewUrl?.startsWith('blob:')) {
      URL.revokeObjectURL(item.localPreviewUrl)
    }
  })
})

// 编辑器
const imageCropperRef = ref()
const doEditPicture = () => imageCropperRef.value?.openModal()
const updateSelectedPicture = (newPicture: API.PictureVO) => {
  const item = selectedItem.value
  if (!item) {
    return
  }
  item.picture = newPicture
  item.status = 'success'
  item.fileName = newPicture.name || item.fileName
  item.form = {
    name: pictureForm.name ?? newPicture.name,
    introduction: pictureForm.introduction ?? newPicture.introduction,
    tags: pictureForm.tags ? [...pictureForm.tags] : newPicture.tags ? [...newPicture.tags] : [],
  }
  item.saved = false
  // 裁剪 / AI 扩图后图片内容已变化，后端会异步重新识别并覆盖简介与标签
  message.info('图片已更新，正在重新识别图片简介和标签…')
  void pollAnalysisResult(item, true)
}
const onCropSuccess = (newPicture: API.PictureVO) => {
  updateSelectedPicture(newPicture)
}

const imageOutPaintingRef = ref()
const doImagePainting = () => imageOutPaintingRef.value?.openModal()
const onImageOutPaintingSuccess = (newPicture: API.PictureVO) => {
  updateSelectedPicture(newPicture)
}
</script>

<style scoped>
.space-hint {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding: 8px 14px;
  margin-bottom: var(--gap-3);
  border-radius: var(--r-pill);
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line-glass);
  font-size: 13px;
}

.space-hint__text {
  color: var(--ink-3);
}

.upload-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(320px, 0.85fr);
  gap: var(--gap-4);
  align-items: start;
}

/* 上传面板 */
.upload-panel {
  padding: 18px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.upload-panel__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}

.seg {
  display: inline-flex;
  padding: 4px;
  gap: 4px;
  border-radius: var(--r-pill);
  background: rgba(19, 26, 66, 0.05);
}

.seg__item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 16px;
  border: 0;
  border-radius: var(--r-pill);
  background: transparent;
  color: var(--ink-3);
  font-size: 13px;
  font-weight: 650;
  cursor: pointer;
  transition: all var(--dur-2) var(--ease);
}

.seg__item:hover {
  color: var(--brand-ink);
}

.seg__item.is-active {
  background: #fff;
  color: var(--brand-ink);
  box-shadow: 0 8px 18px -12px rgba(28, 26, 80, 0.6);
}

.upload-panel__hint {
  font-size: 12px;
  color: var(--ink-4);
}

/* 批量上传区 */
.batch-dropzone {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 28px 16px;
  border: 1px dashed rgba(52, 125, 112, 0.36);
  border-radius: var(--r-m);
  background: linear-gradient(160deg, #fffefa, rgba(52, 125, 112, 0.06));
  text-align: center;
  cursor: pointer;
  transition: all var(--dur-2) var(--ease);
}

.batch-dropzone:hover,
.batch-dropzone.is-active {
  border-color: var(--brand-1);
  background: linear-gradient(160deg, #fffefa, rgba(139, 195, 180, 0.12));
  box-shadow: 0 0 0 4px rgba(139, 195, 180, 0.12);
}

.batch-dropzone.is-uploading {
  cursor: wait;
  opacity: 0.78;
}

.batch-dropzone__icon {
  width: 54px;
  height: 54px;
  display: grid;
  place-items: center;
  border-radius: 3px;
  background: var(--grad-brand-soft);
  color: var(--brand-1);
  font-size: 24px;
}

.batch-dropzone__title {
  font-size: 14px;
  font-weight: 750;
  color: var(--ink-1);
}

.batch-dropzone__desc {
  max-width: 420px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--ink-4);
}

/* 上传目录列表 */
.uploaded-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 0;
}

.uploaded-list__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.uploaded-list__count {
  font-size: 12px;
  color: var(--ink-4);
}

.uploaded-list__empty {
  padding: 18px 14px;
  border: 1px dashed var(--line-strong);
  border-radius: var(--r-m);
  text-align: center;
  font-size: 12.5px;
  color: var(--ink-4);
}

.uploaded-list__items {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 420px;
  overflow-y: auto;
  padding-right: 2px;
}

.uploaded-item {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 8px 10px;
  border: 1px solid var(--line);
  border-radius: var(--r-m);
  background: #fff;
  text-align: left;
  cursor: pointer;
  transition: all var(--dur-2) var(--ease);
}

.uploaded-item:hover {
  border-color: rgba(52, 125, 112, 0.4);
  background: rgba(52, 125, 112, 0.04);
}

.uploaded-item.is-active {
  border-color: var(--brand-1);
  background: var(--grad-brand-soft);
  box-shadow: inset 0 0 0 1px rgba(52, 125, 112, 0.18);
}

.uploaded-item.is-error {
  cursor: not-allowed;
  border-color: rgba(220, 38, 38, 0.25);
  background: rgba(220, 38, 38, 0.04);
}

.uploaded-item__thumb {
  width: 48px;
  height: 48px;
  flex: none;
  display: grid;
  place-items: center;
  overflow: hidden;
  border-radius: 3px;
  background: rgba(19, 26, 66, 0.05);
  color: var(--ink-3);
  font-size: 18px;
}

.uploaded-item__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.uploaded-item__body {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: 1;
  min-width: 0;
}

.uploaded-item__body b {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  color: var(--ink-1);
}

.uploaded-item__body small {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 11px;
  color: var(--ink-4);
}

.uploaded-item__status {
  flex: none;
  font-size: 14px;
  color: var(--brand-1);
}

.uploaded-item__status--error {
  color: #dc2626;
}

.uploaded-item__status--ok {
  color: #15803d;
}

.edit-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  justify-content: center;
}

.detail-preview {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 10px;
  overflow: hidden;
  border-radius: var(--r-m);
  border: 1px solid var(--line);
  background: rgba(19, 26, 66, 0.03);
}

.detail-preview img {
  max-width: 100%;
  max-height: 300px;
  border-radius: 2px;
  object-fit: contain;
}

/* 表单面板 */
.form-panel {
  padding: 22px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.form-panel__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.form-status {
  padding: 2px 10px;
  border-radius: 2px;
  background: rgba(22, 163, 74, 0.12);
  color: #15803d;
  font-size: 11px;
  font-weight: 700;
}

.submit-btn {
  margin-top: 4px;
}

.form-empty {
  display: grid;
  place-items: center;
  gap: 6px;
  padding: 40px 16px;
  text-align: center;
  border-radius: var(--r-m);
  border: 1px dashed var(--line-strong);
  color: var(--ink-3);
  font-size: 12.5px;
}

.form-empty__icon {
  width: 54px;
  height: 54px;
  display: grid;
  place-items: center;
  border-radius: 3px;
  background: var(--grad-brand-soft);
  color: var(--brand-1);
  font-size: 22px;
  margin-bottom: 4px;
}

.form-empty b {
  color: var(--ink-1);
  font-size: 13.5px;
}

.preview-meta {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
  padding-top: 14px;
  border-top: 1px dashed var(--line-strong);
}

.preview-meta__item {
  display: flex;
  flex-direction: column;
  gap: 2px;
  font-size: 11px;
  color: var(--ink-4);
}

.preview-meta__item b {
  font-size: 13px;
  color: var(--ink-1);
  font-variant-numeric: tabular-nums;
}

@media (max-width: 960px) {
  .upload-layout {
    grid-template-columns: 1fr;
  }
}
</style>
