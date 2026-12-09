<template>
  <div class="user-layout">
    <header class="header">
      <div class="header-inner">
        <router-link to="/" class="logo">
          <span class="logo-mark">星</span>
          <span class="logo-text">星光剧院</span>
        </router-link>

        <nav class="nav">
          <router-link to="/" class="nav-item" :class="{ active: isHome }">正在热演</router-link>
          <router-link to="/orders" class="nav-item" :class="{ active: isOrders }">
            我的订单
            <el-badge v-if="unpaidCount > 0" :value="unpaidCount" class="badge" />
          </router-link>
          <router-link v-if="userStore.isLogin" to="/profile" class="nav-item" :class="{ active: isProfile }">
            个人中心
          </router-link>
        </nav>

        <div class="right">
          <template v-if="userStore.isLogin">
            <el-dropdown trigger="click" @command="handleCommand">
              <div class="user-chip">
                <el-avatar :size="30" :src="avatarSrc" class="avatar">{{ avatarText }}</el-avatar>
                <span class="nickname">{{ userStore.nickname }}</span>
                <el-icon><ArrowDown /></el-icon>
              </div>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                  <el-dropdown-item command="orders">我的订单</el-dropdown-item>
                  <el-dropdown-item v-if="userStore.isAdmin" command="admin" divided>进入后台</el-dropdown-item>
                  <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <template v-else>
            <el-button text @click="$router.push('/login')">登录</el-button>
            <el-button class="btn-brand" round @click="$router.push('/register')">注册</el-button>
          </template>
        </div>
      </div>
    </header>

    <main class="main">
      <router-view />
    </main>

    <footer class="footer">
      <div>星光剧院 · 在线票务系统</div>
    </footer>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import { orderApi } from '@/api'
import { fileUrl } from '@/utils/image'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const unpaidCount = ref(0)

const isHome = computed(() => route.path === '/')
const isOrders = computed(() => route.path === '/orders')
const isProfile = computed(() => route.path === '/profile')
const avatarText = computed(() => (userStore.info?.nickname || userStore.info?.username || 'U').slice(0, 1))
/** 有头像用图片，没头像回落到首字母（el-avatar 默认插槽） */
const avatarSrc = computed(() => fileUrl(userStore.info?.avatar) || undefined)

async function loadUnpaid() {
  if (!userStore.isLogin) return
  try {
    const res = await orderApi.unpaidCount()
    unpaidCount.value = res.data || 0
  } catch (e) {
    /* 忽略 */
  }
}

function handleCommand(cmd) {
  if (cmd === 'profile') router.push('/profile')
  if (cmd === 'orders') router.push('/orders')
  if (cmd === 'admin') router.push('/admin')
  if (cmd === 'logout') {
    userStore.logout()
    unpaidCount.value = 0
    router.push('/')
  }
}

onMounted(loadUnpaid)

// 路由变化时刷新待支付角标：下单、支付、取消之后都要跟着变，
// 只在 onMounted 拉一次会出现「刚付完款角标还挂着 1」的问题
watch(() => route.fullPath, loadUnpaid)
</script>

<style scoped>
.user-layout {
  display: flex;
  flex-direction: column;
  min-height: 100%;
}

.header {
  position: sticky;
  top: 0;
  z-index: 100;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(10px);
  border-bottom: 1px solid #e8eef7;
}

.header-inner {
  max-width: 1180px;
  margin: 0 auto;
  height: 64px;
  padding: 0 20px;
  display: flex;
  align-items: center;
  gap: 36px;
}

.logo {
  display: flex;
  align-items: center;
  gap: 9px;
  font-weight: 800;
  font-size: 18px;
  letter-spacing: 0.5px;
}

.logo-mark {
  width: 30px;
  height: 30px;
  border-radius: 9px;
  background: linear-gradient(135deg, #2b7fff, #4facfe);
  color: #fff;
  display: grid;
  place-items: center;
  font-size: 15px;
  box-shadow: 0 4px 12px rgba(43, 127, 255, 0.3);
}

.logo-text {
  background: linear-gradient(135deg, #1a5fd0, #4facfe);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.nav {
  display: flex;
  gap: 26px;
  flex: 1;
}

.nav-item {
  font-size: 14.5px;
  color: #5a6b80;
  padding: 4px 0;
  border-bottom: 2px solid transparent;
  transition: all 0.15s;
  position: relative;
}

.nav-item:hover {
  color: var(--brand);
}

.nav-item.active {
  color: var(--brand);
  font-weight: 600;
  border-bottom-color: var(--brand);
}

.badge {
  margin-left: 6px;
  vertical-align: 2px;
}

.right {
  display: flex;
  align-items: center;
  gap: 8px;
}

.user-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 5px 10px 5px 5px;
  border-radius: 30px;
  transition: background 0.15s;
}

.user-chip:hover {
  background: #f0f5ff;
}

.avatar {
  background: linear-gradient(135deg, #2b7fff, #4facfe);
  font-size: 13px;
}

.nickname {
  font-size: 14px;
  max-width: 100px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.main {
  flex: 1;
}

.footer {
  text-align: center;
  padding: 26px 20px;
  color: #98a6b8;
  font-size: 13px;
  border-top: 1px solid #eef3fa;
  background: #fff;
}
</style>
