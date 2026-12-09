<template>
  <div class="admin-layout">
    <aside class="sider">
      <div class="brand">
        <span class="brand-mark">星</span>
        <div>
          <div class="brand-name">星光剧院</div>
          <div class="brand-sub">运营管理后台</div>
        </div>
      </div>

      <el-menu :default-active="$route.path" router class="menu">
        <el-menu-item v-for="m in visibleMenus" :key="m.path" :index="m.path">
          <el-icon><component :is="m.icon" /></el-icon>
          <span>{{ m.title }}</span>
        </el-menu-item>
      </el-menu>

      <div class="sider-footer">
        <router-link to="/" class="back-link">
          <el-icon><Back /></el-icon>
          返回前台
        </router-link>
      </div>
    </aside>

    <div class="body">
      <header class="topbar">
        <div class="crumb">
          <span class="crumb-root">后台管理</span>
          <el-icon><ArrowRight /></el-icon>
          <span class="crumb-cur">{{ $route.meta.title }}</span>
        </div>

        <el-dropdown trigger="click" @command="handleCommand">
          <div class="user-chip">
            <el-avatar :size="28" class="avatar">{{ avatarText }}</el-avatar>
            <span class="nickname">{{ userStore.nickname }}</span>
            <el-tag size="small" type="info" effect="plain">{{ roleLabel }}</el-tag>
            <el-icon><ArrowDown /></el-icon>
          </div>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="front">返回前台</el-dropdown-item>
              <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </header>

      <main class="content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()

/**
 * 进后台时同步一次最新权限
 * 否则管理员在「角色权限」页改完配置，当前账号的菜单要重新登录才会更新，
 * 看着像「改了没生效」。
 */
onMounted(async () => {
  if (!userStore.isLogin) {
    router.push('/login')
    return
  }
  await userStore.refresh()
  if (!userStore.isAdmin) {
    router.push('/')
  }
})

const allMenus = [
  { path: '/admin/dashboard', title: '控制台', icon: 'DataLine', perm: 'stat:view' },
  { path: '/admin/play', title: '剧目管理', icon: 'Film', perm: 'play:list' },
  { path: '/admin/hall', title: '演出厅管理', icon: 'OfficeBuilding', perm: 'hall:list' },
  { path: '/admin/session', title: '场次管理', icon: 'Calendar', perm: 'session:list' },
  { path: '/admin/order', title: '订单管理', icon: 'Tickets', perm: 'order:list' },
  { path: '/admin/user', title: '用户管理', icon: 'User', perm: 'user:list' },
  { path: '/admin/role', title: '角色权限', icon: 'Lock', perm: 'role:list' }
]

// 只显示当前账号有权限的菜单
const visibleMenus = computed(() => allMenus.filter((m) => userStore.hasPerm(m.perm)))

const avatarText = computed(() => (userStore.nickname || 'A').slice(0, 1))
const roleLabel = computed(() => (userStore.isSuperAdmin ? '超级管理员' : '管理员'))

function handleCommand(cmd) {
  if (cmd === 'front') router.push('/')
  if (cmd === 'logout') {
    userStore.logout()
    router.push('/login')
  }
}
</script>

<style scoped>
.admin-layout {
  display: flex;
  min-height: 100vh;
  background: #f5f8fd;
}

.sider {
  width: 216px;
  background: #fff;
  border-right: 1px solid #e8eef7;
  display: flex;
  flex-direction: column;
  position: fixed;
  top: 0;
  bottom: 0;
  left: 0;
  z-index: 10;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 20px 20px 18px;
  border-bottom: 1px solid #f0f4fa;
}

.brand-mark {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: linear-gradient(135deg, #2b7fff, #4facfe);
  color: #fff;
  display: grid;
  place-items: center;
  font-weight: 700;
  box-shadow: 0 4px 12px rgba(43, 127, 255, 0.28);
}

.brand-name {
  font-weight: 700;
  font-size: 15px;
  line-height: 1.2;
}

.brand-sub {
  font-size: 11px;
  color: #93a1b4;
  margin-top: 2px;
}

.menu {
  border-right: none;
  padding: 10px 8px;
  flex: 1;
}

.menu :deep(.el-menu-item) {
  height: 44px;
  line-height: 44px;
  border-radius: 9px;
  margin-bottom: 3px;
  color: #5a6b80;
  font-size: 14px;
}

.menu :deep(.el-menu-item:hover) {
  background: #f2f7ff;
  color: var(--brand);
}

.menu :deep(.el-menu-item.is-active) {
  background: linear-gradient(135deg, #e8f2ff, #f0f8ff);
  color: var(--brand);
  font-weight: 600;
}

.sider-footer {
  padding: 14px 18px;
  border-top: 1px solid #f0f4fa;
}

.back-link {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: #7a8899;
}

.back-link:hover {
  color: var(--brand);
}

.body {
  flex: 1;
  margin-left: 216px;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.topbar {
  height: 60px;
  background: #fff;
  border-bottom: 1px solid #e8eef7;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  position: sticky;
  top: 0;
  z-index: 5;
}

.crumb {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13.5px;
  color: #8b99ac;
}

.crumb-root {
  color: #b0bccb;
}

.crumb-cur {
  color: #1f2d3d;
  font-weight: 600;
}

.user-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 4px 10px 4px 4px;
  border-radius: 30px;
}

.user-chip:hover {
  background: #f4f8ff;
}

.avatar {
  background: linear-gradient(135deg, #2b7fff, #4facfe);
  font-size: 12px;
}

.nickname {
  font-size: 13.5px;
}

.content {
  padding: 22px 24px 40px;
  flex: 1;
}
</style>
