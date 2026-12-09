<template>
  <div>
    <div class="head">
      <div>
        <h1 class="page-title">剧目管理</h1>
        <p class="page-desc">维护剧院在演剧目，下架后前台不再展示</p>
      </div>
      <el-button v-if="canAdd" type="primary" :icon="Plus" @click="openCreate">新增剧目</el-button>
    </div>

    <div class="card">
      <el-form :inline="true" class="filter">
        <el-form-item label="名称">
          <el-input v-model="query.keyword" placeholder="剧目名称 / 导演" clearable style="width: 190px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="分类">
          <el-select v-model="query.category" placeholder="全部" clearable style="width: 130px">
            <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
            <el-option label="上架" :value="1" />
            <el-option label="下架" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="RefreshLeft" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="rows" v-loading="loading" stripe style="width: 100%">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="剧目" min-width="200">
          <template #default="{ row }">
            <div class="play-cell">
              <div class="mini-poster">
                <img v-if="row.poster" :src="fileUrl(row.poster)" alt="" />
                <template v-else>{{ row.title.slice(0, 1) }}</template>
              </div>
              <div>
                <div class="play-title">{{ row.title }}</div>
                <div class="play-sub">{{ row.director || '未填导演' }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="category" label="分类" width="100">
          <template #default="{ row }">
            <el-tag effect="plain" size="small">{{ row.category }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="duration" label="时长" width="90">
          <template #default="{ row }">{{ row.duration }} 分钟</template>
        </el-table-column>
        <el-table-column label="在售场次" width="100" align="center">
          <template #default="{ row }">
            <span :class="row.sessionCount > 0 ? 'num-active' : 'num-muted'">{{ row.sessionCount || 0 }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="light" size="small">
              {{ row.status === 1 ? '上架' : '下架' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <el-button v-if="canEdit" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="canEdit" link type="primary" @click="toggleStatus(row)">
              {{ row.status === 1 ? '下架' : '上架' }}
            </el-button>
            <el-button v-if="canDelete" link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          background
          layout="total, prev, pager, next, sizes"
          :total="total"
          :page-size="query.pageSize"
          :current-page="query.pageNum"
          :page-sizes="[10, 20, 50]"
          @current-change="(p) => { query.pageNum = p; load() }"
          @size-change="(s) => { query.pageSize = s; query.pageNum = 1; load() }"
        />
      </div>
    </div>

    <!-- 新增 / 编辑对话框 -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑剧目' : '新增剧目'" width="620px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="82px">
        <el-form-item label="剧目名称" prop="title">
          <el-input v-model="form.title" placeholder="如：雷雨" maxlength="100" />
        </el-form-item>
        <el-form-item label="分类" prop="category">
          <el-select v-model="form.category" placeholder="请选择分类" style="width: 100%">
            <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="导演">
          <el-input v-model="form.director" placeholder="导演姓名" />
        </el-form-item>
        <el-form-item label="主演">
          <el-input v-model="form.actors" placeholder="多位演员用英文逗号分隔" />
        </el-form-item>
        <el-form-item label="时长" prop="duration">
          <el-input-number v-model="form.duration" :min="10" :max="480" :step="5" />
          <span class="hint">分钟</span>
        </el-form-item>
        <el-form-item label="海报">
          <div class="poster-field">
            <el-upload
              :show-file-list="false"
              :before-upload="beforePosterUpload"
              :http-request="doPosterUpload"
              accept="image/jpeg,image/png,image/webp,image/gif"
            >
              <div v-loading="uploading" class="poster-box">
                <img v-if="form.poster" :src="fileUrl(form.poster)" alt="海报" />
                <div v-else class="poster-empty">
                  <el-icon><Plus /></el-icon>
                  <span>上传海报</span>
                </div>
              </div>
            </el-upload>
            <div class="poster-tip">
              <p>竖版 3:4 效果最好，≤5MB</p>
              <p>支持 jpg / png / webp / gif</p>
              <p v-if="form.poster" class="poster-path" :title="form.poster">
                已上传：{{ form.poster.split('/').pop() }}
              </p>
              <el-button v-if="form.poster" link type="danger" size="small" @click="form.poster = ''">
                移除海报
              </el-button>
            </div>
          </div>
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :label="1">上架</el-radio>
            <el-radio :label="0">下架</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="剧情简介">
          <el-input v-model="form.description" type="textarea" :rows="4" maxlength="500" show-word-limit />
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
import { playApi, uploadApi } from '@/api'
import { fileUrl } from '@/utils/image'
import { useUserStore } from '@/store/user'

const userStore = useUserStore()
const canAdd = computed(() => userStore.hasPerm('play:add'))
const canEdit = computed(() => userStore.hasPerm('play:edit'))
const canDelete = computed(() => userStore.hasPerm('play:delete'))

const categories = ['话剧', '音乐剧', '儿童剧', '戏曲', '舞剧']

const loading = ref(false)
const saving = ref(false)
const rows = ref([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', category: '', status: null })

const dialogVisible = ref(false)
const formRef = ref()
const uploading = ref(false)
const form = reactive({
  id: null,
  title: '',
  category: '',
  director: '',
  actors: '',
  duration: 120,
  poster: '',
  description: '',
  status: 1
})

const rules = {
  title: [{ required: true, message: '请输入剧目名称', trigger: 'blur' }],
  category: [{ required: true, message: '请选择分类', trigger: 'change' }],
  duration: [{ required: true, message: '请填写时长', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    const res = await playApi.adminList(query)
    rows.value = res.data.list || []
    total.value = res.data.total || 0
  } catch (e) {
    // 无权限或接口异常：保留空列表，提示已由请求拦截器弹出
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
  query.keyword = ''
  query.category = ''
  query.status = null
  query.pageNum = 1
  load()
}

function openCreate() {
  Object.assign(form, {
    id: null,
    title: '',
    category: '',
    director: '',
    actors: '',
    duration: 120,
    poster: '',
    description: '',
    status: 1
  })
  dialogVisible.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id,
    title: row.title,
    category: row.category,
    director: row.director,
    actors: row.actors,
    duration: row.duration,
    poster: row.poster || '',
    description: row.description,
    status: row.status
  })
  dialogVisible.value = true
}

/** 选图后先在前端挡一道，省得把 10MB 的图传给后端再被拒 */
function beforePosterUpload(file) {
  const allow = ['image/jpeg', 'image/png', 'image/webp', 'image/gif']
  if (!allow.includes(file.type)) {
    ElMessage.error('只支持 jpg / png / webp / gif 格式')
    return false
  }
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.error('图片不能超过 5MB，请压缩后再上传')
    return false
  }
  return true
}

/** 自定义上传：走统一封装的 axios，自动带 token，失败提示由拦截器统一弹 */
async function doPosterUpload(options) {
  uploading.value = true
  try {
    const res = await uploadApi.poster(options.file)
    form.poster = res.data.url
    ElMessage.success('海报上传成功')
  } catch (e) {
    // 失败提示已由请求拦截器弹出，这里只保证 loading 能关掉
  } finally {
    uploading.value = false
  }
}

async function save() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      if (form.id) {
        await playApi.update(form.id, form)
        ElMessage.success('修改成功')
      } else {
        await playApi.create(form)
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

async function toggleStatus(row) {
  try {
    await playApi.update(row.id, { ...row, status: row.status === 1 ? 0 : 1 })
    ElMessage.success(row.status === 1 ? '已下架' : '已上架')
    load()
  } catch (e) {
    /* 已提示 */
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除剧目《${row.title}》吗？删除后前台将不再展示。`,
      '删除确认',
      { type: 'warning', confirmButtonText: '确定删除', cancelButtonText: '取消' }
    )
  } catch (e) {
    return
  }
  try {
    await playApi.remove(row.id)
    ElMessage.success('删除成功')
    load()
  } catch (e) {
    /* 例如还有在售场次，后端会返回具体原因 */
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

.filter {
  margin-bottom: 6px;
}

.filter :deep(.el-form-item) {
  margin-bottom: 14px;
}

.play-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.mini-poster {
  width: 34px;
  height: 44px;
  border-radius: 6px;
  overflow: hidden;
  background: linear-gradient(140deg, #2b7fff, #5aa9ff);
  color: #fff;
  display: grid;
  place-items: center;
  font-size: 15px;
  font-weight: 700;
  flex-shrink: 0;
  font-family: 'Songti SC', serif;
}

.mini-poster img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.play-title {
  font-weight: 600;
  font-size: 13.5px;
}

.play-sub {
  font-size: 11.5px;
  color: #a2aebe;
  margin-top: 2px;
}

.num-active {
  color: #2b7fff;
  font-weight: 700;
}

.num-muted {
  color: #c0cad6;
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

/* ---------- 海报上传 ---------- */
.poster-field {
  display: flex;
  gap: 16px;
  align-items: flex-start;
}

.poster-box {
  width: 96px;
  height: 128px;
  border-radius: 8px;
  border: 1px dashed #cdd8e6;
  background: #f8fbff;
  display: grid;
  place-items: center;
  overflow: hidden;
  cursor: pointer;
  transition: border-color 0.2s, background 0.2s;
}

.poster-box:hover {
  border-color: #2b7fff;
  background: #f2f8ff;
}

.poster-box img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.poster-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  color: #9aabc0;
  font-size: 12px;
}

.poster-empty .el-icon {
  font-size: 20px;
}

.poster-tip {
  font-size: 12px;
  color: #9aabc0;
  line-height: 1.7;
  padding-top: 4px;
}

.poster-tip p {
  margin: 0;
}

.poster-path {
  max-width: 300px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  color: #b8c4d4;
}

.poster-tip .el-button {
  margin-top: 4px;
  padding: 0;
  height: auto;
}
</style>
