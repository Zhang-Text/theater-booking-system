<template>
  <div>
    <div class="head">
      <div>
        <h1 class="page-title">用户管理</h1>
        <p class="page-desc">管理平台账号与角色分配，仅超级管理员可访问</p>
      </div>
      <el-button v-if="canAdd" type="primary" :icon="Plus" @click="openCreate">新增用户</el-button>
    </div>

    <div class="card">
      <el-form :inline="true" class="filter">
        <el-form-item label="关键词">
          <el-input
            v-model="query.keyword"
            placeholder="用户名 / 昵称 / 手机号"
            clearable
            style="width: 220px"
            @keyup.enter="search"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
            <el-option label="正常" :value="1" />
            <el-option label="禁用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="RefreshLeft" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="rows" v-loading="loading" stripe style="width: 100%">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="用户" min-width="170">
          <template #default="{ row }">
            <div class="user-cell">
              <el-avatar :size="34" class="avatar">{{ (row.nickname || row.username).slice(0, 1) }}</el-avatar>
              <div>
                <div class="u-name">{{ row.nickname || row.username }}</div>
                <div class="u-account">@{{ row.username }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="130">
          <template #default="{ row }">{{ row.phone || '—' }}</template>
        </el-table-column>
        <el-table-column label="角色" min-width="140">
          <template #default="{ row }">
            <el-tag
              v-for="r in row.roleNames || []"
              :key="r"
              size="small"
              effect="plain"
              class="role-tag"
            >
              {{ r }}
            </el-tag>
            <span v-if="!row.roleNames || row.roleNames.length === 0" class="muted">未分配</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small" effect="light">
              {{ row.status === 1 ? '正常' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="注册时间" width="150">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button v-if="canEdit" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="canReset" link type="warning" @click="resetPwd(row)">重置密码</el-button>
            <el-button v-if="canDelete" link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          background
          layout="total, prev, pager, next"
          :total="total"
          :page-size="query.pageSize"
          :current-page="query.pageNum"
          @current-change="(p) => { query.pageNum = p; load() }"
        />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑用户' : '新增用户'" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="82px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" :disabled="!!form.id" placeholder="4-20 位字母数字下划线" />
        </el-form-item>
        <el-form-item :label="form.id ? '新密码' : '密码'" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            :placeholder="form.id ? '留空表示不修改密码' : '至少 6 位'"
          />
        </el-form-item>
        <el-form-item label="昵称">
          <el-input v-model="form.nickname" placeholder="显示名称" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="form.phone" placeholder="11 位手机号" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="form.email" placeholder="选填" />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.roleIds" multiple placeholder="不选则默认为普通用户" style="width: 100%">
            <el-option v-for="r in roleOptions" :key="r.id" :label="r.roleName" :value="r.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :label="1">正常</el-radio>
            <el-radio :label="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, RefreshLeft } from '@element-plus/icons-vue'
import { roleApi, userApi } from '@/api'
import { useUserStore } from '@/store/user'

const userStore = useUserStore()
const canAdd = computed(() => userStore.hasPerm('user:add'))
const canEdit = computed(() => userStore.hasPerm('user:edit'))
const canDelete = computed(() => userStore.hasPerm('user:delete'))
const canReset = computed(() => userStore.hasPerm('user:reset'))

const loading = ref(false)
const saving = ref(false)
const rows = ref([])
const total = ref(0)
const roleOptions = ref([])
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', status: null })

const dialogVisible = ref(false)
const formRef = ref()
const form = reactive({
  id: null,
  username: '',
  password: '',
  nickname: '',
  phone: '',
  email: '',
  roleIds: [],
  status: 1
})

const rules = computed(() => ({
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 4, max: 20, message: '长度需 4-20 位', trigger: 'blur' }
  ],
  password: form.id
    ? []
    : [
        { required: true, message: '请设置初始密码', trigger: 'blur' },
        { min: 6, max: 20, message: '长度需 6-20 位', trigger: 'blur' }
      ]
}))

function formatTime(str) {
  return str ? str.replace('T', ' ').slice(0, 16) : ''
}

async function load() {
  loading.value = true
  try {
    const res = await userApi.list(query)
    rows.value = res.data.list || []
    total.value = res.data.total || 0
  } catch (e) {
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

async function loadRoles() {
  try {
    const res = await roleApi.list()
    roleOptions.value = res.data || []
  } catch (e) {
    // 没有 role:list 权限时角色下拉为空，但不影响用户列表的查看
    roleOptions.value = []
  }
}

function search() {
  query.pageNum = 1
  load()
}

function reset() {
  query.keyword = ''
  query.status = null
  query.pageNum = 1
  load()
}

function openCreate() {
  Object.assign(form, {
    id: null,
    username: '',
    password: '',
    nickname: '',
    phone: '',
    email: '',
    roleIds: [],
    status: 1
  })
  dialogVisible.value = true
}

async function openEdit(row) {
  if (!roleOptions.value.length) {
    await loadRoles()
  }
  // 回显当前角色：用角色名反查 ID
  const ids = roleOptions.value
    .filter((r) => (row.roleNames || []).includes(r.roleName))
    .map((r) => r.id)

  Object.assign(form, {
    id: row.id,
    username: row.username,
    password: '',
    nickname: row.nickname,
    phone: row.phone,
    email: row.email,
    roleIds: ids,
    status: row.status
  })
  dialogVisible.value = true
}

async function save() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      const payload = { ...form }
      if (!payload.password) delete payload.password
      if (form.id) {
        await userApi.update(form.id, payload)
        ElMessage.success('修改成功')
      } else {
        await userApi.create(payload)
        ElMessage.success('新增成功')
      }
      dialogVisible.value = false
      load()
    } catch (e) {
      /* 保存失败提示已由请求拦截器弹出，保留对话框供修改 */
    } finally {
      saving.value = false
    }
  })
}

async function resetPwd(row) {
  try {
    await ElMessageBox.confirm(
      `确定将用户「${row.username}」的密码重置为 123456 吗？`,
      '重置密码',
      { type: 'warning', confirmButtonText: '确定重置', cancelButtonText: '取消' }
    )
  } catch (e) {
    return
  }
  try {
    await userApi.resetPassword(row.id)
    ElMessage.success('密码已重置为 123456')
  } catch (e) {
    /* 提示已由拦截器弹出 */
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除用户「${row.username}」吗？此操作为逻辑删除，可通过数据库恢复。`,
      '删除确认',
      { type: 'warning', confirmButtonText: '确定删除', cancelButtonText: '取消' }
    )
  } catch (e) {
    return
  }
  try {
    await userApi.remove(row.id)
    ElMessage.success('删除成功')
    load()
  } catch (e) {
    /* 后端会拦截删除自己 / 删除超管 */
  }
}

onMounted(async () => {
  await Promise.allSettled([loadRoles(), load()])
})
</script>

<style scoped>
.head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
}

.filter :deep(.el-form-item) {
  margin-bottom: 14px;
}

.user-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.avatar {
  background: linear-gradient(135deg, #2b7fff, #4facfe);
  font-size: 13px;
  flex-shrink: 0;
}

.u-name {
  font-weight: 600;
  font-size: 13.5px;
}

.u-account {
  font-size: 11.5px;
  color: #a2aebe;
  margin-top: 2px;
}

.role-tag {
  margin-right: 5px;
}

.muted {
  color: #c0cad6;
  font-size: 12.5px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 18px;
}
</style>
