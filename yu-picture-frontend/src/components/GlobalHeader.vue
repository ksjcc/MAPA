<template>
  <header class="site-header">
    <div class="site-header__inner">
      <!-- 品牌 -->
      <router-link to="/" class="brand">
        <BrandLogo :size="40" />
        <span class="brand__text">
          <span class="brand__name">云图库</span>
          <span class="brand__tag">YUN PICTURE</span>
        </span>
      </router-link>

      <!-- 主导航 -->
      <nav class="nav">
        <router-link
          v-for="item in navItems"
          :key="item.path"
          :to="item.path"
          class="nav__item"
          :class="{ 'is-active': isActive(item.path) }"
        >
          <component :is="item.icon" class="nav__icon" />
          <span>{{ item.label }}</span>
          <span v-if="item.badge" class="nav__badge">{{ item.badge }}</span>
        </router-link>

        <a-dropdown v-if="isAdmin" placement="bottom">
          <span class="nav__item nav__item--more" :class="{ 'is-active': route.path.startsWith('/admin') }">
            <AppstoreOutlined class="nav__icon" />
            <span>管理后台</span>
            <DownOutlined class="nav__caret" />
          </span>
          <template #overlay>
            <a-menu @click="onAdminMenuClick">
              <a-menu-item key="/admin/userManage">
                <UserOutlined />
                <span style="margin-left: 8px">用户管理</span>
              </a-menu-item>
              <a-menu-item key="/admin/pictureManage">
                <PictureOutlined />
                <span style="margin-left: 8px">图片管理</span>
              </a-menu-item>
              <a-menu-item key="/admin/spaceManage">
                <AppstoreOutlined />
                <span style="margin-left: 8px">空间管理</span>
              </a-menu-item>
              <a-menu-divider />
              <a-menu-item key="/space_analyze?queryAll=1">
                <BarChartOutlined />
                <span style="margin-left: 8px">全站数据分析</span>
              </a-menu-item>
            </a-menu>
          </template>
        </a-dropdown>
      </nav>

      <!-- 右侧操作区 -->
      <div class="actions">
        <template v-if="loginUserStore.loginUser.id">
          <a-dropdown placement="bottomRight">
            <span class="user">
              <span class="user__ring">
                <a-avatar :size="34" :src="loginUserStore.loginUser.userAvatar">
                  {{ (loginUserStore.loginUser.userName ?? '云').slice(0, 1) }}
                </a-avatar>
              </span>
              <span class="user__name">{{ loginUserStore.loginUser.userName ?? '无名' }}</span>
              <DownOutlined class="user__caret" />
            </span>
            <template #overlay>
              <a-menu @click="onUserMenuClick">
                <a-menu-item key="/my_space">
                  <UserOutlined />
                  <span style="margin-left: 8px">我的空间</span>
                </a-menu-item>
                <a-menu-item key="/add_picture">
                  <PlusOutlined />
                  <span style="margin-left: 8px">创建图片</span>
                </a-menu-item>
                <a-menu-item v-if="isAdmin" key="/space_analyze?queryAll=1">
                  <BarChartOutlined />
                  <span style="margin-left: 8px">空间分析</span>
                </a-menu-item>
                <a-menu-divider />
                <a-menu-item key="logout" danger>
                  <LogoutOutlined />
                  <span style="margin-left: 8px">退出登录</span>
                </a-menu-item>
              </a-menu>
            </template>
          </a-dropdown>
        </template>
        <template v-else>
          <a-button type="text" class="login-btn" @click="router.push('/user/login')">登录</a-button>
          <a-button type="primary" ghost @click="router.push('/user/register')">免费注册</a-button>
        </template>

        <!-- 移动端导航 -->
        <a-dropdown placement="bottomRight" class="mobile-nav">
          <a-button type="text" class="mobile-nav__trigger">
            <MenuOutlined />
          </a-button>
          <template #overlay>
            <a-menu @click="onMobileMenuClick">
              <a-menu-item v-for="item in navItems" :key="item.path">{{ item.label }}</a-menu-item>
              <a-menu-divider v-if="isAdmin" />
              <a-menu-item v-if="isAdmin" key="/admin/userManage">用户管理</a-menu-item>
              <a-menu-item v-if="isAdmin" key="/admin/pictureManage">图片管理</a-menu-item>
              <a-menu-item v-if="isAdmin" key="/admin/spaceManage">空间管理</a-menu-item>
            </a-menu>
          </template>
        </a-dropdown>
      </div>
    </div>
  </header>
</template>

<script lang="ts" setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import {
  AppstoreOutlined,
  BarChartOutlined,
  BookOutlined,
  DownOutlined,
  HomeOutlined,
  LogoutOutlined,
  MenuOutlined,
  MessageOutlined,
  PictureOutlined,
  PlusOutlined,
  UserOutlined,
} from '@ant-design/icons-vue'
import BrandLogo from '@/components/ui/BrandLogo.vue'
import { useLoginUserStore } from '@/stores/useLoginUserStore.ts'
import { userLogoutUsingPost } from '@/api/userController.ts'

