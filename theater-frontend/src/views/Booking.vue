<template>
  <div class="page booking-page" v-loading="loading">
    <el-breadcrumb separator="/" class="crumb">
      <el-breadcrumb-item :to="{ path: '/' }">正在热演</el-breadcrumb-item>
      <el-breadcrumb-item :to="{ path: `/play/${seatMap.playId}` }">
        {{ seatMap.playTitle }}
      </el-breadcrumb-item>
      <el-breadcrumb-item>选座</el-breadcrumb-item>
    </el-breadcrumb>

    <div class="booking-wrap">
      <!-- 左侧座位区 -->
      <div class="seat-panel card">
        <div class="panel-head">
          <div>
            <h2>{{ seatMap.playTitle }}</h2>
            <div class="sub">
              <span>{{ formatTime(seatMap.startTime) }}</span>
              <span class="dot">·</span>
              <span>{{ seatMap.hallName }}</span>
              <span class="dot">·</span>
              <span>¥{{ seatMap.price }} / 张</span>
            </div>
          </div>
          <el-tag type="success" effect="dark" round>
            余票 {{ seatMap.remainingSeats }} / {{ seatMap.totalSeats }}
          </el-tag>
        </div>

        <!-- 舞台 -->
        <div class="stage">
          <div class="stage-arc">舞 台</div>
          <div class="stage-glow"></div>
        </div>

        <!-- 座位图 -->
        <div class="seat-map">
          <div v-for="(rowSeats, rIdx) in seatGrid" :key="rIdx" class="seat-row">
            <span class="row-no">{{ rIdx + 1 }}</span>
            <span
              v-for="seat in rowSeats"
              :key="seat.id"
              class="seat"
              :class="seatClass(seat)"
              :title="seat.label"
              @click="toggleSeat(seat)"
            >
              {{ seat.col }}
            </span>
            <span class="row-no">{{ rIdx + 1 }}</span>
          </div>
        </div>

        <!-- 图例 -->
        <div class="legend">
          <span class="lg"><i class="box free"></i>可售</span>
          <span class="lg"><i class="box picked"></i>已选</span>
          <span class="lg"><i class="box locked"></i>锁定中</span>
          <span class="lg"><i class="box sold"></i>已售</span>
        </div>
      </div>

      <!-- 右侧结算 -->
      <div class="side card">
        <h3>选座信息</h3>

        <div class="picked-list">
          <template v-if="picked.length">
            <el-tag
              v-for="s in picked"
              :key="s.id"
              closable
              class="picked-tag"
              @close="removeSeat(s)"
            >
              {{ s.label }}
            </el-tag>
          </template>
          <div v-else class="picked-empty">请在左侧选择座位</div>
        </div>

        <div class="divider"></div>

        <div class="line">
          <span>单价</span>
          <span>¥{{ seatMap.price || 0 }}</span>
        </div>
        <div class="line">
          <span>数量</span>
          <span>{{ picked.length }} 张</span>
        </div>
        <div class="line total">
          <span>应付总额</span>
          <span class="amount">¥{{ totalAmount }}</span>
        </div>

        <el-button
          type="primary"
          class="confirm-btn"
          :loading="submitting"
          :disabled="picked.length === 0"
          @click="submit"
        >
          {{ picked.length === 0 ? '请先选择座位' : `确认下单（${picked.length} 张）` }}
        </el-button>

        <div class="notice">
          <el-icon><InfoFilled /></el-icon>
          下单后座位锁定 15 分钟，超时未支付将自动释放
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { orderApi, sessionApi } from '@/api'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const submitting = ref(false)
const seatMap = ref({})
const seats = ref([])
const picked = ref([])
const MAX = 6

const sessionId = computed(() => route.params.sessionId)

// 把一维座位数组排成二维网格，模板里按行渲染
const seatGrid = computed(() => {
  const rows = seatMap.value.rowCount || 0
  const cols = seatMap.value.colCount || 0
  const grid = []
  for (let r = 1; r <= rows; r++) {
    const line = []
    for (let c = 1; c <= cols; c++) {
      const seat = seats.value.find((s) => s.row === r && s.col === c)
      if (seat) line.push(seat)
    }
    grid.push(line)
  }
  return grid
})

