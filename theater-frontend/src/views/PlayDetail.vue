<template>
  <div class="page" v-loading="loading">
    <el-breadcrumb separator="/" class="crumb">
      <el-breadcrumb-item :to="{ path: '/' }">正在热演</el-breadcrumb-item>
      <el-breadcrumb-item>{{ play.title || '剧目详情' }}</el-breadcrumb-item>
    </el-breadcrumb>

    <!-- 剧目信息 -->
    <div class="detail-head card">
      <div class="poster" :style="play.poster ? null : { background: posterBg }">
        <img v-if="play.poster" class="poster-img" :src="fileUrl(play.poster)" :alt="play.title" />
        <span v-else class="poster-char">{{ (play.title || '剧').slice(0, 1) }}</span>
      </div>

      <div class="info">
        <div class="title-row">
          <h1>{{ play.title }}</h1>
          <el-tag effect="plain" round>{{ play.category }}</el-tag>
        </div>

        <div class="meta-line">
          <span><el-icon><Clock /></el-icon> {{ play.duration }} 分钟</span>
          <span><el-icon><User /></el-icon> 导演：{{ play.director || '未填写' }}</span>
          <span><el-icon><Star /></el-icon> 在售场次 {{ play.sessionCount || 0 }} 场</span>
        </div>

        <div class="actors" v-if="play.actors">
          <span class="label">主演</span>
          <span class="value">{{ play.actors }}</span>
        </div>

        <div class="desc">
          <p>{{ play.description || '暂无剧情简介' }}</p>
        </div>
      </div>
    </div>

    <!-- 场次 -->
    <div class="section-head">
      <h2>选择场次</h2>
      <span class="tip">选择场次后可进入选座页面</span>
    </div>

    <div v-if="grouped.length === 0" class="card empty-box">
      <el-empty description="该剧目暂时没有可售场次" />
    </div>

    <div v-else class="session-groups">
      <div v-for="g in grouped" :key="g.date" class="group card">
        <div class="group-date">
          <span class="d">{{ g.dateLabel }}</span>
          <span class="w">{{ g.weekday }}</span>
        </div>
        <div class="sessions">
          <div
            v-for="s in g.list"
            :key="s.id"
            class="session-card"
            :class="{ soldout: s.remainingSeats <= 0 }"
            @click="goBook(s)"
          >
            <div class="time">{{ s.startTime.slice(11, 16) }}</div>
            <div class="hall">{{ s.hallName }}</div>
            <div class="stock" :class="{ low: s.remainingSeats > 0 && s.remainingSeats < 20 }">
              {{ s.remainingSeats > 0 ? `余票 ${s.remainingSeats}` : '已售罄' }}
            </div>
            <div class="price">¥{{ s.price }}</div>
            <el-button
              size="small"
              round
              class="go-btn"
              :disabled="s.remainingSeats <= 0"
            >
              {{ s.remainingSeats > 0 ? '选座' : '售罄' }}
            </el-button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { playApi, sessionApi } from '@/api'
import { fileUrl } from '@/utils/image'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const play = ref({})
const sessions = ref([])

const gradients = {
  话剧: 'linear-gradient(140deg, #2b7fff 0%, #5aa9ff 100%)',
  音乐剧: 'linear-gradient(140deg, #1f8fd8 0%, #56c8d8 100%)',
  儿童剧: 'linear-gradient(140deg, #3ec6a0 0%, #7ee0c2 100%)',
  戏曲: 'linear-gradient(140deg, #3a6fd8 0%, #6f9cf0 100%)',
  舞剧: 'linear-gradient(140deg, #3d8bff 0%, #7fd6f0 100%)'
}

const posterBg = computed(
  () => gradients[play.value.category] || 'linear-gradient(140deg, #2b7fff 0%, #4facfe 100%)'
)

const weekMap = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']

// 把场次按日期分组，页面按天展示更直观
const grouped = computed(() => {
  const map = new Map()
  for (const s of sessions.value) {
    const date = s.startTime.slice(0, 10)
    if (!map.has(date)) {
      const d = new Date(date + 'T00:00:00')
      map.set(date, {
        date,
        dateLabel: `${d.getMonth() + 1}月${d.getDate()}日`,
        weekday: weekMap[d.getDay()],
        list: []
      })
    }
    map.get(date).list.push(s)
  }
  return Array.from(map.values()).sort((a, b) => a.date.localeCompare(b.date))
})

