<template>
  <div>
    <div class="head">
      <div>
        <h1 class="page-title">角色权限</h1>
        <p class="page-desc">基于 RBAC 模型为角色分配权限，用户通过角色获得权限</p>
      </div>
    </div>

    <div class="role-wrap" v-loading="loading">
      <!-- 角色列表 -->
      <div class="card role-list">
        <h3>角色列表</h3>
        <div
          v-for="r in roles"
          :key="r.id"
          class="role-item"
          :class="{ active: current?.id === r.id }"
          @click="selectRole(r)"
        >
          <div class="role-icon" :class="{ super: r.roleCode === 'SUPER_ADMIN' }">
            <el-icon><component :is="r.roleCode === 'SUPER_ADMIN' ? 'Star' : 'UserFilled'" /></el-icon>
          </div>
          <div class="role-info">
            <div class="role-name">{{ r.roleName }}</div>
            <div class="role-code">{{ r.roleCode }}</div>
          </div>
          <el-tag v-if="r.roleCode === 'SUPER_ADMIN'" size="small" type="warning" effect="plain">固定</el-tag>
        </div>
      </div>

      <!-- 权限分配 -->
      <div class="card perm-panel">
        <div class="panel-head">
          <div>
            <h3>{{ current?.roleName || '请选择角色' }} · 权限配置</h3>
            <p class="desc">{{ current?.description || '' }}</p>
          </div>
          <el-button
            v-if="canAssign && current && current.roleCode !== 'SUPER_ADMIN'"
            type="primary"
            :loading="saving"
            @click="save"
          >
            保存配置
          </el-button>
        </div>

        <el-alert
          v-if="current?.roleCode === 'SUPER_ADMIN'"
          type="warning"
          :closable="false"
          show-icon
          title="超级管理员拥有全部权限，不允许修改，避免把自己锁死"
          class="alert"
        />

        <div v-if="current" class="perm-groups">
          <div v-for="g in groups" :key="g.id" class="perm-group">
            <div class="group-head">
              <el-checkbox
                :model-value="isGroupChecked(g)"
                :indeterminate="isGroupIndeterminate(g)"
                :disabled="readonly"
                @change="(v) => toggleGroup(g, v)"
              >
                {{ g.permName }}
              </el-checkbox>
              <span class="group-code">{{ g.permCode }}</span>
            </div>

            <div class="group-body">
              <el-checkbox
                v-for="c in g.children"
                :key="c.id"
                :model-value="checkedIds.includes(c.id)"
                :disabled="readonly"
                @change="(v) => toggleChild(c, v)"
              >
                {{ c.permName }}
                <span class="code">{{ c.permCode }}</span>
              </el-checkbox>
              <span v-if="g.children.length === 0" class="no-child">该菜单暂无独立操作权限</span>
            </div>
          </div>
        </div>

        <el-empty v-else description="请从左侧选择一个角色" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { roleApi } from '@/api'
import { useUserStore } from '@/store/user'

const userStore = useUserStore()
const canAssign = computed(() => userStore.hasPerm('role:assign'))

const loading = ref(false)
const saving = ref(false)
const roles = ref([])
const permissions = ref([])
const current = ref(null)
const checkedIds = ref([])

const readonly = computed(() => current.value?.roleCode === 'SUPER_ADMIN' || !canAssign.value)

// 按「父权限」把扁平权限列表组织成菜单 -> 按钮 的两层结构
const groups = computed(() => {
  const parents = permissions.value.filter((p) => p.parentId === 0)
  return parents.map((p) => ({
    ...p,
    children: permissions.value.filter((c) => c.parentId === p.id)
  }))
})

const allChildIdsOf = (g) => g.children.map((c) => c.id)

const isGroupChecked = (g) =>
  g.children.length > 0
    ? g.children.every((c) => checkedIds.value.includes(c.id))
    : checkedIds.value.includes(g.id)

const isGroupIndeterminate = (g) => {
  if (g.children.length === 0) return false
  const hit = g.children.filter((c) => checkedIds.value.includes(c.id)).length
  return hit > 0 && hit < g.children.length
}

