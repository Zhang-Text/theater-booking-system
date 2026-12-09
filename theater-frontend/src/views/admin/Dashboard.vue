<template>
  <div v-loading="loading">
    <div class="head">
      <div>
        <h1 class="page-title">控制台</h1>
        <p class="page-desc">剧院运营数据总览 · 数据实时统计</p>
      </div>
      <el-button :icon="Refresh" round @click="load">刷新</el-button>
    </div>

    <!-- 指标卡 -->
    <div class="stat-grid">
      <div class="stat-card" v-for="s in statCards" :key="s.label">
        <div class="stat-icon" :style="{ background: s.bg }">
          <el-icon :size="20"><component :is="s.icon" /></el-icon>
        </div>
        <div class="stat-body">
          <div class="stat-label">{{ s.label }}</div>
          <div class="stat-value">
            <span v-if="s.prefix" class="prefix">{{ s.prefix }}</span>
            {{ s.value }}
            <span v-if="s.suffix" class="suffix">{{ s.suffix }}</span>
          </div>
        </div>
      </div>
    </div>

    <div class="chart-row">
      <!-- 近 7 天销售额 -->
      <div class="card chart-card">
        <div class="card-head">
          <h3>近 7 天销售额</h3>
          <span class="unit">单位：元</span>
        </div>

        <div class="bar-chart" v-if="weekSales.length">
          <div v-for="(d, i) in weekSales" :key="i" class="bar-col">
            <div class="bar-wrap">
              <div class="bar-value">{{ formatAmount(d.amount) }}</div>
              <div
                class="bar"
                :style="{ height: barHeight(d.amount) }"
                :class="{ peak: d.amount === maxAmount }"
              ></div>
            </div>
            <div class="bar-label">{{ d.day.slice(5) }}</div>
          </div>
        </div>
        <el-empty v-else description="暂无销售数据" :image-size="70" />
      </div>

      <!-- 销量 Top5 -->
      <div class="card rank-card">
        <div class="card-head">
          <h3>热销剧目 Top 5</h3>
          <span class="unit">按已支付订单</span>
        </div>

        <div class="rank-list" v-if="topPlays.length">
          <div v-for="(p, i) in topPlays" :key="i" class="rank-item">
            <span class="rank-no" :class="`no-${i + 1}`">{{ i + 1 }}</span>
            <span class="rank-name">{{ p.playTitle }}</span>
            <div class="rank-bar-wrap">
              <div class="rank-bar" :style="{ width: rankWidth(p.quantity) }"></div>
            </div>
            <span class="rank-num">{{ p.quantity }} 张</span>
          </div>
        </div>
        <el-empty v-else description="暂无数据" :image-size="70" />
      </div>
    </div>

    <!-- 快捷入口 -->
    <div class="card quick">
      <h3>快捷操作</h3>
      <div class="quick-list">
        <div class="quick-item" @click="$router.push('/admin/play')">
          <el-icon><Film /></el-icon>
          <span>新增剧目</span>
        </div>
        <div class="quick-item" @click="$router.push('/admin/session')">
          <el-icon><Calendar /></el-icon>
          <span>排期场次</span>
        </div>
        <div class="quick-item" @click="$router.push('/admin/order')">
          <el-icon><Tickets /></el-icon>
          <span>处理订单</span>
        </div>
        <div class="quick-item" @click="$router.push('/')">
          <el-icon><View /></el-icon>
          <span>查看前台</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { statApi } from '@/api'

const loading = ref(false)
const stat = ref({})

const weekSales = computed(() => stat.value.weekSales || [])
const topPlays = computed(() => stat.value.topPlays || [])

const maxAmount = computed(() => {
  const list = weekSales.value.map((d) => Number(d.amount) || 0)
  return list.length ? Math.max(...list) : 0
})

const statCards = computed(() => [
  {
    label: '今日订单',
    value: stat.value.todayOrders ?? 0,
    suffix: '笔',
    icon: 'Tickets',
    bg: 'linear-gradient(135deg, #e8f2ff, #d5e7ff)'
  },
  {
    label: '今日销售额',
    value: formatAmount(stat.value.todayAmount),
    prefix: '¥',
    icon: 'Money',
    bg: 'linear-gradient(135deg, #e6f9f3, #d0f2e8)'
  },
  {
    label: '注册用户',
    value: stat.value.totalUsers ?? 0,
    suffix: '人',
    icon: 'User',
    bg: 'linear-gradient(135deg, #eaf1ff, #dbe7ff)'
  },
  {
    label: '在册剧目',
    value: stat.value.totalPlays ?? 0,
    suffix: '部',
    icon: 'Film',
    bg: 'linear-gradient(135deg, #e9f6ff, #d8efff)'
  }
])

function formatAmount(v) {
  const n = Number(v) || 0
  if (n >= 10000) return (n / 10000).toFixed(2) + ' 万'
  return n.toFixed(2)
}

