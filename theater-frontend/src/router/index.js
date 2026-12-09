import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/store/user'
import { ElMessage } from 'element-plus'

/**
 * 路由表
 * meta.requiresAuth  需要登录
 * meta.requiresAdmin 需要后台身份
 * meta.title         浏览器标题
 */
const routes = [
  {
    path: '/',
    component: () => import('@/layouts/UserLayout.vue'),
    children: [
      { path: '', name: 'home', component: () => import('@/views/Home.vue'), meta: { title: '剧目购票' } },
      { path: 'play/:id', name: 'playDetail', component: () => import('@/views/PlayDetail.vue'), meta: { title: '剧目详情' } },
      {
        path: 'book/:sessionId',
        name: 'booking',
        component: () => import('@/views/Booking.vue'),
        meta: { title: '选座购票', requiresAuth: true }
      },
      {
        path: 'orders',
        name: 'myOrders',
        component: () => import('@/views/MyOrders.vue'),
        meta: { title: '我的订单', requiresAuth: true }
      },
      {
        path: 'profile',
        name: 'profile',
        component: () => import('@/views/Profile.vue'),
        meta: { title: '个人中心', requiresAuth: true }
      }
    ]
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/Login.vue'),
    meta: { title: '登录' }
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/Register.vue'),
    meta: { title: '注册' }
  },
  {
    path: '/admin',
    component: () => import('@/layouts/AdminLayout.vue'),
    meta: { requiresAuth: true, requiresAdmin: true },
    children: [
      { path: '', redirect: '/admin/dashboard' },
      { path: 'dashboard', name: 'dashboard', component: () => import('@/views/admin/Dashboard.vue'), meta: { title: '控制台', perm: 'stat:view' } },
      { path: 'play', name: 'adminPlay', component: () => import('@/views/admin/PlayManage.vue'), meta: { title: '剧目管理', perm: 'play:list' } },
      { path: 'hall', name: 'adminHall', component: () => import('@/views/admin/HallManage.vue'), meta: { title: '演出厅管理', perm: 'hall:list' } },
      { path: 'session', name: 'adminSession', component: () => import('@/views/admin/SessionManage.vue'), meta: { title: '场次管理', perm: 'session:list' } },
      { path: 'order', name: 'adminOrder', component: () => import('@/views/admin/OrderManage.vue'), meta: { title: '订单管理', perm: 'order:list' } },
      { path: 'user', name: 'adminUser', component: () => import('@/views/admin/UserManage.vue'), meta: { title: '用户管理', perm: 'user:list' } },
      { path: 'role', name: 'adminRole', component: () => import('@/views/admin/RoleManage.vue'), meta: { title: '角色权限', perm: 'role:list' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

// 后台可访问页面的优先级列表，用于「无权限时该退到哪一页」
const ADMIN_HOME = [
  { perm: 'stat:view', path: '/admin/dashboard' },
  { perm: 'play:list', path: '/admin/play' },
  { perm: 'session:list', path: '/admin/session' },
  { perm: 'order:list', path: '/admin/order' },
  { perm: 'user:list', path: '/admin/user' },
  { perm: 'role:list', path: '/admin/role' }
]

router.beforeEach((to, from, next) => {
  document.title = to.meta.title ? `${to.meta.title} · 星光剧院` : '星光剧院'

  const userStore = useUserStore()

  if (to.meta.requiresAuth && !userStore.isLogin) {
    ElMessage.warning('请先登录')
    next({ path: '/login', query: { redirect: to.fullPath } })
    return
  }

  if (to.meta.requiresAdmin && !userStore.isAdmin) {
    ElMessage.error('该页面仅管理员可访问')
    next('/')
    return
  }

  // 按钮/菜单级权限：直接敲 URL 也要拦，否则页面会先渲染再被接口 403 打回，
  // 用户看到的是一张空表和一句「缺少权限」，体验很差
  if (to.meta.perm && userStore.isLogin && !userStore.hasPerm(to.meta.perm)) {
    ElMessage.error('你没有访问该页面的权限')
    // 不能固定跳控制台：万一该角色连 stat:view 都没有，就会无限重定向
    const fallback = ADMIN_HOME.find((m) => userStore.hasPerm(m.perm))
    next(fallback ? fallback.path : '/')
    return
  }

  // 已登录再访问登录页，直接回首页
  if (to.path === '/login' && userStore.isLogin) {
    next('/')
    return
  }

  next()
})

export default router
