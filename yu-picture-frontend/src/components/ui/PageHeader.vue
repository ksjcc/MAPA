<template>
  <div class="page-head fade-up">
    <div class="page-head__main">
      <div v-if="eyebrow" class="eyebrow">
        <span class="eyebrow__dot" />
        {{ eyebrow }}
      </div>
      <h1 class="page-head__title">
        <slot name="title">{{ title }}</slot>
      </h1>
      <p v-if="subtitle || $slots.subtitle" class="page-head__sub">
        <slot name="subtitle">{{ subtitle }}</slot>
      </p>
    </div>
    <div v-if="$slots.actions" class="page-head__actions">
      <slot name="actions" />
    </div>
  </div>
</template>

<script setup lang="ts">
interface Props {
  title?: string
  subtitle?: string
  eyebrow?: string
}

withDefaults(defineProps<Props>(), {
  title: '',
  subtitle: '',
  eyebrow: '',
})
</script>

<style scoped>
.page-head {
  margin-bottom: var(--gap-4);
}

.page-head__main {
  min-width: 0;
}

.eyebrow {
  margin-bottom: 12px;
}

.eyebrow__dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--grad-brand);
  box-shadow: 0 0 0 2px rgba(52, 125, 112, 0.16);
}

.page-head__title {
  font-size: clamp(25px, 2.6vw, 36px);
  font-weight: 800;
  letter-spacing: -0.035em;
  line-height: 1.16;
}

.page-head__sub {
  margin-top: 10px;
  color: var(--ink-3);
  font-size: 14px;
  max-width: 780px;
}

.page-head__actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
</style>
