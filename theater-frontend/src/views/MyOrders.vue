<template>
  <div class="page">
    <h1 class="page-title">我的订单</h1>
    <p class="page-desc">共 {{ total }} 笔订单，待支付订单请在 15 分钟内完成付款</p>

    <div class="tabs">
      <span
        v-for="t in tabs"
        :key="t.value === null ? 'all' : t.value"
        class="tab"
        :class="{ active: status === t.value }"
        @click="pick(t.value)"
      >
        {{ t.label }}
      </span>
    </div>

    <div v-loading="loading" class="order-list">
      <div v-for="o in orders" :key="o.id" class="order-card card">
        <div class="order-head">
          <div class="order-no">
            <span class="label">订单号</span>
            <span class="val">{{ o.orderNo }}</span>
          </div>
          <el-tag :type="statusType(o.status)" effect="light" round>
            {{ statusText(o.status) }}
          </el-tag>
        </div>

        <div class="order-main">
          <div class="poster-mini" :style="{ background: miniBg(o.playTitle) }">
            {{ o.playTitle.slice(0, 1) }}
          </div>
          <div class="order-info">
            <h3>{{ o.playTitle }}</h3>
            <div class="meta">
              <span><el-icon><Calendar /></el-icon> {{ formatTime(o.sessionTime) }}</span>
              <span><el-icon><Location /></el-icon> {{ o.hallName }}</span>
            </div>
            <div class="meta">
              <span><el-icon><Tickets /></el-icon> {{ o.seatLabels }}</span>
              <span>{{ o.quantity }} 张</span>
            </div>
          </div>
          <div class="order-amount">
            <div class="amount">¥{{ o.totalAmount }}</div>
            <div class="unit">单价 ¥{{ o.unitPrice }}</div>
          </div>
        </div>

        <div class="order-foot">
          <div class="time-info">
            <span v-if="o.status === 0" class="countdown">
              <el-icon><Timer /></el-icon>
              请于 {{ formatTime(o.expireTime) }} 前完成支付
            </span>
            <span v-else-if="o.status === 1 && o.payTime" class="paid-time">
              支付时间 {{ formatTime(o.payTime) }}
            </span>
            <span v-else-if="o.status === 2 && o.cancelTime" class="paid-time">
              取消时间 {{ formatTime(o.cancelTime) }}
            </span>
          </div>

          <div class="actions">
            <template v-if="o.status === 0">
              <el-button size="small" round @click="cancel(o)">取消订单</el-button>
              <el-button size="small" round type="primary" :loading="payingId === o.id" @click="pay(o)">
                立即支付
              </el-button>
            </template>
            <template v-else>
              <el-button
                v-if="canSelfRefund(o)"
                size="small"
                round
                plain
                type="danger"
                :loading="refundingId === o.id"
                @click="askRefund(o)"
              >
                申请退票
              </el-button>
              <el-button size="small" round text @click="showDetail(o)">订单详情</el-button>
            </template>
          </div>
        </div>
      </div>

      <div v-if="!loading && orders.length === 0" class="card empty-box">
        <el-empty description="还没有订单，去看看有什么好戏吧">
          <el-button class="btn-brand" round @click="$router.push('/')">浏览剧目</el-button>
        </el-empty>
      </div>
    </div>

    <div class="pager" v-if="total > pageSize">
      <el-pagination
        background
        layout="prev, pager, next"
        :total="total"
        :page-size="pageSize"
        :current-page="pageNum"
        @current-change="changePage"
      />
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { orderApi } from '@/api'

const loading = ref(false)
const payingId = ref(null)
const refundingId = ref(null)
const orders = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 6
const status = ref(null)

/**
 * 自助退票截止：开演前 120 分钟（与后端 theater.order.refund-cutoff-minutes 对应）
 * 前端只负责隐藏按钮，真正的拦截在后端 —— 用户改了 JS 也退不掉。
 */
const REFUND_CUTOFF_MINUTES = 120

function canSelfRefund(o) {
  if (o.status !== 1 || !o.sessionTime) return false
  const start = new Date(o.sessionTime.replace('T', ' ').replace(/-/g, '/')).getTime()
  return start - Date.now() > REFUND_CUTOFF_MINUTES * 60 * 1000
}

