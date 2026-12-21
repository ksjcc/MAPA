<template>
  <div id="addPictureBatchPage" class="page page--narrow">
    <PageHeader
      eyebrow="批量入库"
      :title="'批量抓取图片'"
      subtitle="输入主题并选择数量，快速把相关图片收藏到图库，适合一次补充多份灵感素材。"
    >
      <template #actions>
        <a-button @click="router.push('/gallery')">
          <template #icon><PictureOutlined /></template>
          返回图库
        </a-button>
      </template>
    </PageHeader>

    <div class="batch-layout">
      <section class="panel batch-form">
        <div class="section-title">抓取配置</div>
        <a-form name="formData" layout="vertical" :model="formData" @finish="handleSubmit" class="form">
          <a-form-item name="searchText" label="关键词" :rules="[{ required: true, message: '请输入抓取关键词' }]">
            <a-input v-model:value="formData.searchText" size="large" placeholder="例如：秋日咖啡" allow-clear />
          </a-form-item>

          <a-form-item name="count" label="抓取数量">
            <div class="count-row">
              <a-form-item-rest>
                <a-slider v-model:value="formData.count" :min="1" :max="30" class="count-slider" />
              </a-form-item-rest>
              <a-input-number v-model:value="formData.count" :min="1" :max="30" class="count-input" />
            </div>
          </a-form-item>

          <a-form-item name="namePrefix" label="名称前缀">
            <a-input
              v-model:value="formData.namePrefix"
              size="large"
              placeholder="例如：秋日咖啡，会自动补充序号"
              allow-clear
            />
          </a-form-item>

          <div class="form-actions">
            <a-button type="primary" size="large" html-type="submit" :loading="loading" block>
              <template #icon><ThunderboltOutlined /></template>
              {{ loading ? '正在抓取，请稍候…' : '开始抓取' }}
            </a-button>
          </div>
        </a-form>

        <transition name="fade">
          <div v-if="loading" class="progress-tip">
            <a-spin size="small" />
            <span>正在下载与转存，单次最多 30 张，请勿关闭页面</span>
          </div>
        </transition>
      </section>

      <aside class="panel batch-info">
        <div class="section-title">执行流程</div>
        <ol class="steps">
          <li>
            <span class="steps__index">1</span>
            <div>
              <b>寻找相关图片</b>
              <span>根据你输入的主题挑选图片</span>
            </div>
          </li>
          <li>
            <span class="steps__index">2</span>
            <div>
              <b>保存到图库</b>
              <span>将选中的图片收藏到你的图库</span>
            </div>
          </li>
          <li>
            <span class="steps__index">3</span>
            <div>
              <b>写入图库</b>
              <span>整理图片信息，方便后续浏览和查找</span>
            </div>
          </li>
        </ol>
        <div class="batch-info__tip">
          <InfoCircleOutlined />
          抓取失败的单张图片会被跳过，不影响其余图片入库。
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import {
  InfoCircleOutlined,
  PictureOutlined,
  ThunderboltOutlined,
} from '@ant-design/icons-vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import { uploadPictureByBatchUsingPost } from '@/api/pictureController.ts'

const formData = reactive<API.PictureUploadByBatchRequest>({
  count: 10,
})
const loading = ref(false)
const router = useRouter()

const handleSubmit = async () => {
  loading.value = true
  const res = await uploadPictureByBatchUsingPost({ ...formData })
  if (res.data.code === 0 && res.data.data) {
    message.success(`抓取成功，共 ${res.data.data} 张`)
    router.push('/gallery')
  } else {
    message.error('抓取失败，' + res.data.message)
  }
  loading.value = false
}
</script>

<style scoped>
.batch-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(0, 0.85fr);
  gap: var(--gap-4);
  align-items: start;
}

.batch-form {
  padding: 24px;
}

.form {
  margin-top: 14px;
}

.count-row {
  display: flex;
  align-items: center;
  gap: 18px;
}

.count-slider {
  flex: 1;
}

.count-input {
  width: 88px;
  flex: none;
}

.form-actions {
  margin-top: 6px;
}

.progress-tip {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 14px;
  padding: 10px 12px;
  border-radius: var(--r-s);
  background: rgba(216, 201, 154, 0.2);
  border: 1px solid rgba(210, 181, 98, 0.36);
  color: var(--brand-ink);
  font-size: 12.5px;
}

/* 流程说明 */
.batch-info {
  padding: 24px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.steps {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.steps li {
  display: flex;
  gap: 12px;
  align-items: flex-start;
}

.steps__index {
  width: 26px;
  height: 26px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 9px;
  background: var(--grad-brand-soft);
  color: var(--brand-ink);
  font-size: 12px;
  font-weight: 800;
}

.steps b {
  display: block;
  font-size: 13px;
  color: var(--ink-1);
}

.steps span:not(.steps__index) {
  font-size: 11.5px;
  line-height: 1.6;
  color: var(--ink-3);
}

.batch-info__tip {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  margin-top: 4px;
  padding: 11px 12px;
  border-radius: var(--r-s);
  background: rgba(19, 26, 66, 0.03);
  border: 1px dashed var(--line-strong);
  font-size: 11.5px;
  line-height: 1.6;
  color: var(--ink-3);
}

@media (max-width: 960px) {
  .batch-layout {
    grid-template-columns: 1fr;
  }
}
</style>
