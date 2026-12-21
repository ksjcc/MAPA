<template>
  <svg
    class="brand-logo"
    :width="size"
    :height="size"
    viewBox="0 0 48 48"
    fill="none"
    role="img"
    aria-label="云图库"
  >
    <rect width="48" height="48" rx="13" fill="#252536" />
    <rect
      x="10.5"
      y="13.5"
      width="27"
      height="21"
      rx="6.5"
      stroke="#ffffff"
      stroke-width="2.1"
      stroke-linejoin="round"
    />
    <circle cx="18.5" cy="20.5" r="2.3" fill="#ffffff" />
    <path
      d="M12 31.6l7.6-6.9a2 2 0 0 1 2.7 0l4.3 4 2.6-2.3a2 2 0 0 1 2.7.05l4.1 3.9"
      stroke="#ffffff"
      stroke-width="2.1"
      stroke-linecap="round"
      stroke-linejoin="round"
    />
    <path
      d="M36.5 9.2l1.1 2.6 2.6 1.1-2.6 1.1-1.1 2.6-1.1-2.6-2.6-1.1 2.6-1.1 1.1-2.6z"
      fill="#bcaffc"
      fill-opacity="0.95"
    />
  </svg>
</template>

<script setup lang="ts">
/** Gallery mark in mineral green and muted brass. */
withDefaults(defineProps<{ size?: number }>(), { size: 40 })

</script>

<style scoped>
.brand-logo {
  display: block;
  filter: none;
  flex: none;
}
</style>