const totalAmount = computed(() => {
  const price = Number(seatMap.value.price || 0)
  return (price * picked.value.length).toFixed(2)
})

function formatTime(str) {
  return str ? str.replace('T', ' ').slice(0, 16) : ''
}

function isPicked(seat) {
  return picked.value.some((s) => s.id === seat.id)
}

function seatClass(seat) {
  if (isPicked(seat)) return 'picked'
  if (seat.status === 1) return 'locked'
  if (seat.status === 2) return 'sold'
  return 'free'
}

function toggleSeat(seat) {
  if (seat.status !== 0) {
    ElMessage.warning(seat.status === 2 ? '该座位已售出' : '该座位已被他人锁定')
    return
  }
  if (isPicked(seat)) {
    removeSeat(seat)
    return
  }
  if (picked.value.length >= MAX) {
    ElMessage.warning(`单笔订单最多选择 ${MAX} 个座位`)
    return
  }
  picked.value.push(seat)
}

function removeSeat(seat) {
  picked.value = picked.value.filter((s) => s.id !== seat.id)
}

async function load() {
  loading.value = true
  try {
    const res = await sessionApi.seats(sessionId.value)
    seatMap.value = res.data
    seats.value = res.data.seats || []
  } catch (e) {
    seatMap.value = {}
    seats.value = []
  } finally {
    loading.value = false
  }
}

