<template>
  <div ref="mountNode" class="landing-react-mount" />
</template>

<script setup lang="ts">
import { createElement } from 'react'
import { createRoot, type Root } from 'react-dom/client'
import { onMounted, onUnmounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useLoginUserStore } from '@/stores/useLoginUserStore'
import LandingPage from '../../react-ui/LandingPage'

const mountNode = ref<HTMLElement>()
let root: Root | undefined
const router = useRouter()
const user = useLoginUserStore()

function renderLanding() {
  root?.render(createElement(LandingPage, {
    loggedIn: Boolean(user.loginUser.id),
    userName: user.loginUser.userName || '',
    onNavigate: (path: string) => router.push(path),
  }))
}
onMounted(() => {
  if (!mountNode.value) return
  root = createRoot(mountNode.value)
  renderLanding()
})
watch(() => [user.loginUser.id, user.loginUser.userName], renderLanding)

onUnmounted(() => root?.unmount())
</script>

<style scoped>
.landing-react-mount { min-height: 100vh; }
</style>