function barHeight(amount) {
  const v = Number(amount) || 0
  if (maxAmount.value === 0) return '4px'
  const pct = Math.max((v / maxAmount.value) * 100, 4)
  return pct + '%'
}

function rankWidth(qty) {
  const max = Math.max(...topPlays.value.map((p) => Number(p.quantity) || 0), 1)
  return Math.max(((Number(qty) || 0) / max) * 100, 5) + '%'
}

async function load() {
  loading.value = true
  try {
    const res = await statApi.overview()
    stat.value = res.data || {}
  } catch (e) {
    stat.value = {}
  } finally {
    loading.value = false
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

.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(215px, 1fr));
  gap: 16px;
  margin-bottom: 20px;
}

.stat-card {
  background: #fff;
  border-radius: 14px;
  padding: 20px;
  display: flex;
  align-items: center;
  gap: 15px;
  box-shadow: 0 2px 12px rgba(43, 127, 255, 0.07);
  transition: transform 0.2s, box-shadow 0.2s;
}

.stat-card:hover {
  transform: translateY(-3px);
  box-shadow: 0 10px 26px rgba(43, 127, 255, 0.14);
}

.stat-icon {
  width: 46px;
  height: 46px;
  border-radius: 12px;
  display: grid;
  place-items: center;
  color: #2b7fff;
  flex-shrink: 0;
}

.stat-label {
  font-size: 12.5px;
  color: #93a1b4;
  margin-bottom: 6px;
}

.stat-value {
  font-size: 23px;
  font-weight: 800;
  color: #1f2d3d;
  line-height: 1;
}

.prefix {
  font-size: 15px;
  margin-right: 1px;
}

.suffix {
  font-size: 12.5px;
  font-weight: 500;
  color: #93a1b4;
  margin-left: 3px;
}

.chart-row {
  display: grid;
  grid-template-columns: 1.35fr 1fr;
  gap: 16px;
  margin-bottom: 20px;
}

.card-head {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  margin-bottom: 22px;
}

.card-head h3 {
  margin: 0;
  font-size: 15.5px;
}

.unit {
  font-size: 11.5px;
  color: #a2aebe;
}

/* 柱状图 */
.bar-chart {
  display: flex;
  align-items: flex-end;
  justify-content: space-around;
  height: 220px;
  gap: 8px;
}

.bar-col {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  height: 100%;
}

.bar-wrap {
  flex: 1;
  width: 100%;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  align-items: center;
  gap: 6px;
}

.bar-value {
  font-size: 10.5px;
  color: #8b99ac;
  white-space: nowrap;
}

.bar {
  width: 60%;
  max-width: 38px;
  border-radius: 6px 6px 3px 3px;
  background: linear-gradient(180deg, #7fc0ff, #cfe6ff);
  transition: height 0.5s ease;
  min-height: 4px;
}

.bar.peak {
  background: linear-gradient(180deg, #2b7fff, #7fc0ff);
}

.bar-label {
  font-size: 11.5px;
  color: #a2aebe;
  margin-top: 9px;
}

/* 排行榜 */
.rank-list {
  display: flex;
  flex-direction: column;
  gap: 15px;
}

.rank-item {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 13px;
}

.rank-no {
  width: 20px;
  height: 20px;
  border-radius: 6px;
  display: grid;
  place-items: center;
  font-size: 11px;
  font-weight: 700;
  background: #f2f6fc;
  color: #93a1b4;
  flex-shrink: 0;
}

.rank-no.no-1 {
  background: linear-gradient(135deg, #2b7fff, #4facfe);
  color: #fff;
}

.rank-no.no-2 {
  background: #d6e8ff;
  color: #2b7fff;
}

.rank-no.no-3 {
  background: #e4f2ff;
  color: #4a8ad8;
}

.rank-name {
  width: 88px;
  flex-shrink: 0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  color: #5a6b80;
}

.rank-bar-wrap {
  flex: 1;
  height: 8px;
  background: #f2f6fc;
  border-radius: 4px;
  overflow: hidden;
}

.rank-bar {
  height: 100%;
  border-radius: 4px;
  background: linear-gradient(90deg, #2b7fff, #7fc0ff);
}

.rank-num {
  width: 46px;
  text-align: right;
  font-size: 12px;
  color: #93a1b4;
  flex-shrink: 0;
}

/* 快捷操作 */
.quick h3 {
  margin: 0 0 16px;
  font-size: 15.5px;
}

.quick-list {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
  gap: 12px;
}

.quick-item {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 14px 16px;
  border-radius: 10px;
  background: #f7fafe;
  color: #5a6b80;
  font-size: 13.5px;
  cursor: pointer;
  transition: all 0.18s;
}

.quick-item:hover {
  background: #eaf4ff;
  color: var(--brand);
  transform: translateX(3px);
}

@media (max-width: 1000px) {
  .chart-row {
    grid-template-columns: 1fr;
  }
}
</style>
