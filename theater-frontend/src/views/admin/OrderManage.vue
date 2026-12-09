<template>
  <div>
    <div class="head">
      <div>
        <h1 class="page-title">订单管理</h1>
        <p class="page-desc">查看全部用户的购票订单，可办理退票</p>
      </div>
    </div>

    <div class="card">
      <el-form :inline="true" class="filter">
        <el-form-item label="关键词">
          <el-input
            v-model="query.keyword"
            placeholder="订单号 / 剧目名称"
            clearable
            style="width: 210px"
            @keyup.enter="search"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
            <el-option v-for="(v, k) in statusMap" :key="k" :label="v.text" :value="Number(k)" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="RefreshLeft" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="rows" v-loading="loading" stripe style="width: 100%">
        <el-table-column prop="orderNo" label="订单号" width="190">
          <template #default="{ row }">
            <span class="mono">{{ row.orderNo }}</span>
          </template>
        </el-table-column>
        <el-table-column label="下单人" width="110">
          <template #default="{ row }">
            {{ row.nickname || row.username || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="playTitle" label="剧目" min-width="130" show-overflow-tooltip />
        <el-table-column label="场次时间" width="150">
          <template #default="{ row }">{{ formatTime(row.sessionTime) }}</template>
        </el-table-column>
        <el-table-column prop="seatLabels" label="座位" min-width="130" show-overflow-tooltip />
        <el-table-column label="金额" width="100" align="right">
          <template #default="{ row }">
            <span class="amount">¥{{ row.totalAmount }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="95" align="center">
          <template #default="{ row }">
            <el-tag :type="statusMap[row.status]?.type" size="small" effect="light">
              {{ statusMap[row.status]?.text }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="下单时间" width="150">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="detail(row)">详情</el-button>
            <el-button
              v-if="canRefund && row.status === 1"
              link
              type="danger"
              @click="refund(row)"
            >
              退票
            </el-button>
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
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, RefreshLeft } from '@element-plus/icons-vue'
import { orderApi } from '@/api'
import { useUserStore } from '@/store/user'

const userStore = useUserStore()
const canRefund = computed(() => userStore.hasPerm('order:refund'))

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', status: null })

const statusMap = {
  0: { text: '待支付', type: 'warning' },
  1: { text: '已支付', type: 'success' },
  2: { text: '已取消', type: 'info' },
  3: { text: '已完成', type: 'primary' }
}

function formatTime(str) {
  return str ? str.replace('T', ' ').slice(0, 16) : ''
}

async function load() {
  loading.value = true
  try {
    const res = await orderApi.adminList(query)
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
  query.keyword = ''
  query.status = null
  query.pageNum = 1
  load()
}

function detail(row) {
  ElMessageBox.alert(
    `<div style="line-height:2;font-size:13.5px">
      <div><b>订单号：</b>${row.orderNo}</div>
      <div><b>下单人：</b>${row.nickname || row.username || '-'}</div>
      <div><b>剧目：</b>${row.playTitle}</div>
      <div><b>演出厅：</b>${row.hallName}</div>
      <div><b>场次：</b>${formatTime(row.sessionTime)}</div>
      <div><b>座位：</b>${row.seatLabels}</div>
      <div><b>单价 × 数量：</b>¥${row.unitPrice} × ${row.quantity}</div>
      <div><b>订单金额：</b>¥${row.totalAmount}</div>
      <div><b>实付金额：</b><span style="color:#e6483d;font-weight:700">¥${row.payAmount}</span></div>
      <div><b>下单时间：</b>${formatTime(row.createTime)}</div>
      <div><b>支付时间：</b>${formatTime(row.payTime) || '—'}</div>
    </div>`,
    '订单详情',
    { dangerouslyUseHTMLString: true, confirmButtonText: '关闭' }
  )
}

async function refund(row) {
  try {
    await ElMessageBox.confirm(
      `确定为订单 ${row.orderNo} 办理退票吗？<br/>退款金额 <b style="color:#e6483d">¥${row.payAmount}</b>，座位将立即释放。`,
      '退票确认',
      { dangerouslyUseHTMLString: true, type: 'warning', confirmButtonText: '确认退票', cancelButtonText: '取消' }
    )
  } catch (e) {
    return
  }
  try {
    await orderApi.refund(row.id)
    ElMessage.success('退票成功')
  } catch (e) {
    /* 例如演出已开始、订单状态已变化，提示已由拦截器弹出 */
  }
  load()
}

onMounted(load)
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

.mono {
  font-family: 'SF Mono', Consolas, monospace;
  font-size: 12.5px;
  color: #5a6b80;
}

.amount {
  color: #e6483d;
  font-weight: 600;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 18px;
}
</style>
