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
      { path: 'dashboard', name: 'dashboard', component: () => import('@/views/admin/Dashboard.vue'), meta: { title: '控制台' } },
      { path: 'play', name: 'adminPlay', component: () => import('@/views/admin/PlayManage.vue'), meta: { title: '剧目管理' } },
      { path: 'session', name: 'adminSession', component: () => import('@/views/admin/SessionManage.vue'), meta: { title: '场次管理' } },
      { path: 'order', name: 'adminOrder', component: () => import('@/views/admin/OrderManage.vue'), meta: { title: '订单管理' } },
      { path: 'user', name: 'adminUser', component: () => import('@/views/admin/UserManage.vue'), meta: { title: '用户管理' } },
      { path: 'role', name: 'adminRole', component: () => import('@/views/admin/RoleManage.vue'), meta: { title: '角色权限' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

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

  // 已登录再访问登录页，直接回首页
  if (to.path === '/login' && userStore.isLogin) {
    next('/')
    return
  }

  next()
})

export default router
