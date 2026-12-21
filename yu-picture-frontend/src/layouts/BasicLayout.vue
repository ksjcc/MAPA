<template>
  <div id="basicLayout" class="layout" :class="{ 'layout--auth': isAuthLayout, 'layout--landing': isLandingLayout, 'layout--workspace': isWorkspaceLayout }">
    <!-- 登录 / 注册：整屏布局，无干扰 -->
    <template v-if="isAuthLayout">
      <router-view v-slot="{ Component }">
        <transition name="page" mode="out-in">
          <component :is="Component" />
        </transition>
      </router-view>
    </template>

    <template v-else-if="isLandingLayout">
      <router-view />
    </template>

    <template v-else>
      <GlobalHeader />

      <div class="layout__body" :class="{ 'layout__body--workspace': isWorkspaceLayout }">
        <GlobalSider v-if="showSider" />
        <ResizableGalleryLayout
          v-if="isWorkspaceLayout"
          :key="String(route.params.id)"
          class="layout__main workspace-layout"
          :space-id="String(route.params.id)"
        >
          <main class="layout__main workspace-page">
            <router-view v-slot="{ Component }">
              <transition name="page" mode="out-in">
                <component :is="Component" :key="route.path" />
              </transition>
            </router-view>
            <footer class="site-footer">
              <div class="site-footer__inner">
                <div class="site-footer__brand">
                  <BrandLogo :size="26" />
                  <div><div class="site-footer__name">云图库 · YunPicture</div><div class="site-footer__slogan">灵感随时归档，素材轻松找到</div></div>
                </div>
                <span class="site-footer__copy">© {{ year }} 云图库 · 让好图片更容易找到</span>
              </div>
            </footer>
          </main>
        </ResizableGalleryLayout>
        <main v-else class="layout__main">
          <router-view v-slot="{ Component }">
            <transition name="page" mode="out-in">
              <component :is="Component" :key="route.path" />
            </transition>
          </router-view>

          <footer class="site-footer">
            <div class="site-footer__inner">
              <div class="site-footer__brand">
                <BrandLogo :size="26" />
                <div>
                  <div class="site-footer__name">云图库 · YunPicture</div>
                  <div class="site-footer__slogan">灵感随时归档，素材轻松找到</div>
                </div>
              </div>
              <div class="site-footer__meta">
                <span class="site-footer__copy">© {{ year }} 云图库 · 让好图片更容易找到</span>
              </div>
            </div>
          </footer>
        </main>
      </div>

      <transition name="fade-in">
        <button v-show="showBackTop" class="back-top" type="button" @click="scrollTop">
          <VerticalAlignTopOutlined />
        </button>
      </transition>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { VerticalAlignTopOutlined } from '@ant-design/icons-vue'
import GlobalHeader from '@/components/GlobalHeader.vue'
import GlobalSider from '@/components/GlobalSider.vue'
import BrandLogo from '@/components/ui/BrandLogo.vue'
import ResizableGalleryLayout from '@/components/workspace/ResizableGalleryLayout.vue'
import { useLoginUserStore } from '@/stores/useLoginUserStore.ts'

const route = useRoute()
const loginUserStore = useLoginUserStore()

const year = new Date().getFullYear()

// 整屏布局（登录、注册）
const isAuthLayout = computed(() => route.meta?.layout === 'auth')
const isLandingLayout = computed(() => route.meta?.layout === 'landing')
const isWorkspaceLayout = computed(() => /^\/space\/[^/]+$/.test(route.path) && Boolean(loginUserStore.loginUser.id))

// 登录后才显示空间工作台侧栏（成员管理、团队空间等）
const showSider = computed(() => {
  if (!loginUserStore.loginUser.id) {
    return false
  }
  return !route.path.startsWith('/spaceUserManage')
})

// 回到顶部
const showBackTop = ref(false)
const onScroll = () => {
  showBackTop.value = window.scrollY > 520
}
const scrollTop = () => {
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

onMounted(() => window.addEventListener('scroll', onScroll, { passive: true }))
onBeforeUnmount(() => window.removeEventListener('scroll', onScroll))
</script>

<style scoped>
.layout {
  display: flex;
  flex-direction: column;
  height: 100vh;
  min-height: 0;
  overflow: hidden;
}

.layout--auth,
.layout--landing {
  height: auto;
  min-height: 100vh;
  overflow: visible;
}

.layout--auth {
  min-height: 100vh;
}

.layout__body {
  flex: 1;
  min-height: 0;
  display: flex;
  align-items: stretch;
  gap: var(--gap-4);
  width: 100%;
  max-width: 1520px;
  margin: 0 auto;
  padding: 14px 24px;
  overflow: hidden;
}

.layout__main {
  flex: 1;
  min-width: 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.site-footer {
  display: none;
  margin: var(--gap-5) 0 var(--gap-4);
  padding: var(--gap-4) var(--gap-4);
  border-radius: var(--r-l);
  background: transparent;
  border: 0;
  border-top: 1px solid var(--color-hairline-soft);
  border-radius: 0;
  box-shadow: none;
}

.site-footer__inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--gap-3);
  flex-wrap: wrap;
}

.site-footer__brand {
  display: flex;
  align-items: center;
  gap: 12px;
}

.site-footer__name {
  font-weight: 750;
  color: var(--ink-1);
  font-size: 14px;
  letter-spacing: -0.01em;
}

.site-footer__slogan {
  font-size: 12px;
  color: var(--ink-3);
}

.site-footer__meta {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.site-footer__copy {
  font-size: 12px;
  color: var(--ink-4);
  margin-left: 6px;
}

.back-top {
  position: fixed;
  right: 26px;
  bottom: 30px;
  width: 46px;
  height: 46px;
  display: grid;
  place-items: center;
  border: 0;
  border-radius: var(--r-pill);
  background: var(--color-primary);
  color: var(--brand-ink);
  font-size: 18px;
  cursor: pointer;
  box-shadow: none;
  transition: transform var(--dur-2) var(--ease), box-shadow var(--dur-2) var(--ease);
  z-index: 30;
}

.back-top:hover {
  transform: translateY(-3px);
  box-shadow: none;
  color: #fff;
}

.site-footer {
  margin-top: 44px;
  padding: 22px 4px;
  border-top-color: var(--color-hairline);
}

.back-top {
  background: #245f55;
  color: #fffefa;
  border-radius: 3px;
  box-shadow: 0 6px 18px rgba(36, 95, 85, 0.18);
}

.back-top:hover { background: #347d70; color: #fffefa; }

@media (max-width: 1024px) {
  .layout__body {
    padding: 10px 12px;
  }
}

@media (max-width: 640px) {
  .layout__body { padding: 8px 8px; }
  .site-footer {
    margin-top: var(--gap-4);
  }
}

.layout--landing { min-height: 100vh; background: #fff; }
.layout__body--workspace {
  align-items: stretch;
  gap: 14px;
  width: 100%;
  max-width: none;
  min-height: 0;
  padding: 14px 18px;
}
.workspace-layout { height: 100%; min-height: 0; }
.workspace-page { min-height: 0; height: 100%; overflow: hidden; }

@media (max-width: 900px) {
  .layout__body--workspace { padding: 10px; }
}
</style>
