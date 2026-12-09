<template>
  <div>
    <div class="head">
      <div>
        <h1 class="page-title">场次管理</h1>
        <p class="page-desc">为剧目安排演出场次，新增场次时会按演出厅自动生成座位</p>
      </div>
      <el-button v-if="canAdd" type="primary" :icon="Plus" @click="openCreate">新增场次</el-button>
    </div>

    <div class="card">
      <el-form :inline="true" class="filter">
        <el-form-item label="剧目">
          <el-select v-model="query.playId" placeholder="全部剧目" clearable filterable style="width: 200px">
            <el-option v-for="p in playOptions" :key="p.id" :label="p.title" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
            <el-option label="售票中" :value="1" />
            <el-option label="已停售" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="RefreshLeft" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="rows" v-loading="loading" stripe style="width: 100%">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="playTitle" label="剧目" min-width="150" show-overflow-tooltip />
        <el-table-column prop="hallName" label="演出厅" width="140" show-overflow-tooltip />
        <el-table-column label="开演时间" width="160">
          <template #default="{ row }">{{ formatTime(row.startTime) }}</template>
        </el-table-column>
        <el-table-column label="票价" width="100">
          <template #default="{ row }">
            <span class="price">¥{{ row.price }}</span>
          </template>
        </el-table-column>
        <el-table-column label="售票情况" width="170">
          <template #default="{ row }">
            <div class="sold-cell">
              <el-progress
                :percentage="soldPct(row)"
                :stroke-width="7"
                :show-text="false"
                :color="progressColor(row)"
              />
              <span class="sold-text">{{ row.soldSeats }} / {{ row.totalSeats }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small" effect="light">
              {{ row.status === 1 ? '售票中' : '已停售' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button v-if="canEdit" link type="primary" @click="openEdit(row)">编辑</el-button>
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑场次' : '新增场次'" width="560px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="82px">
        <el-form-item label="剧目" prop="playId">
          <el-select v-model="form.playId" placeholder="请选择剧目" filterable style="width: 100%">
            <el-option v-for="p in playOptions" :key="p.id" :label="`${p.title}（${p.duration}分钟）`" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="演出厅" prop="hallId">
          <el-select v-model="form.hallId" placeholder="请选择演出厅" style="width: 100%">
            <el-option
              v-for="h in hallOptions"
              :key="h.id"
              :label="`${h.hallName}（${h.rowCount}排 × ${h.colCount}座）`"
              :value="h.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="开演时间" prop="startTime">
          <el-date-picker
            v-model="form.startTime"
            type="datetime"
            placeholder="选择开演时间"
            value-format="YYYY-MM-DDTHH:mm:ss"
            format="YYYY-MM-DD HH:mm"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="票价" prop="price">
          <el-input-number v-model="form.price" :min="1" :max="10000" :step="10" :precision="2" />
          <span class="hint">元 / 张</span>
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :label="1">售票中</el-radio>
            <el-radio :label="0">已停售</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-alert
          v-if="!form.id"
          type="info"
          :closable="false"
          title="新增场次后，系统会自动按演出厅的排数 × 座数生成全部座位"
          show-icon
        />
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
import { playApi, sessionApi } from '@/api'
import { useUserStore } from '@/store/user'

const userStore = useUserStore()
const canAdd = computed(() => userStore.hasPerm('session:add'))
const canEdit = computed(() => userStore.hasPerm('session:edit'))
const canDelete = computed(() => userStore.hasPerm('session:delete'))

const loading = ref(false)
const saving = ref(false)
const rows = ref([])
const total = ref(0)
const playOptions = ref([])
const hallOptions = ref([])

const query = reactive({ pageNum: 1, pageSize: 10, playId: null, status: null })

const dialogVisible = ref(false)
const formRef = ref()
const form = reactive({
  id: null,
  playId: null,
  hallId: null,
  startTime: '',
  price: 180,
  status: 1
})

const rules = {
  playId: [{ required: true, message: '请选择剧目', trigger: 'change' }],
  hallId: [{ required: true, message: '请选择演出厅', trigger: 'change' }],
  startTime: [{ required: true, message: '请选择开演时间', trigger: 'change' }],
  price: [{ required: true, message: '请填写票价', trigger: 'blur' }]
}

function formatTime(str) {
  return str ? str.replace('T', ' ').slice(0, 16) : ''
}

function soldPct(row) {
  if (!row.totalSeats) return 0
  return Math.round((row.soldSeats / row.totalSeats) * 100)
}

function progressColor(row) {
  const p = soldPct(row)
  if (p >= 90) return '#f56c6c'
  if (p >= 60) return '#e6a23c'
  return '#2b7fff'
}

async function loadOptions() {
  // 用 allSettled：剧目下拉需要 play:list，演出厅是公开接口。
  // 万一账号没有 play:list，也不该让整个页面白屏
  const [pres, hres] = await Promise.allSettled([
    playApi.adminList({ pageNum: 1, pageSize: 200 }),
    sessionApi.halls()
  ])
  playOptions.value = pres.status === 'fulfilled' ? (pres.value.data.list || []) : []
  hallOptions.value = hres.status === 'fulfilled' ? (hres.value.data || []) : []
}

async function load() {
  loading.value = true
  try {
    const res = await sessionApi.adminList(query)
    rows.value = res.data.list || []
    total.value = res.data.total || 0
  } catch (e) {
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  load()
}

function reset() {
  query.playId = null
  query.status = null
  query.pageNum = 1
  load()
}

function openCreate() {
  Object.assign(form, { id: null, playId: null, hallId: null, startTime: '', price: 180, status: 1 })
  dialogVisible.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id,
    playId: row.playId,
    hallId: row.hallId,
    // 后端返回的 LocalDateTime 序列化为 ISO 格式，date-picker 的 value-format 与之保持一致
    startTime: row.startTime,
    price: Number(row.price),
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
        await sessionApi.update(form.id, form)
        ElMessage.success('修改成功')
      } else {
        await sessionApi.create(form)
        ElMessage.success('新增成功，座位已自动生成')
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

async function remove(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除场次「${row.playTitle} · ${formatTime(row.startTime)}」吗？`,
      '删除确认',
      { type: 'warning', confirmButtonText: '确定删除', cancelButtonText: '取消' }
    )
  } catch (e) {
    return
  }
  try {
    await sessionApi.remove(row.id)
    ElMessage.success('删除成功')
    load()
  } catch (e) {
    /* 有订单时会提示无法删除 */
  }
}

onMounted(async () => {
  await loadOptions()
  await load()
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

.price {
  color: #e6483d;
  font-weight: 600;
}

.sold-cell {
  display: flex;
  align-items: center;
  gap: 9px;
}

.sold-cell :deep(.el-progress) {
  flex: 1;
}

.sold-text {
  font-size: 12px;
  color: #8b99ac;
  width: 58px;
  text-align: right;
  flex-shrink: 0;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 18px;
}

.hint {
  margin-left: 8px;
  color: #93a1b4;
  font-size: 12.5px;
}
</style>
