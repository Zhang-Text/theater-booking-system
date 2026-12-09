<template>
  <div class="auth-page">
    <div class="auth-card">
      <div class="left">
        <div class="left-inner">
          <div class="brand">
            <span class="brand-mark">星</span>
            <span>星光剧院</span>
          </div>
          <h1>让每一次入场<br />都值得期待</h1>
          <p class="sub">22 部经典剧目 · 4 个专业演出厅<br />在线选座，15 分钟内锁定心仪座位</p>
          <ul class="points">
            <li><el-icon><Check /></el-icon> 实时座位图，售出即变灰</li>
            <li><el-icon><Check /></el-icon> 下单锁座，超时自动释放</li>
            <li><el-icon><Check /></el-icon> 管理员与观众分权管理</li>
          </ul>
        </div>
        <div class="blob blob-1"></div>
        <div class="blob blob-2"></div>
      </div>

      <div class="right">
        <div class="form-head">
          <h2>登录</h2>
          <p>还没有账号？<router-link to="/register" class="link">立即注册</router-link></p>
        </div>

        <el-form ref="formRef" :model="form" :rules="rules" size="large" @submit.prevent>
          <el-form-item prop="username">
            <el-input v-model="form.username" placeholder="请输入用户名" :prefix-icon="User" clearable />
          </el-form-item>
          <el-form-item prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              :prefix-icon="Lock"
              show-password
              @keyup.enter="submit"
            />
          </el-form-item>

          <el-button type="primary" class="submit" :loading="loading" @click="submit">登 录</el-button>
        </el-form>

        <div class="demo">
          <div class="demo-title">演示账号（密码均为 123456）</div>
          <div class="demo-list">
            <span class="demo-item" @click="fill('admin')">admin · 超级管理员</span>
            <span class="demo-item" @click="fill('manager')">manager · 普通管理员</span>
            <span class="demo-item" @click="fill('user')">user · 普通观众</span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useUserStore } from '@/store/user'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const formRef = ref()
const loading = ref(false)
const form = reactive({ username: '', password: '' })

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

function fill(name) {
  form.username = name
  form.password = '123456'
}

async function submit() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      const data = await userStore.login(form)
      ElMessage.success(`欢迎回来，${data.nickname || data.username}`)
      const redirect = route.query.redirect
      if (redirect) {
        router.push(redirect)
      } else if (data.roles.includes('SUPER_ADMIN') || data.roles.includes('ADMIN')) {
        router.push('/admin')
      } else {
        router.push('/')
      }
    } catch (e) {
      /* 错误提示已在拦截器统一处理 */
    } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped>
.auth-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #eef5ff 0%, #f7fbff 55%, #eef9f4 100%);
  padding: 24px;
}

.auth-card {
  width: 940px;
  max-width: 100%;
  min-height: 540px;
  display: grid;
  grid-template-columns: 1.05fr 1fr;
  background: #fff;
  border-radius: 20px;
  overflow: hidden;
  box-shadow: 0 24px 70px rgba(43, 127, 255, 0.14);
}

.left {
  position: relative;
  background: linear-gradient(150deg, #2b7fff 0%, #4facfe 60%, #56c8d8 100%);
  color: #fff;
  padding: 46px 42px;
  overflow: hidden;
}

.left-inner {
  position: relative;
  z-index: 2;
}

.brand {
  display: flex;
  align-items: center;
  gap: 9px;
  font-weight: 700;
  font-size: 17px;
  margin-bottom: 46px;
}

.brand-mark {
  width: 30px;
  height: 30px;
  border-radius: 9px;
  background: rgba(255, 255, 255, 0.22);
  display: grid;
  place-items: center;
}

.left h1 {
  font-size: 31px;
  line-height: 1.35;
  margin: 0 0 16px;
  font-weight: 800;
}

.sub {
  font-size: 14px;
  line-height: 1.9;
  opacity: 0.92;
  margin: 0 0 32px;
}

.points {
  list-style: none;
  padding: 0;
  margin: 0;
  font-size: 13.5px;
}

.points li {
  display: flex;
  align-items: center;
  gap: 9px;
  margin-bottom: 13px;
  opacity: 0.95;
}

.blob {
  position: absolute;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.12);
}

.blob-1 {
  width: 260px;
  height: 260px;
  right: -100px;
  bottom: -110px;
}

.blob-2 {
  width: 150px;
  height: 150px;
  right: 40px;
  top: -60px;
  background: rgba(255, 255, 255, 0.08);
}

.right {
  padding: 54px 46px;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.form-head {
  margin-bottom: 26px;
}

.form-head h2 {
  margin: 0 0 8px;
  font-size: 24px;
  font-weight: 700;
}

.form-head p {
  margin: 0;
  font-size: 13px;
  color: #8b99ac;
}

.link {
  color: var(--brand);
  font-weight: 600;
}

.submit {
  width: 100%;
  height: 44px;
  font-size: 15px;
  font-weight: 600;
  border-radius: 10px;
  background: linear-gradient(135deg, #2b7fff, #4facfe);
  border: none;
  margin-top: 6px;
}

.demo {
  margin-top: 28px;
  padding-top: 20px;
  border-top: 1px dashed #e6eef8;
}

.demo-title {
  font-size: 12px;
  color: #a2aebe;
  margin-bottom: 10px;
}

.demo-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.demo-item {
  font-size: 12px;
  padding: 5px 11px;
  border-radius: 20px;
  background: #f2f7ff;
  color: #4a7ec4;
  cursor: pointer;
  transition: all 0.15s;
}

.demo-item:hover {
  background: #e2efff;
  color: var(--brand);
}

@media (max-width: 860px) {
  .auth-card {
    grid-template-columns: 1fr;
  }

  .left {
    display: none;
  }
}
</style>
