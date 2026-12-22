import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'

/**
 * 路由表
 * ------------------------------------------------------------------
 * meta.layout = 'auth' 的页面使用整屏布局（无顶栏/侧边栏/页脚）。
 * 所有页面按需加载，避免首屏打包体积过大。
 */
const routes: RouteRecordRaw[] = [
  {
    path: '/',
    name: 'home',
    component: () => import('@/pages/HomePage.vue'),
    meta: { title: '把灵感，收藏成作品', layout: 'landing' },
  },
  {
    path: '/gallery',
    name: '公共图库',
    component: () => import('@/pages/PublicGalleryPage.vue'),
    meta: { title: '公共图库' },
  },
  {
    path: '/user/login',
    name: '用户登录',
    component: () => import('@/pages/user/UserLoginPage.vue'),
    meta: { title: '登录', layout: 'auth' },
  },
  {
    path: '/user/register',
    name: '用户注册',
    component: () => import('@/pages/user/UserRegisterPage.vue'),
    meta: { title: '注册', layout: 'auth' },
  },
  {
    path: '/admin/userManage',
    name: '用户管理',
    component: () => import('@/pages/admin/UserManagePage.vue'),
    meta: { title: '用户管理' },
  },
  {
    path: '/admin/pictureManage',
    name: '图片管理',
    component: () => import('@/pages/admin/PictureManagePage.vue'),
    meta: { title: '图片管理' },
  },
  {
    path: '/admin/spaceManage',
    name: '空间管理',
    component: () => import('@/pages/admin/SpaceManagePage.vue'),
    meta: { title: '空间管理' },
  },
  {
    path: '/spaceUserManage/:id',
    name: '空间成员管理',
    component: () => import('@/pages/admin/SpaceUserManagePage.vue'),
    props: true,
    meta: { title: '空间成员管理' },
  },
  {
    path: '/add_picture',
    name: '创建图片',
    component: () => import('@/pages/AddPicturePage.vue'),
    meta: { title: '创建图片' },
  },
  {
    path: '/add_picture/batch',
    redirect: { path: '/search', query: { mode: 'sentence' } },
    meta: { title: '智能搜索' },
  },
  {
    path: '/search',
    name: '智能搜索',
    component: () => import('@/pages/SearchPage.vue'),
    meta: { title: '智能搜索' },
  },
  {
    path: '/picture/:id',
    name: '图片详情',
    component: () => import('@/pages/PictureDetailPage.vue'),
    props: true,
    meta: { title: '图片详情' },
  },
  {
    path: '/add_space',
    name: '创建空间',
    component: () => import('@/pages/AddSpacePage.vue'),
    meta: { title: '创建空间' },
  },
  {
    path: '/my_space',
    name: '我的空间',
    component: () => import('@/pages/MySpacePage.vue'),
    meta: { title: '我的空间' },
  },
  {
    path: '/my_team',
    name: '我的团队',
    component: () => import('@/pages/MyTeamPage.vue'),
    meta: { title: '我的团队' },
  },
  {
    path: '/my_team/:id',
    name: '团队详情',
    component: () => import('@/pages/admin/SpaceUserManagePage.vue'),
    props: true,
    meta: { title: '团队详情' },
  },
  {
    path: '/space/:id',
    name: '空间详情',
    component: () => import('@/pages/SpaceDetailPage.vue'),
    props: true,
    meta: { title: '空间详情' },
  },
  {
    path: '/space_analyze',
    name: '空间分析',
    component: () => import('@/pages/SpaceAnalyzePage.vue'),
    meta: { title: '空间分析' },
  },
  {
    path: '/search_picture',
    name: '图片搜索',
    component: () => import('@/pages/SearchPicturePage.vue'),
    meta: { title: '以图搜图' },
  },
  {
    path: '/plan',
    name: 'AI 配图方案',
    redirect: '/assistant',
    meta: { title: '智能助手' },
  },
  {
    path: '/assistant',
    name: '配图灵感助手',
    component: () => import('@/pages/AssistantPage.vue'),
    meta: { title: '配图灵感助手' },
  },
  {
    path: '/design-plan',
    name: '设计方案库',
    component: () => import('@/pages/DesignPlanPage.vue'),
    meta: { title: '设计方案库' },
  },
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) {
      return savedPosition
    }
    return { top: 0 }
  },
})

// 同步浏览器标题
router.afterEach((to) => {
  const title = (to.meta?.title as string) || ''
  document.title = title ? `${title} · 云图库` : '云图库 · 让好图片更容易找到'
})

export default router
