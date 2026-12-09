<template>
  <div>
    <div class="head">
      <div>
        <h1 class="page-title">订单管理</h1>
        <p class="page-desc">查看全部用户的购票订单，可办理退票</p>
      </div>
      <el-button :icon="Tickets" round @click="openRefunds">退款记录</el-button>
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

    <!-- 退款记录：订单状态只能说明「现在是什么」，这里才是可对账的流水 -->
    <el-dialog v-model="refundVisible" title="退款记录" width="min(1240px, 94vw)" top="6vh">
      <el-form :inline="true" class="filter">
        <el-form-item label="关键词">
          <el-input
            v-model="refundQuery.keyword"
            placeholder="退款单号 / 订单号 / 剧目 / 用户"
            clearable
            style="width: 240px"
            @keyup.enter="searchRefunds"
          />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="refundQuery.refundType" placeholder="全部" clearable style="width: 140px">
            <el-option label="用户自助" :value="1" />
            <el-option label="管理员代退" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="searchRefunds">查询</el-button>
          <el-button :icon="RefreshLeft" @click="resetRefunds">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="refundRows" v-loading="refundLoading" stripe max-height="480" class="refund-table">
        <el-table-column prop="refundNo" label="退款单号" width="190">
          <template #default="{ row }"><span class="mono">{{ row.refundNo }}</span></template>
        </el-table-column>
        <el-table-column prop="orderNo" label="订单号" width="195">
          <template #default="{ row }"><span class="mono">{{ row.orderNo }}</span></template>
        </el-table-column>
        <el-table-column prop="playTitle" label="剧目" min-width="90" show-overflow-tooltip />
        <el-table-column label="用户" width="96">
          <template #default="{ row }">{{ row.nickname || row.username || '-' }}</template>
        </el-table-column>
        <el-table-column label="金额" width="84" align="right">
          <template #default="{ row }"><span class="amount">¥{{ row.amount }}</span></template>
        </el-table-column>
        <el-table-column label="类型" width="100" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="light" :type="row.refundType === 1 ? 'success' : 'info'">
              {{ row.refundType === 1 ? '用户自助' : '管理员代退' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="原因" min-width="100" show-overflow-tooltip>
          <template #default="{ row }">{{ row.reason || '—' }}</template>
        </el-table-column>
        <el-table-column prop="operator" label="操作人" width="126" show-overflow-tooltip />
        <el-table-column label="退款时间" width="152">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          background
          layout="total, prev, pager, next, sizes"
          :total="refundTotal"
          :page-size="refundQuery.pageSize"
          :current-page="refundQuery.pageNum"
          :page-sizes="[10, 20, 50]"
          @current-change="(p) => { refundQuery.pageNum = p; loadRefunds() }"
          @size-change="(s) => { refundQuery.pageSize = s; refundQuery.pageNum = 1; loadRefunds() }"
        />
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, RefreshLeft, Tickets } from '@element-plus/icons-vue'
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

async function detail(row) {
  // 明细拉一次详情接口：列表不带退款记录，详情里才有
  let refund = null
  try {
    const res = await orderApi.detail(row.id)
    refund = res.data.refund
  } catch (e) {
    /* 拉不到就按列表数据展示 */
  }
  const refundBlock = refund
    ? `<div style="margin-top:8px;padding-top:8px;border-top:1px dashed #eef3fa">
         <div><b>退款单号：</b>${refund.refundNo}</div>
         <div><b>退款金额：</b><span style="color:#e6483d;font-weight:700">¥${refund.amount}</span></div>
         <div><b>退款类型：</b>${refund.refundType === 1 ? '用户自助' : '管理员代退'}</div>
         <div><b>操作人：</b>${refund.operator || '—'}</div>
         <div><b>退款时间：</b>${formatTime(refund.createTime)}</div>
         <div><b>退票原因：</b>${refund.reason || '—'}</div>
       </div>`
    : ''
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
      ${refundBlock}
    </div>`,
    '订单详情',
    { dangerouslyUseHTMLString: true, confirmButtonText: '关闭' }
  )
}

async function refund(row) {
  let reason = ''
  try {
    const { value } = await ElMessageBox.prompt(
      `确定为订单 <b>${row.orderNo}</b> 办理退票吗？<br/>退款金额 <b style="color:#e6483d">¥${row.payAmount}</b>，座位将立即释放。<br/>
       <span style="font-size:12.5px;color:#8b99ac">管理员代退不受「开演前 2 小时」限制，但演出已开始的不能退。</span>`,
      '退票确认',
      {
        dangerouslyUseHTMLString: true,
        type: 'warning',
        confirmButtonText: '确认退票',
        cancelButtonText: '取消',
        inputPlaceholder: '退票原因（选填，会记入退款流水）',
        inputType: 'textarea',
        inputValidator: () => true
      }
    )
    reason = value || ''
  } catch (e) {
    return
  }
  try {
    await orderApi.refund(row.id, { reason })
    ElMessage.success('退票成功')
  } catch (e) {
    /* 例如演出已开始、订单状态已变化，提示已由拦截器弹出 */
  }
  load()
  if (refundVisible.value) loadRefunds()
}

// ---------------- 退款记录 ----------------
const refundVisible = ref(false)
const refundLoading = ref(false)
const refundRows = ref([])
const refundTotal = ref(0)
const refundQuery = reactive({ pageNum: 1, pageSize: 10, keyword: '', refundType: null })

async function openRefunds() {
  refundVisible.value = true
  refundQuery.pageNum = 1
  await loadRefunds()
}

async function loadRefunds() {
  refundLoading.value = true
  try {
    const res = await orderApi.refundRecords(refundQuery)
    refundRows.value = res.data.list || []
    refundTotal.value = res.data.total || 0
  } catch (e) {
    refundRows.value = []
    refundTotal.value = 0
  } finally {
    refundLoading.value = false
  }
}

function searchRefunds() {
  refundQuery.pageNum = 1
  loadRefunds()
}

function resetRefunds() {
  refundQuery.keyword = ''
  refundQuery.refundType = null
  refundQuery.pageNum = 1
  loadRefunds()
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

/* 退款记录表的单号是 23 位，正常字号会把列撑到换行，这里单独压小一点 */
.refund-table :deep(.mono) {
  font-size: 11.5px;
  letter-spacing: -0.2px;
}
</style>