const tabs = [
  { label: '全部', value: null },
  { label: '待支付', value: 0 },
  { label: '已支付', value: 1 },
  { label: '已取消', value: 2 },
  { label: '已完成', value: 3 }
]

const statusMap = {
  0: { text: '待支付', type: 'warning' },
  1: { text: '已支付', type: 'success' },
  2: { text: '已取消', type: 'info' },
  3: { text: '已完成', type: 'primary' }
}

function statusText(s) {
  return statusMap[s]?.text || '未知'
}

function statusType(s) {
  return statusMap[s]?.type || 'info'
}

function formatTime(str) {
  return str ? str.replace('T', ' ').slice(0, 16) : ''
}

const miniColors = [
  'linear-gradient(140deg, #2b7fff, #5aa9ff)',
  'linear-gradient(140deg, #1f8fd8, #56c8d8)',
  'linear-gradient(140deg, #3ec6a0, #7ee0c2)',
  'linear-gradient(140deg, #3a6fd8, #6f9cf0)'
]

function miniBg(title) {
  let sum = 0
  for (const ch of title || '') sum += ch.charCodeAt(0)
  return miniColors[sum % miniColors.length]
}

async function load() {
  loading.value = true
  try {
    const res = await orderApi.my({ pageNum: pageNum.value, pageSize, status: status.value })
    orders.value = res.data.list || []
    total.value = res.data.total || 0
  } catch (e) {
    orders.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function pick(v) {
  status.value = v
  pageNum.value = 1
  load()
}

function changePage(p) {
  pageNum.value = p
  load()
}

async function pay(o) {
  payingId.value = o.id
  try {
    await orderApi.pay(o.id)
    ElMessage.success('支付成功，请凭订单号入场')
    await load()
  } catch (e) {
    await load()
  } finally {
    payingId.value = null
  }
}

async function cancel(o) {
  try {
    await ElMessageBox.confirm('取消后座位将立即释放，确定取消这笔订单吗？', '取消订单', {
      confirmButtonText: '确定取消',
      cancelButtonText: '再想想',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await orderApi.cancel(o.id)
    ElMessage.success('订单已取消')
  } catch (e) {
    /* 订单状态可能已被超时任务改变，提示已由拦截器弹出 */
  }
  await load()
}

/**
 * 申请退票
 * 用 prompt 而不是 confirm：退票原因要写进退款流水，后台按原因统计时才有数据。
 * 但允许留空 —— 强制填只会让用户随便敲两个字。
 */
async function askRefund(o) {
  let reason = ''
  try {
    const { value } = await ElMessageBox.prompt(
      `<div style="line-height:1.9;font-size:13.5px;margin-bottom:8px">
        订单 <b>${o.orderNo}</b><br/>
        剧目 <b>${o.playTitle}</b>　座位 <b>${o.seatLabels}</b><br/>
        退款金额 <b style="color:#e6483d">¥${o.payAmount || o.totalAmount}</b>
       </div>
       <div style="font-size:12.5px;color:#8b99ac">
         开演前 2 小时内无法自助退票，如需退票请联系客服；退款将在 1-3 个工作日原路退回。
       </div>`,
      '申请退票',
      {
        dangerouslyUseHTMLString: true,
        confirmButtonText: '确认退票',
        cancelButtonText: '再想想',
        inputPlaceholder: '退票原因（选填，例如：临时有事）',
        inputType: 'textarea',
        inputValidator: () => true,
        type: 'warning'
      }
    )
    reason = value || ''
  } catch (e) {
    return
  }

  refundingId.value = o.id
  try {
    await orderApi.refundByUser(o.id, { reason })
    ElMessage.success('退票成功，票款将在 1-3 个工作日原路退回')
  } catch (e) {
    /* 已由拦截器提示（如距开演不足 2 小时、订单已退款） */
  } finally {
    refundingId.value = null
  }
  await load()
}

/** 订单详情：额外拉一次详情接口，才能拿到退款记录（列表接口不返回） */
async function showDetail(o) {
  let refund = null
  try {
    const res = await orderApi.detail(o.id)
    refund = res.data.refund
  } catch (e) {
    /* 详情拉不到就按列表数据展示 */
  }
  const refundBlock = refund
    ? `<div style="margin-top:8px;padding-top:8px;border-top:1px dashed #eef3fa">
         <div><b>退款单号：</b>${refund.refundNo}</div>
         <div><b>退款金额：</b><span style="color:#e6483d;font-weight:700">¥${refund.amount}</span></div>
         <div><b>退款时间：</b>${formatTime(refund.createTime)}</div>
         <div><b>退票原因：</b>${refund.reason || '—'}</div>
       </div>`
    : ''
  ElMessageBox.alert(
    `<div style="line-height:2;font-size:13.5px">
      <div><b>订单号：</b>${o.orderNo}</div>
      <div><b>剧目：</b>${o.playTitle}</div>
      <div><b>场次：</b>${formatTime(o.sessionTime)}</div>
      <div><b>演出厅：</b>${o.hallName}</div>
      <div><b>座位：</b>${o.seatLabels}</div>
      <div><b>单价：</b>¥${o.unitPrice} × ${o.quantity} 张</div>
      <div><b>实付：</b><span style="color:#e6483d;font-weight:700">¥${o.payAmount || o.totalAmount}</span></div>
      <div><b>下单时间：</b>${formatTime(o.createTime)}</div>
      ${refundBlock}
    </div>`,
    '订单详情',
    { dangerouslyUseHTMLString: true, confirmButtonText: '关闭' }
  )
}

onMounted(load)
</script>

<style scoped>
.tabs {
  display: flex;
  gap: 8px;
  margin-bottom: 20px;
  flex-wrap: wrap;
}

.tab {
  padding: 7px 18px;
  border-radius: 22px;
  font-size: 13.5px;
  color: #5a6b80;
  background: #fff;
  cursor: pointer;
  transition: all 0.18s;
  box-shadow: 0 2px 10px rgba(43, 127, 255, 0.06);
}

.tab:hover {
  color: var(--brand);
}

.tab.active {
  background: linear-gradient(135deg, #2b7fff, #4facfe);
  color: #fff;
  font-weight: 600;
  box-shadow: 0 6px 18px rgba(43, 127, 255, 0.28);
}

.order-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-height: 160px;
}

.order-card {
  padding: 0;
  overflow: hidden;
}

.order-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 13px 20px;
  background: #f9fbfe;
  border-bottom: 1px solid #eef3fa;
}

.order-no {
  font-size: 12.5px;
  color: #8b99ac;
  display: flex;
  gap: 7px;
}

.order-no .val {
  color: #5a6b80;
  font-family: 'SF Mono', Consolas, monospace;
}

.order-main {
  display: flex;
  gap: 16px;
  padding: 18px 20px;
  align-items: flex-start;
}

.poster-mini {
  width: 58px;
  height: 78px;
  border-radius: 8px;
  display: grid;
  place-items: center;
  color: #fff;
  font-size: 24px;
  font-weight: 800;
  flex-shrink: 0;
  font-family: 'Songti SC', serif;
}

.order-info {
  flex: 1;
  min-width: 0;
}

.order-info h3 {
  margin: 0 0 10px;
  font-size: 16px;
}

.meta {
  display: flex;
  flex-wrap: wrap;
  gap: 18px;
  font-size: 12.5px;
  color: #8b99ac;
  margin-bottom: 6px;
}

.meta span {
  display: flex;
  align-items: center;
  gap: 5px;
}

.order-amount {
  text-align: right;
  flex-shrink: 0;
}

.order-amount .amount {
  font-size: 21px;
  font-weight: 800;
  color: #e6483d;
}

.order-amount .unit {
  font-size: 11.5px;
  color: #a2aebe;
  margin-top: 3px;
}

.order-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px 20px;
  border-top: 1px dashed #eef3fa;
  background: #fdfefe;
}

.time-info {
  font-size: 12.5px;
  color: #8b99ac;
}

.countdown {
  display: flex;
  align-items: center;
  gap: 5px;
  color: #e6a23c;
}

.paid-time {
  color: #a2aebe;
}

.actions {
  display: flex;
  gap: 8px;
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: 28px;
}
</style>
