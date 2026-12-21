<template>
  <a-modal
    v-model:open="visible"
    title="批量编辑图片"
    :footer="null"
    centered
    @cancel="closeModal"
  >
    <div class="batch-edit">
      <div class="batch-edit__tip">
        <InfoCircleOutlined />
        只对当前页的 {{ pictureList?.length ?? 0 }} 张图片生效
      </div>
      <a-form name="formData" layout="vertical" :model="formData" @finish="handleSubmit">
        <a-form-item name="tags" label="统一标签">
          <a-select
            v-model:value="formData.tags"
            mode="tags"
            placeholder="回车创建标签"
            :options="tagOptions"
            allow-clear
          />
        </a-form-item>
        <a-form-item name="nameRule" label="命名规则">
          <a-input
            v-model:value="formData.nameRule"
            placeholder="例如：素材-{序号}，{序号} 会按顺序替换"
            allow-clear
          />
        </a-form-item>
        <div class="batch-edit__actions">
          <a-button @click="closeModal">取消</a-button>
          <a-button type="primary" html-type="submit">应用修改</a-button>
        </div>
      </a-form>
    </div>
  </a-modal>
</template>
<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { InfoCircleOutlined } from '@ant-design/icons-vue'
import {
  editPictureByBatchUsingPost,
  listPictureTagCategoryUsingGet,
} from '@/api/pictureController.ts'

interface Props {
  pictureList: API.PictureVO[]
  spaceId: number | string
  onSuccess: () => void
}

const props = defineProps<Props>()

const visible = ref(false)

const openModal = () => {
  visible.value = true
}

const closeModal = () => {
  visible.value = false
}

defineExpose({ openModal })

const formData = reactive<API.PictureEditByBatchRequest>({
  tags: [],
  nameRule: '',
})

const handleSubmit = async (values: any) => {
  if (!props.pictureList) {
    return
  }
  const res = await editPictureByBatchUsingPost({
    pictureIdList: props.pictureList.map((picture) => picture.id),
    spaceId: props.spaceId,
    ...values,
  })
  if (res.data.code === 0 && res.data.data) {
    message.success('批量编辑成功')
    closeModal()
    props.onSuccess?.()
  } else {
    message.error('批量编辑失败，' + res.data.message)
  }
}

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

onMounted(getTagCategoryOptions)
</script>

<style scoped>
.batch-edit__tip {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 9px 12px;
  margin-bottom: 14px;
  border-radius: var(--r-s);
  background: rgba(52, 125, 112, 0.08);
  border: 1px solid rgba(52, 125, 112, 0.2);
  color: var(--brand-ink);
  font-size: 12.5px;
  font-weight: 600;
}

.batch-edit__actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 4px;
}
</style>