async function load() {
  loading.value = true
  try {
    const id = route.params.id
    const res = await playApi.detail(id)
    play.value = res.data

    const sres = await sessionApi.list({ playId: id, onlyFuture: true, pageSize: 100 })
    // 只保留还有余票或在售的场次
    sessions.value = (sres.data.list || []).filter((s) => s.status === 1)
  } catch (e) {
    // 剧目不存在 / 网络异常：页面展示空态，提示已由拦截器弹出
    sessions.value = []
  } finally {
    loading.value = false
  }
}

function goBook(s) {
  if (s.remainingSeats <= 0) {
    ElMessage.warning('该场次已售罄')
    return
  }
  router.push(`/book/${s.id}`)
}

onMounted(load)
</script>

<style scoped>
.crumb {
  margin-bottom: 18px;
}

.detail-head {
  display: flex;
  gap: 26px;
  margin-bottom: 34px;
}

.poster {
  width: 168px;
  height: 226px;
  border-radius: 12px;
  flex-shrink: 0;
  display: grid;
  place-items: center;
  overflow: hidden;
  box-shadow: 0 10px 26px rgba(43, 127, 255, 0.22);
}

.poster-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.poster-char {
  font-size: 66px;
  font-weight: 800;
  color: rgba(255, 255, 255, 0.95);
  font-family: 'Songti SC', serif;
  text-shadow: 0 8px 22px rgba(0, 0, 0, 0.16);
}

.info {
  flex: 1;
  min-width: 0;
}

.title-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}

.title-row h1 {
  margin: 0;
  font-size: 27px;
  font-weight: 800;
}

.meta-line {
  display: flex;
  flex-wrap: wrap;
  gap: 22px;
  font-size: 13px;
  color: #7a8899;
  margin-bottom: 14px;
}

.meta-line span {
  display: flex;
  align-items: center;
  gap: 5px;
}

.actors {
  font-size: 13px;
  margin-bottom: 14px;
}

.actors .label {
  color: #a2aebe;
  margin-right: 8px;
}

.actors .value {
  color: #5a6b80;
}

.desc {
  background: #f7fafe;
  border-radius: 10px;
  padding: 13px 16px;
  font-size: 13.5px;
  line-height: 1.9;
  color: #5a6b80;
}

.desc p {
  margin: 0;
}

.section-head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  margin-bottom: 16px;
}

.section-head h2 {
  font-size: 18px;
  margin: 0;
}

.tip {
  font-size: 12.5px;
  color: #a2aebe;
}

.session-groups {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.group {
  display: flex;
  gap: 22px;
  padding: 20px 22px;
}

.group-date {
  width: 74px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  justify-content: center;
  border-right: 1px dashed #e8eef7;
  padding-right: 16px;
}

.group-date .d {
  font-size: 16px;
  font-weight: 700;
}

.group-date .w {
  font-size: 12px;
  color: #a2aebe;
  margin-top: 3px;
}

.sessions {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  flex: 1;
}

.session-card {
  width: 152px;
  border: 1px solid #e8eef7;
  border-radius: 11px;
  padding: 13px 14px;
  cursor: pointer;
  transition: all 0.18s;
  position: relative;
}

.session-card:hover {
  border-color: var(--brand);
  box-shadow: 0 8px 22px rgba(43, 127, 255, 0.14);
  transform: translateY(-2px);
}

.session-card.soldout {
  opacity: 0.55;
  cursor: not-allowed;
}

.session-card.soldout:hover {
  border-color: #e8eef7;
  box-shadow: none;
  transform: none;
}

.time {
  font-size: 19px;
  font-weight: 800;
  letter-spacing: 0.5px;
}

.hall {
  font-size: 12px;
  color: #8b99ac;
  margin: 5px 0 8px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.stock {
  font-size: 11.5px;
  color: #3ec6a0;
}

.stock.low {
  color: #e6a23c;
}

.price {
  position: absolute;
  right: 14px;
  bottom: 11px;
  font-size: 14px;
  font-weight: 700;
  color: #e6483d;
}

.go-btn {
  display: none;
}
</style>
