<template>
  <div class="gallery-react-mount">
    <div ref="mountNode" class="gallery-react-host" />
    <Teleport v-if="ready" :to="`#gallery-workspace-main-${spaceId}`">
      <slot />
    </Teleport>
  </div>
</template>

<script setup lang="ts">
import { createElement } from 'react'
import { createRoot, type Root } from 'react-dom/client'
import { onMounted, onUnmounted, ref, watch } from 'vue'
import WorkspaceChrome from '../../../react-ui/WorkspaceChrome'

const props = defineProps<{ spaceId: string }>()
const mountNode = ref<HTMLElement>()
const ready = ref(false)
let root: Root | undefined

function renderChrome() {
  root?.render(
    createElement(WorkspaceChrome, {
      spaceId: props.spaceId,
      onReady: () => {
        ready.value = true
      },
    }),
  )
}

onMounted(() => {
  if (!mountNode.value) return
  root = createRoot(mountNode.value)
  renderChrome()
})

watch(() => props.spaceId, renderChrome)

onUnmounted(() => {
  root?.unmount()
  root = undefined
})
</script>

<style scoped>
/* 单根节点：父级传入的 layout__main / workspace-layout class 才能正确继承 */
.gallery-react-mount {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
}

.gallery-react-host {
  display: flex;
  flex: 1;
  flex-direction: column;
  width: 100%;
  min-width: 0;
  min-height: 0;
}
</style>
