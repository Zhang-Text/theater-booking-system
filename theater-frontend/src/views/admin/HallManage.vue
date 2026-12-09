<template>
  <div>
    <div class="head">
      <div>
        <h1 class="page-title">演出厅管理</h1>
        <p class="page-desc">维护剧院场地。行列数决定座位图，已排过场次的厅不能再改行列</p>
      </div>
      <el-button v-if="canAdd" type="primary" :icon="Plus" @click="openCreate">新增演出厅</el-button>
    </div>

    <div class="card">
      <el-table :data="rows" v-loading="loading" stripe style="width: 100%">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="演出厅" min-width="200">
          <template #default="{ row }">
            <div class="hall-name">{{ row.hallName }}</div>
            <div class="hall-sub">{{ row.description || '暂无备注' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="座位布局" width="150">
          <template #default="{ row }">
            <span class="layout">{{ row.rowCount }} 排 × {{ row.colCount }} 座</span>
          </template>
        </el-table-column>
        <el-table-column label="总座位" width="110" align="center">
          <template #default="{ row }">
            <span class="num-bold">{{ row.totalSeats }}</span>
          </template>
        </el-table-column>
        <el-table-column label="已排场次" width="110" align="center">
          <template #default="{ row }">
            <span :class="row.sessionCount > 0 ? 'num-active' : 'num-muted'">{{ row.sessionCount || 0 }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="light" size="small">
              {{ row.status === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button v-if="canEdit" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="canEdit" link type="primary" @click="toggleStatus(row)">
              {{ row.status === 1 ? '停用' : '启用' }}
            </el-button>
            <el-button v-if="canDelete" link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 新增 / 编辑 -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑演出厅' : '新增演出厅'" width="560px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="112px">
        <el-form-item label="演出厅名称" prop="hallName">
          <el-input v-model="form.hallName" placeholder="如：1 号厅" maxlength="50" show-word-limit />
        </el-form-item>
        <el-form-item label="座位行数" prop="rowCount">
          <el-input-number v-model="form.rowCount" :min="1" :max="30" />
          <span class="hint">排</span>
        </el-form-item>
        <el-form-item label="座位列数" prop="colCount">
          <el-input-number v-model="form.colCount" :min="1" :max="40" />
          <span class="hint">座 / 排</span>
        </el-form-item>
        <el-form-item label="总座位数">
          <span class="total-seats">{{ form.rowCount * form.colCount }} 个</span>
          <span class="hint">新增场次时按这个数生成座位</span>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.description" type="textarea" :rows="2" maxlength="200" show-word-limit
                    placeholder="如：一楼池座，含无障碍位" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :label="1">启用</el-radio>
            <el-radio :label="0">停用</el-radio>
          </el-radio-group>
          <span class="hint">停用后不能用于排期</span>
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
import { Plus } from '@element-plus/icons-vue'
import { hallApi } from '@/api'
import { useUserStore } from '@/store/user'

const userStore = useUserStore()
const canAdd = computed(() => userStore.hasPerm('hall:add'))
const canEdit = computed(() => userStore.hasPerm('hall:edit'))
const canDelete = computed(() => userStore.hasPerm('hall:delete'))

const loading = ref(false)
const saving = ref(false)
const rows = ref([])

const dialogVisible = ref(false)
const formRef = ref()
const form = reactive({
  id: null,
  hallName: '',
  rowCount: 12,
  colCount: 16,
  description: '',
  status: 1
})

const rules = {
  hallName: [{ required: true, message: '请输入演出厅名称', trigger: 'blur' }],
  rowCount: [{ required: true, message: '请填写行数', trigger: 'blur' }],
  colCount: [{ required: true, message: '请填写列数', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    const res = await hallApi.list()
    rows.value = res.data || []
  } catch (e) {
    rows.value = []
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, { id: null, hallName: '', rowCount: 12, colCount: 16, description: '', status: 1 })
  dialogVisible.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id,
    hallName: row.hallName,
    rowCount: row.rowCount,
    colCount: row.colCount,
    description: row.description || '',
    status: row.status
  })
  dialogVisible.value = true
}

async function save() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      if (form.id) {
        await hallApi.update(form.id, form)
        ElMessage.success('修改成功')
      } else {
        await hallApi.create(form)
        ElMessage.success('新增成功')
      }
      dialogVisible.value = false
      load()
    } catch (e) {
      // 名称重复 / 已排过场次不能改行列，后端会给出具体原因
    } finally {
      saving.value = false
    }
  })
}

async function toggleStatus(row) {
  try {
    await hallApi.update(row.id, { ...row, status: row.status === 1 ? 0 : 1 })
    ElMessage.success(row.status === 1 ? '已停用' : '已启用')
    load()
  } catch (e) {
    /* 已提示 */
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除演出厅「${row.hallName}」吗？有场次的厅无法删除，建议改为停用。`,
      '删除确认',
      { type: 'warning', confirmButtonText: '确定删除', cancelButtonText: '取消' }
    )
  } catch (e) {
    return
  }
  try {
    await hallApi.remove(row.id)
    ElMessage.success('删除成功')
    load()
  } catch (e) {
    /* 有场次时后端会拒绝 */
  }
}

onMounted(load)
</script>

<style scoped>
.head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
}

.hall-name {
  font-weight: 600;
  font-size: 13.5px;
}

.hall-sub {
  font-size: 11.5px;
  color: #a2aebe;
  margin-top: 2px;
}

.layout {
  font-size: 12.5px;
  color: #5c6b7f;
}

.num-bold {
  font-weight: 700;
  color: #2b3340;
}

.num-active {
  color: #2b7fff;
  font-weight: 700;
}

.num-muted {
  color: #c0cad6;
}

.hint {
  margin-left: 10px;
  color: #93a1b4;
  font-size: 12.5px;
}

.total-seats {
  font-weight: 700;
  color: #2b7fff;
  font-size: 15px;
}
</style>