const router = useRouter()
const route = useRoute()
const loginUserStore = useLoginUserStore()

const navItems = [
  { path: '/gallery', label: '公共图库', icon: HomeOutlined },
  { path: '/assistant', label: '智能助手', icon: MessageOutlined, badge: 'AI' },
  { path: '/design-plan', label: '设计方案库', icon: BookOutlined },
]

const isAdmin = computed(() => loginUserStore.loginUser.userRole === 'admin')

const isActive = (path: string) => {
  if (path === '/') {
    return route.path === '/'
  }
  return route.path.startsWith(path)
}

const onAdminMenuClick = (info: { key?: string | number }) => {
  const key = String(info?.key ?? '')
  if (key.startsWith('/space_analyze')) {
    window.open(key, '_blank')
    return
  }
  router.push(key)
}

const onUserMenuClick = async (info: { key?: string | number }) => {
  const key = String(info?.key ?? '')
  if (key === 'logout') {
    const res = await userLogoutUsingPost()
    if (res.data.code === 0) {
      loginUserStore.setLoginUser({ userName: '未登录' })
      message.success('已退出登录')
      await router.push('/user/login')
    } else {
      message.error('退出登录失败，' + res.data.message)
    }
    return
  }
  if (key.startsWith('/space_analyze')) {
    window.open(key, '_blank')
    return
  }
  router.push(key)
}

const onMobileMenuClick = (info: { key?: string | number }) => {
  router.push(String(info?.key ?? '/'))
}
</script>

<style scoped>
.site-header {
  position: sticky;
  top: 0;
  z-index: 40;
  background: var(--color-canvas);
  border-bottom: 1px solid var(--color-hairline-soft);
}

.site-header__inner {
  display: flex;
  align-items: center;
  gap: var(--gap-2);
  height: var(--header-h);
  max-width: var(--page-max);
  margin: 0 auto;
  padding: 0 var(--gap-4);
}

/* ---------- 品牌 ---------- */
.brand {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: none;
  text-decoration: none;
  transition: transform var(--dur-2) var(--ease);
}

.brand:hover {
  transform: translateY(-1px);
}

.brand__text {
  display: flex;
  flex-direction: column;
  line-height: 1.15;
}

.brand__name {
  font-size: 18px;
  font-weight: 800;
  letter-spacing: -0.03em;
  color: var(--color-ink);
}

.brand__tag {
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.12em;
  color: var(--color-mute);
}

/* ---------- 导航 ---------- */
.nav {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-left: 10px;
  flex: 1;
  min-width: 0;
}

.nav__item {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 10px 14px;
  border-radius: var(--r-m);
  color: var(--color-ink);
  font-weight: 650;
  font-size: 14px;
  white-space: nowrap;
  cursor: pointer;
  transition: color var(--dur-2) var(--ease), background var(--dur-2) var(--ease),
    box-shadow var(--dur-2) var(--ease), transform var(--dur-2) var(--ease);
}

.nav__item:hover {
  color: var(--color-ink);
  background: var(--color-surface-card);
}

.nav__item.is-active {
  color: var(--color-primary);
  background: transparent;
  box-shadow: inset 0 -2px 0 var(--color-primary);
}

.nav__icon {
  font-size: 15px;
  opacity: 0.9;
}

.nav__caret {
  font-size: 9px;
  opacity: 0.6;
}

.nav__badge {
  padding: 0 6px;
  border-radius: var(--r-pill);
  background: var(--color-primary);
  color: #fff;
  font-size: 9px;
  font-weight: 800;
  letter-spacing: 0.06em;
  line-height: 15px;
}

/* ---------- 右侧 ---------- */
.actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: none;
  margin-left: auto;
}

.header-search-wrap {
  display: flex;
  align-items: center;
  width: min(30vw, 430px);
  border-radius: var(--r-pill);
  background: var(--color-surface-card);
  border: 1px solid transparent;
  padding-left: 4px;
}

.header-search {
  flex: 1;
  width: auto;
  min-width: 0;
  border-radius: 0 !important;
  background: transparent !important;
  border: none !important;
  padding-inline: 6px 12px;
}

.header-search__mode {
  width: 72px;
  flex: none;
}

.header-search__mode :deep(.ant-select-selector) {
  background: transparent !important;
  box-shadow: none !important;
  padding-inline: 6px !important;
}

.header-search__mode :deep(.ant-select-selection-item),
.header-search__mode :deep(.ant-select-arrow) {
  color: var(--ink-3) !important;
  font-size: 11.5px;
  font-weight: 700;
}

