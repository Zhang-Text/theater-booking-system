<template>
  <div class="page">
    <h1 class="page-title">个人中心</h1>
    <p class="page-desc">管理你的账号资料与登录密码</p>

    <div class="profile-grid" v-loading="loading">
      <!-- 左侧：账号概览 -->
      <div class="card summary">
        <div class="avatar-wrap">
          <el-upload
            class="avatar-upload"
            :show-file-list="false"
            :http-request="doUploadAvatar"
            accept="image/jpeg,image/png,image/webp,image/gif"
          >
            <div class="avatar-box">
              <img v-if="profile.avatar" :src="fileUrl(profile.avatar)" alt="头像" />
              <span v-else class="avatar-text">{{ (profile.nickname || profile.username || 'U').slice(0, 1) }}</span>
              <div class="avatar-mask">
                <el-icon><Camera /></el-icon>
                <span>更换头像</span>
              </div>
            </div>
          </el-upload>
        </div>

        <h3 class="name">{{ profile.nickname || profile.username }}</h3>
        <div class="sub">@{{ profile.username }}</div>

        <div class="role-tags">
          <el-tag v-for="r in roleLabels" :key="r" size="small" effect="light" round>{{ r }}</el-tag>
        </div>

        <div class="stats">
          <div class="stat">
            <div class="num">{{ profile.orderCount ?? 0 }}</div>
            <div class="lbl">累计购票</div>
          </div>
          <div class="divider"></div>
          <div class="stat">
            <div class="num">¥{{ formatMoney(profile.totalSpent) }}</div>
            <div class="lbl">累计消费</div>
          </div>
        </div>

        <div class="joined">
          <el-icon><Clock /></el-icon>
          注册于 {{ formatTime(profile.createTime) || '—' }}
        </div>
      </div>

      <!-- 右侧：资料 / 密码 -->
      <div class="card panel">
        <el-tabs v-model="activeTab">
          <el-tab-pane label="基本资料" name="basic">
            <el-form
              ref="basicRef"
              :model="basicForm"
              :rules="basicRules"
              label-width="92px"
              class="form"
            >
              <el-form-item label="用户名">
                <el-input :model-value="profile.username" disabled />
                <span class="hint">用户名是登录凭证，创建后不可修改</span>
              </el-form-item>
              <el-form-item label="昵称" prop="nickname">
                <el-input v-model="basicForm.nickname" maxlength="20" show-word-limit placeholder="展示在页面右上角" />
              </el-form-item>
              <el-form-item label="手机号" prop="phone">
                <el-input v-model="basicForm.phone" maxlength="11" placeholder="用于接收取票通知" />
              </el-form-item>
              <el-form-item label="邮箱" prop="email">
                <el-input v-model="basicForm.email" maxlength="100" placeholder="用于接收电子票" />
              </el-form-item>
              <el-form-item>
                <el-button class="btn-brand" round :loading="saving" @click="saveBasic">保存修改</el-button>
                <el-button round @click="resetBasic">还原</el-button>
              </el-form-item>
            </el-form>
          </el-tab-pane>

          <el-tab-pane label="修改密码" name="password">
            <el-alert
              type="info"
              :closable="false"
              show-icon
              title="修改成功后需要重新登录"
              description="出于安全考虑，修改密码后当前登录状态会立即失效，请用新密码重新登录。"
              class="tip"
            />
            <el-form
              ref="pwdRef"
              :model="pwdForm"
              :rules="pwdRules"
              label-width="92px"
              class="form"
            >
              <el-form-item label="原密码" prop="oldPassword">
                <el-input v-model="pwdForm.oldPassword" type="password" show-password placeholder="请输入当前密码" />
              </el-form-item>
              <el-form-item label="新密码" prop="newPassword">
                <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="6-20 位，建议字母 + 数字" />
              </el-form-item>
              <el-form-item label="确认密码" prop="confirmPassword">
                <el-input v-model="pwdForm.confirmPassword" type="password" show-password placeholder="再次输入新密码" />
              </el-form-item>
              <el-form-item>
                <el-button class="btn-brand" round :loading="changing" @click="submitPassword">确认修改</el-button>
              </el-form-item>
            </el-form>
          </el-tab-pane>
        </el-tabs>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Camera, Clock } from '@element-plus/icons-vue'
import { authApi, uploadApi } from '@/api'
import { useUserStore } from '@/store/user'
import { fileUrl } from '@/utils/image'

const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const saving = ref(false)
const changing = ref(false)
const activeTab = ref('basic')

const profile = reactive({
  id: null,
  username: '',
  nickname: '',
  phone: '',
  email: '',
  avatar: '',
  roles: [],
  roleNames: [],
  orderCount: 0,
  totalSpent: 0,
  createTime: ''
})

const basicRef = ref()
const basicForm = reactive({ nickname: '', phone: '', email: '' })

const pwdRef = ref()
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

const roleLabels = computed(() => {
  const names = profile.roleNames && profile.roleNames.length ? profile.roleNames : profile.roles
  return names && names.length ? names : ['普通用户']
})