function toggleGroup(g, checked) {
  const ids = allChildIdsOf(g)
  if (checked) {
    // 勾选分组时，同时勾上菜单本身与全部子权限
    checkedIds.value = Array.from(new Set([...checkedIds.value, g.id, ...ids]))
  } else {
    checkedIds.value = checkedIds.value.filter((id) => id !== g.id && !ids.includes(id))
  }
}

function toggleChild(child, checked) {
  if (checked) {
    // 勾选按钮权限时自动带上父菜单，否则后台菜单不会显示
    checkedIds.value = Array.from(new Set([...checkedIds.value, child.id, child.parentId]))
  } else {
    checkedIds.value = checkedIds.value.filter((id) => id !== child.id)
  }
}

async function loadRoles() {
  const res = await roleApi.list()
  roles.value = res.data || []
}

async function loadPerms() {
  const res = await roleApi.permissions()
  permissions.value = res.data || []
}

async function selectRole(r) {
  current.value = r
  if (r.roleCode === 'SUPER_ADMIN') {
    // 超管展示全部权限（只读）
    checkedIds.value = permissions.value.map((p) => p.id)
    return
  }
  try {
    const res = await roleApi.rolePermissions(r.id)
    checkedIds.value = res.data || []
  } catch (e) {
    checkedIds.value = []
  }
}

async function save() {
  if (!current.value) return
  saving.value = true
  try {
    await roleApi.assign({
      roleId: current.value.id,
      permissionIds: checkedIds.value
    })
    ElMessage.success('权限分配成功，相关用户下次请求即生效')
  } catch (e) {
    /* 提示已由拦截器弹出 */
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  loading.value = true
  try {
    await Promise.allSettled([loadPerms(), loadRoles()])
    if (roles.value.length) await selectRole(roles.value[0])
  } catch (e) {
    /* 无权限时页面展示空态，提示已由请求拦截器处理 */
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.head {
  margin-bottom: 4px;
}

.role-wrap {
  display: grid;
  grid-template-columns: 260px 1fr;
  gap: 16px;
  align-items: start;
}

.role-list h3 {
  margin: 0 0 16px;
  font-size: 15px;
}

.role-item {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 11px 12px;
  border-radius: 10px;
  cursor: pointer;
  transition: all 0.16s;
  margin-bottom: 6px;
}

.role-item:hover {
  background: #f4f9ff;
}

.role-item.active {
  background: linear-gradient(135deg, #eaf4ff, #f2f9ff);
  box-shadow: inset 0 0 0 1.5px #bcdcff;
}

.role-icon {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: #eef4fd;
  color: #5a8fd0;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.role-icon.super {
  background: linear-gradient(135deg, #2b7fff, #4facfe);
  color: #fff;
}

.role-info {
  flex: 1;
  min-width: 0;
}

.role-name {
  font-size: 13.5px;
  font-weight: 600;
}

.role-code {
  font-size: 11px;
  color: #a2aebe;
  margin-top: 2px;
  font-family: 'SF Mono', Consolas, monospace;
}

.panel-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 18px;
}

.panel-head h3 {
  margin: 0 0 5px;
  font-size: 16px;
}

.desc {
  margin: 0;
  font-size: 12.5px;
  color: #93a1b4;
}

.alert {
  margin-bottom: 18px;
}

.perm-groups {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.perm-group {
  border: 1px solid #eef3fa;
  border-radius: 11px;
  overflow: hidden;
}

.group-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 16px;
  background: #f9fbfe;
  border-bottom: 1px solid #f2f6fc;
}

.group-code {
  font-size: 11px;
  color: #b6c2d2;
  font-family: 'SF Mono', Consolas, monospace;
}

.group-body {
  padding: 13px 16px;
  display: flex;
  flex-wrap: wrap;
  gap: 8px 22px;
}

.group-body :deep(.el-checkbox) {
  margin-right: 0;
  height: 26px;
}

.code {
  font-size: 10.5px;
  color: #c0cad6;
  margin-left: 4px;
  font-family: 'SF Mono', Consolas, monospace;
}

.no-child {
  font-size: 12.5px;
  color: #c0cad6;
}

@media (max-width: 900px) {
  .role-wrap {
    grid-template-columns: 1fr;
  }
}
</style>