async function submit() {
  if (picked.value.length === 0) return
  submitting.value = true
  try {
    const payload = {
      sessionId: Number(sessionId.value),
      seatIds: picked.value.map((s) => s.id)
    }
    const res = await orderApi.create(payload)
    const order = res.data

    // 下单成功，引导立即支付
    try {
      await ElMessageBox.confirm(
        `订单号 ${order.orderNo}<br/>共 ${order.quantity} 张，应付 <b style="color:#e6483d">¥${order.totalAmount}</b><br/>座位：${order.seatLabels}`,
        '下单成功',
        {
          dangerouslyUseHTMLString: true,
          confirmButtonText: '立即支付',
          cancelButtonText: '稍后支付',
          type: 'success'
        }
      )
      await orderApi.pay(order.id)
      ElMessage.success('支付成功，请凭订单号入场')
    } catch (e) {
      // 用户选了「稍后支付」：座位已锁定，必须明确告知截止时间，否则用户以为没下单成功
      if (e === 'cancel' || e === 'close') {
        ElMessage.info('座位已为你锁定 15 分钟，请在「我的订单」中尽快完成支付')
      }
      // 其余情况（支付失败）提示已由请求拦截器统一弹出
    }
    router.replace('/orders')
  } catch (e) {
    // 下单失败（座位被抢等），刷新座位图让用户看到最新状态
    await load()
    picked.value = []
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.crumb {
  margin-bottom: 18px;
}

.booking-wrap {
  display: grid;
  grid-template-columns: 1fr 320px;
  gap: 20px;
  align-items: start;
}

.seat-panel {
  padding: 24px;
}

.panel-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 22px;
}

.panel-head h2 {
  margin: 0 0 7px;
  font-size: 20px;
}

.sub {
  font-size: 13px;
  color: #8b99ac;
  display: flex;
  align-items: center;
  gap: 6px;
}

.dot {
  color: #ccd6e2;
}

/* 舞台 */
.stage {
  position: relative;
  margin: 0 auto 8px;
  width: 76%;
  height: 46px;
  display: grid;
  place-items: center;
}

.stage-arc {
  width: 100%;
  height: 100%;
  border-radius: 0 0 50% 50% / 0 0 100% 100%;
  background: linear-gradient(180deg, #eaf4ff 0%, #d9ecff 100%);
  display: grid;
  place-items: center;
  font-size: 13px;
  letter-spacing: 7px;
  color: #7aa7e0;
  font-weight: 600;
  border-bottom: 2px solid #bcdcff;
}

.stage-glow {
  position: absolute;
  bottom: -26px;
  width: 70%;
  height: 30px;
  background: radial-gradient(ellipse, rgba(43, 127, 255, 0.14), transparent 70%);
}

/* 座位网格 */
.seat-map {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 7px;
  padding: 32px 0 10px;
  overflow-x: auto;
}

.seat-row {
  display: flex;
  align-items: center;
  gap: 6px;
}

.row-no {
  width: 18px;
  text-align: center;
  font-size: 11px;
  color: #b6c2d2;
  flex-shrink: 0;
}

.seat {
  width: 27px;
  height: 27px;
  border-radius: 6px 6px 4px 4px;
  display: grid;
  place-items: center;
  font-size: 10px;
  cursor: pointer;
  transition: all 0.15s;
  user-select: none;
  flex-shrink: 0;
}

.seat.free {
  background: #fff;
  border: 1.5px solid #b7d3f5;
  color: #93aecb;
}

.seat.free:hover {
  background: #e8f3ff;
  border-color: var(--brand);
  transform: scale(1.1);
}

.seat.picked {
  background: linear-gradient(135deg, #2b7fff, #4facfe);
  border: 1.5px solid #2b7fff;
  color: #fff;
  font-weight: 700;
  transform: scale(1.06);
  box-shadow: 0 4px 12px rgba(43, 127, 255, 0.4);
}

.seat.sold {
  background: #dfe6ee;
  border: 1.5px solid #dfe6ee;
  color: #aeb9c7;
  cursor: not-allowed;
}

.seat.locked {
  background: #f4f0e2;
  border: 1.5px solid #f0e6c8;
  color: #c9b88a;
  cursor: not-allowed;
}

/* 图例 */
.legend {
  display: flex;
  justify-content: center;
  gap: 22px;
  margin-top: 22px;
  padding-top: 18px;
  border-top: 1px dashed #eef3fa;
  font-size: 12.5px;
  color: #8b99ac;
}

.lg {
  display: flex;
  align-items: center;
  gap: 6px;
}

.box {
  width: 15px;
  height: 15px;
  border-radius: 4px;
  display: inline-block;
}

.box.free {
  background: #fff;
  border: 1.5px solid #b7d3f5;
}

.box.picked {
  background: linear-gradient(135deg, #2b7fff, #4facfe);
}

.box.locked {
  background: #f4f0e2;
  border: 1.5px solid #f0e6c8;
}

.box.sold {
  background: #dfe6ee;
}

/* 右侧 */
.side {
  position: sticky;
  top: 84px;
  padding: 22px;
}

.side h3 {
  margin: 0 0 16px;
  font-size: 16px;
}

.picked-list {
  min-height: 60px;
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  align-content: flex-start;
}

.picked-tag {
  background: #eaf4ff;
  border-color: #cfe5ff;
  color: #2b7fff;
}

.picked-empty {
  color: #b6c2d2;
  font-size: 13px;
  padding: 14px 0;
}

.divider {
  height: 1px;
  background: #eef3fa;
  margin: 16px 0;
}

.line {
  display: flex;
  justify-content: space-between;
  font-size: 13.5px;
  color: #5a6b80;
  margin-bottom: 11px;
}

.line.total {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px dashed #eef3fa;
  font-size: 14px;
  color: #1f2d3d;
  font-weight: 600;
  align-items: baseline;
}

.amount {
  font-size: 24px;
  font-weight: 800;
  color: #e6483d;
}

.confirm-btn {
  width: 100%;
  height: 44px;
  font-size: 15px;
  font-weight: 600;
  border-radius: 10px;
  background: linear-gradient(135deg, #2b7fff, #4facfe);
  border: none;
  margin-top: 6px;
}

.notice {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  font-size: 11.5px;
  color: #a2aebe;
  margin-top: 14px;
  line-height: 1.7;
}

@media (max-width: 900px) {
  .booking-wrap {
    grid-template-columns: 1fr;
  }

  .side {
    position: static;
  }
}
</style>