// 手机号允许留空，但填了就必须是 11 位大陆号码（与后端正则保持一致）
const basicRules = {
  nickname: [{ max: 20, message: '昵称不能超过 20 个字符', trigger: 'blur' }],
  phone: [{ pattern: /^$|^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

const pwdRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度需在 6-20 位之间', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== pwdForm.newPassword) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}

function formatTime(str) {
  return str ? str.replace('T', ' ').slice(0, 16) : ''
}

function formatMoney(v) {
  const n = Number(v || 0)
  return n.toFixed(2)
}

async function load() {
  loading.value = true
  try {
    const res = await authApi.profile()
    Object.assign(profile, res.data)
    basicForm.nickname = profile.nickname || ''
    basicForm.phone = profile.phone || ''
    basicForm.email = profile.email || ''
  } catch (e) {
    /* 提示已由拦截器统一处理 */
  } finally {
    loading.value = false
  }
}

function resetBasic() {
  basicForm.nickname = profile.nickname || ''
  basicForm.phone = profile.phone || ''
  basicForm.email = profile.email || ''
}

async function saveBasic() {
  try {
    await basicRef.value.validate()
  } catch (e) {
    return
  }
  saving.value = true
  try {
    const res = await authApi.updateProfile({
      nickname: basicForm.nickname,
      phone: basicForm.phone,
      email: basicForm.email
    })
    Object.assign(profile, res.data)
    // 同步到 store，否则右上角昵称还是旧的
    userStore.info = { ...(userStore.info || {}), nickname: profile.nickname, avatar: profile.avatar }
    localStorage.setItem('userInfo', JSON.stringify(userStore.info))
    ElMessage.success('资料已更新')
  } catch (e) {
    /* 忽略，提示已弹出 */
  } finally {
    saving.value = false
  }
}

async function doUploadAvatar(options) {
  const file = options.file
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.warning('图片不能超过 5MB')
    return
  }
  const loadingMsg = ElMessage({ message: '头像上传中…', duration: 0 })
  try {
    const up = await uploadApi.avatar(file)
    const url = up.data.url
    const res = await authApi.updateProfile({ avatar: url })
    Object.assign(profile, res.data)
    userStore.info = { ...(userStore.info || {}), avatar: profile.avatar }
    localStorage.setItem('userInfo', JSON.stringify(userStore.info))
    ElMessage.success('头像已更新')
  } catch (e) {
    /* 忽略，提示已弹出 */
  } finally {
    loadingMsg.close()
  }
}

async function submitPassword() {
  try {
    await pwdRef.value.validate()
  } catch (e) {
    return
  }
  changing.value = true
  try {
    await authApi.changePassword({
      oldPassword: pwdForm.oldPassword,
      newPassword: pwdForm.newPassword,
      confirmPassword: pwdForm.confirmPassword
    })
    ElMessage.success('密码修改成功，请重新登录')
    // JWT 是无状态的，服务端无法主动作废旧 token，
    // 所以由前端清掉本地登录态，强制用新密码重新登录
    setTimeout(() => {
      userStore.logout()
      router.push({ path: '/login', query: { redirect: '/profile' } })
    }, 600)
  } catch (e) {
    /* 忽略，提示已弹出 */
  } finally {
    changing.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.profile-grid {
  display: grid;
  grid-template-columns: 300px 1fr;
  gap: 18px;
  align-items: start;
}

/* ---------- 左侧概览 ---------- */
.summary {
  padding: 26px 20px 22px;
  text-align: center;
}

.avatar-wrap {
  display: flex;
  justify-content: center;
}

.avatar-upload :deep(.el-upload) {
  border-radius: 50%;
}

.avatar-box {
  position: relative;
  width: 96px;
  height: 96px;
  border-radius: 50%;
  overflow: hidden;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #2b7fff, #4facfe);
  box-shadow: 0 8px 22px rgba(43, 127, 255, 0.28);
  cursor: pointer;
}

.avatar-box img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.avatar-text {
  color: #fff;
  font-size: 34px;
  font-weight: 700;
}

.avatar-mask {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  background: rgba(18, 36, 62, 0.55);
  color: #fff;
  font-size: 12px;
  opacity: 0;
  transition: opacity 0.18s;
}

.avatar-box:hover .avatar-mask {
  opacity: 1;
}

.name {
  margin: 14px 0 4px;
  font-size: 18px;
}

.sub {
  font-size: 12.5px;
  color: #98a6b8;
}

.role-tags {
  display: flex;
  gap: 6px;
  justify-content: center;
  margin-top: 12px;
  flex-wrap: wrap;
}

.stats {
  display: flex;
  align-items: center;
  margin-top: 20px;
  padding: 14px 0;
  border-top: 1px solid #eef3fa;
  border-bottom: 1px solid #eef3fa;
}

.stat {
  flex: 1;
}

.stat .num {
  font-size: 18px;
  font-weight: 800;
  color: #1a5fd0;
}

.stat .lbl {
  font-size: 12px;
  color: #98a6b8;
  margin-top: 3px;
}

.divider {
  width: 1px;
  height: 28px;
  background: #eef3fa;
}

.joined {
  margin-top: 16px;
  font-size: 12.5px;
  color: #98a6b8;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
}

/* ---------- 右侧表单 ---------- */
.panel {
  padding: 10px 26px 24px;
  min-height: 380px;
}

.form {
  max-width: 480px;
  margin-top: 8px;
}

.hint {
  margin-left: 10px;
  font-size: 12px;
  color: #a2aebe;
}

.tip {
  margin-bottom: 18px;
  max-width: 560px;
}

@media (max-width: 900px) {
  .profile-grid {
    grid-template-columns: 1fr;
  }
}
</style>