.header-search__icon {
  color: var(--ink-4);
}

.create-btn {
  border-radius: var(--r-pill);
}

.login-btn {
  color: var(--ink-2);
  font-weight: 650;
}

.user {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  padding: 5px 12px 5px 5px;
  border-radius: var(--r-pill);
  background: transparent;
  border: 0;
  cursor: pointer;
  transition: box-shadow var(--dur-2) var(--ease), transform var(--dur-2) var(--ease);
}

.user:hover {
  transform: none;
  box-shadow: none;
  background: var(--color-surface-card);
}

.user__ring {
  display: inline-grid;
  place-items: center;
  padding: 2px;
  border-radius: 50%;
  background: var(--color-primary);
}

.user__name {
  font-weight: 650;
  color: var(--ink-1);
  font-size: 13px;
  max-width: 92px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user__caret {
  font-size: 9px;
  color: var(--ink-4);
}

.mobile-nav {
  display: none;
}

@media (max-width: 1180px) {
  .header-search-wrap {
    width: 230px;
  }
}

@media (max-width: 1080px) {
  .nav {
    display: none;
  }

  .mobile-nav {
    display: inline-flex;
  }
}

@media (max-width: 860px) {
  .site-header__inner {
    padding: 0 var(--gap-3);
    gap: 10px;
  }

  .header-search-wrap {
    display: none;
  }

  .create-btn {
    display: none;
  }

  .brand__tag {
    display: none;
  }
}

@media (max-width: 520px) {
  .user__name {
    display: none;
  }
}

/* Mineral green masthead with crisp rules and a brass detail. */
.site-header {
  background: #28695e;
  border-bottom: 1px solid rgba(255, 255, 255, 0.2);
  box-shadow: 0 5px 16px rgba(31, 81, 71, 0.12);
}
.brand__name { color: #f5f7f1; }
.brand__tag { color: rgba(245, 247, 241, 0.72); }
.nav__item { color: rgba(245, 247, 241, 0.78); }
.nav__item:hover { color: #fffefa; background: rgba(255, 255, 255, 0.07); }
.nav__item.is-active { color: #fffefa; box-shadow: inset 0 -2px 0 #e9e3ff; }
.nav__badge { background: #e9e3ff; color: #5943d2; }
.user__ring { background: #e9e3ff; }
.header-search-wrap {
  background: rgba(255, 255, 255, 0.08);
  border: 1px solid rgba(255, 255, 255, 0.14);
  border-radius: 3px;
}
.header-search__mode :deep(.ant-select-selection-item),
.header-search__mode :deep(.ant-select-arrow) {
  color: #f5f7f1 !important;
}
.header-search :deep(input),
.header-search :deep(.ant-input),
.header-search :deep(.ant-input-clear-icon),
.header-search__icon { color: #f5f7f1 !important; }
.header-search :deep(input::placeholder) { color: rgba(245, 247, 241, 0.58) !important; }
.create-btn { border-radius: 3px; background: #e9e3ff; border-color: #e9e3ff; color: #5943d2; }
.site-header :deep(.ant-btn-primary) { color: #5943d2; }
.login-btn, .user__name, .user__caret, .site-header :deep(.ant-btn-text), .mobile-nav__trigger { color: #f5f7f1; }
.user:hover { background: rgba(255, 255, 255, 0.08); }
.site-header :deep(.ant-avatar) { background: #e9e3ff; color: #5943d2; }

.site-header { background: #fff; border-bottom: 1px solid #eeedf3; box-shadow: 0 2px 15px rgb(36 32 55 / 3%); }
.brand__name { color: #242535; }
.brand__tag { color: #8f90a2; }
.nav__item { color: #75778b; }
.nav__item:hover { color: #7056e7; background: #f5f2ff; }
.nav__item.is-active { color: #7056e7; background: #f4f0ff; box-shadow: none; border-radius: 10px; }
.nav__badge { color: #7961d4; background: #eee8ff; border-radius: 5px; }
.header-search-wrap { background: #f8f8fb; border: 1px solid #eeeef5; border-radius: 10px; }
.header-search__mode :deep(.ant-select-selection-item), .header-search__mode :deep(.ant-select-arrow) { color: #727487 !important; }
.header-search :deep(input), .header-search :deep(.ant-input), .header-search :deep(.ant-input-clear-icon), .header-search__icon { color: #727487 !important; background: transparent; }
.header-search :deep(input::placeholder) { color: #a3a2b1 !important; }
.login-btn, .user__name, .user__caret, .site-header :deep(.ant-btn-text), .mobile-nav__trigger { color: #55566b; }
.user:hover { background: #f8f6ff; }
.site-header :deep(.ant-avatar) { color: #7056d4; background: #eee8ff; }
.create-btn, .site-header :deep(.ant-btn-primary) { color: #fff; }

</style>
