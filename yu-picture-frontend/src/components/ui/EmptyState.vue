<template>
  <span class="empty-state fade-up" :style="{ padding: compact ? '32px 16px' : undefined }">
    <span class="empty-state__icon">
      <slot name="icon">
        <PictureOutlined />
      </slot>
    </span>
    <span class="empty-state__title">{{ title }}</span>
    <span v-if="description" class="empty-state__desc">{{ description }}</span>
    <div v-if="$slots.action" class="empty-state__action">
      <slot name="action" />
    </div>
  </span>
</template>

<script setup lang="ts">
import { PictureOutlined } from '@ant-design/icons-vue'

interface Props {
  title?: string
  description?: string
  compact?: boolean
}

withDefaults(defineProps<Props>(), {
  title: '暂无数据',
  description: '',
  compact: false,
})
</script>

<style scoped>
.empty-state {
  width: 100%;
}

.empty-state__title {
  font-weight: 700;
  color: var(--ink-1);
  font-size: 15px;
}

.empty-state__desc {
  font-size: 13px;
  color: var(--ink-3);
  max-width: 420px;
}

.empty-state__action {
  margin-top: 6px;
}
</style>
