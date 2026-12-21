<template>
  <a-modal v-model:open="visible" :title="title" :footer="null" centered @cancel="closeModal">
    <div class="share">
      <div class="share__qr">
        <a-qrcode :value="link" :size="168" />
        <span class="share__qr-tip">手机扫码查看</span>
      </div>
      <div class="share__info">
        <div class="share__label">分享链接</div>
        <div class="share__link">
          <a-typography-link copyable :ellipsis="{ tooltip: link }">{{ link }}</a-typography-link>
        </div>
        <div class="share__actions">
          <a-button type="primary" @click="doCopy">
            <template #icon><CopyOutlined /></template>
            复制链接
          </a-button>
          <a-button :href="`https://service.weibo.com/share/share.php?url=${encodeURIComponent(link)}`" target="_blank">
            <template #icon><ShareAltOutlined /></template>
            分享出去
          </a-button>
        </div>
        <div class="share__tips">任何拿到链接的人都可以浏览这张图片</div>
      </div>
    </div>
  </a-modal>
</template>
<script lang="ts" setup>
import { ref } from 'vue'
import { message } from 'ant-design-vue'
import { CopyOutlined, ShareAltOutlined } from '@ant-design/icons-vue'

interface Props {
  title?: string
  link: string
}

const props = withDefaults(defineProps<Props>(), {
  title: '分享图片',
  link: '',
})

const visible = ref(false)

const openModal = () => {
  visible.value = true
}

const closeModal = () => {
  visible.value = false
}

// 复制链接
const doCopy = async () => {
  try {
    await navigator.clipboard.writeText(props.link)
    message.success('链接已复制')
  } catch {
    message.info('请手动复制链接')
  }
}

defineExpose({ openModal })
</script>

<style scoped>
.share {
  display: flex;
  gap: 22px;
  align-items: flex-start;
  padding-top: 4px;
}

.share__qr {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 12px;
  border-radius: var(--r-m);
  background: rgba(19, 26, 66, 0.03);
  border: 1px solid var(--line-glass);
  flex: none;
}

.share__qr-tip {
  font-size: 11.5px;
  color: var(--ink-4);
  font-weight: 600;
}

.share__info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.share__label {
  font-size: 11.5px;
  font-weight: 700;
  color: var(--ink-4);
  letter-spacing: 0.06em;
}

.share__link {
  padding: 10px 12px;
  border-radius: var(--r-s);
  background: rgba(52, 125, 112, 0.07);
  border: 1px dashed rgba(52, 125, 112, 0.28);
  font-size: 12.5px;
  word-break: break-all;
}

.share__actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.share__tips {
  font-size: 11.5px;
  color: var(--ink-4);
}

@media (max-width: 560px) {
  .share {
    flex-direction: column;
    align-items: center;
  }
}
</style>
