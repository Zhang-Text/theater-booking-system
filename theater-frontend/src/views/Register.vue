<template>
  <div class="auth-page">
    <div class="auth-card">
      <div class="head">
        <div class="brand">
          <span class="brand-mark">星</span>
          <span>星光剧院</span>
        </div>
        <h2>创建账号</h2>
        <p>注册后即可在线选座购票</p>
      </div>

      <el-form ref="formRef" :model="form" :rules="rules" size="large" label-position="top">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" placeholder="4-20 位字母、数字或下划线" clearable />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" placeholder="6-20 位" show-password />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="form.confirmPassword" type="password" placeholder="请再次输入密码" show-password />
        </el-form-item>
        <el-form-item label="昵称（选填）">
          <el-input v-model="form.nickname" placeholder="不填则默认使用用户名" clearable />
        </el-form-item>
        <el-form-item label="手机号（选填）" prop="phone">
          <el-input v-model="form.phone" placeholder="11 位手机号" clearable />
        </el-form-item>

        <el-button type="primary" class="submit" :loading="loading" @click="submit">注 册</el-button>
      </el-form>

      <p class="footer-tip">
        已有账号？<router-link to="/login" class="link">返回登录</router-link>
      </p>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()
const formRef = ref()
const loading = ref(false)

const form = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  nickname: '',
  phone: ''
})

const validateConfirm = (rule, value, callback) => {
  if (value !== form.password) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 4, max: 20, message: '用户名长度需 4-20 位', trigger: 'blur' },
    { pattern: /^[a-zA-Z0-9_]+$/, message: '只能包含字母、数字和下划线', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度需 6-20 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    { validator: validateConfirm, trigger: 'blur' }
  ],
  phone: [{ pattern: /^$|^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }]
}

async function submit() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      await userStore.register(form)
      ElMessage.success('注册成功，请登录')
      router.push('/login')
    } catch (e) {
      /* 拦截器已提示 */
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
  width: 460px;
  max-width: 100%;
  background: #fff;
  border-radius: 20px;
  padding: 40px 40px 30px;
  box-shadow: 0 24px 70px rgba(43, 127, 255, 0.14);
}

.head {
  text-align: center;
  margin-bottom: 24px;
}

.brand {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-weight: 700;
  font-size: 15px;
  color: var(--brand);
  margin-bottom: 18px;
}

.brand-mark {
  width: 28px;
  height: 28px;
  border-radius: 8px;
  background: linear-gradient(135deg, #2b7fff, #4facfe);
  color: #fff;
  display: grid;
  place-items: center;
  font-size: 14px;
}

.head h2 {
  margin: 0 0 8px;
  font-size: 22px;
}

.head p {
  margin: 0;
  font-size: 13px;
  color: #8b99ac;
}

.submit {
  width: 100%;
  height: 44px;
  font-size: 15px;
  font-weight: 600;
  border-radius: 10px;
  background: linear-gradient(135deg, #2b7fff, #4facfe);
  border: none;
  margin-top: 10px;
}

.footer-tip {
  text-align: center;
  font-size: 13px;
  color: #8b99ac;
  margin: 20px 0 0;
}

.link {
  color: var(--brand);
  font-weight: 600;
}

:deep(.el-form-item__label) {
  font-size: 13px;
  color: #5a6b80;
  padding-bottom: 4px;
}
</style>
