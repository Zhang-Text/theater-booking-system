<template>
  <div>
    <!-- 顶部横幅 -->
    <section class="hero">
      <div class="hero-inner">
        <div class="hero-text">
          <h1>今晚，去哪里看戏？</h1>
          <p>{{ shelfTotal > 0 ? `${shelfTotal} 部剧目正在热演` : '经典剧目轮番上演' }}，在线选座，即刻入场</p>
          <div class="search">
            <el-input
              v-model="query.keyword"
              placeholder="搜索剧目名称或导演"
              size="large"
              clearable
              @keyup.enter="search"
            >
              <template #prefix><el-icon><Search /></el-icon></template>
            </el-input>
            <el-button type="primary" size="large" class="search-btn" @click="search">搜索</el-button>
          </div>
        </div>
      </div>
      <div class="hero-glow"></div>
    </section>

    <div class="page">
      <!-- 分类 -->
      <div class="filter-bar">
        <div class="cats">
          <span
            v-for="c in categories"
            :key="c.value"
            class="cat"
            :class="{ active: query.category === c.value }"
            @click="pickCategory(c.value)"
          >
            {{ c.label }}
          </span>
        </div>
        <div class="total" v-if="total > 0">共 {{ total }} 部剧目</div>
      </div>

      <!-- 列表 -->
      <div v-loading="loading" class="grid">
        <div v-for="p in plays" :key="p.id" class="play-card" @click="goDetail(p.id)">
          <div class="poster" :style="p.poster ? null : { background: posterBg(p) }">
            <img v-if="p.poster" class="poster-img" :src="fileUrl(p.poster)" :alt="p.title" />
            <span v-else class="poster-char">{{ p.title.slice(0, 1) }}</span>
            <span class="poster-cat">{{ p.category }}</span>
            <div class="poster-mask"></div>
          </div>
          <div class="card-body">
            <h3 class="title">{{ p.title }}</h3>
            <div class="meta">
              <span>{{ p.duration }} 分钟</span>
              <span class="dot">·</span>
              <span>{{ p.director || '—' }}</span>
            </div>
            <div class="meta-sub">
              <el-icon><Calendar /></el-icon>
              最近场次 {{ formatDate(p.nearestStartTime) || '暂无排期' }}
            </div>
            <div class="card-foot">
              <div class="price">
                <span class="symbol">¥</span>
                <span class="num">{{ p.minPrice || '—' }}</span>
                <span class="from">起</span>
              </div>
              <el-button class="buy-btn" size="small" round>选座购票</el-button>
            </div>
          </div>
        </div>

        <el-empty v-if="!loading && plays.length === 0" description="没有找到符合条件的剧目" class="empty" />
      </div>

      <div class="pager" v-if="total > query.pageSize">
        <el-pagination
          background
          layout="prev, pager, next"
          :total="total"
          :page-size="query.pageSize"
          :current-page="query.pageNum"
          @current-change="changePage"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { playApi } from '@/api'
import { fileUrl } from '@/utils/image'

const router = useRouter()
const loading = ref(false)
const plays = ref([])
const total = ref(0)
// 上架剧目总数：只在「无筛选条件」的首次查询时记录，避免筛选后文案跟着变
const shelfTotal = ref(0)

const query = reactive({
  pageNum: 1,
  pageSize: 12,
  category: '',
  keyword: ''
})

const categories = [
  { label: '全部', value: '' },
  { label: '话剧', value: '话剧' },
  { label: '音乐剧', value: '音乐剧' },
  { label: '儿童剧', value: '儿童剧' },
  { label: '戏曲', value: '戏曲' },
  { label: '舞剧', value: '舞剧' }
]

// 按分类给海报配不同的渐变色
const gradients = {
  话剧: 'linear-gradient(140deg, #2b7fff 0%, #5aa9ff 100%)',
  音乐剧: 'linear-gradient(140deg, #1f8fd8 0%, #56c8d8 100%)',
  儿童剧: 'linear-gradient(140deg, #3ec6a0 0%, #7ee0c2 100%)',
  戏曲: 'linear-gradient(140deg, #3a6fd8 0%, #6f9cf0 100%)',
  舞剧: 'linear-gradient(140deg, #3d8bff 0%, #7fd6f0 100%)'
}

function posterBg(p) {
  return gradients[p.category] || 'linear-gradient(140deg, #2b7fff 0%, #4facfe 100%)'
}

function formatDate(str) {
  if (!str) return ''
  return str.replace('T', ' ').slice(0, 16)
}

async function load() {
  loading.value = true
  try {
    const res = await playApi.list(query)
    plays.value = res.data.list || []
    total.value = res.data.total || 0
    if (!query.keyword && !query.category) {
      shelfTotal.value = total.value
    }
  } catch (e) {
    plays.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  load()
}

function pickCategory(v) {
  query.category = v
  query.pageNum = 1
  load()
}

function changePage(p) {
  query.pageNum = p
  load()
}

function goDetail(id) {
  router.push(`/play/${id}`)
}

onMounted(load)
</script>

<style scoped>
.hero {
  position: relative;
  background: linear-gradient(135deg, #1a5fd0 0%, #2b7fff 45%, #4facfe 100%);
  color: #fff;
  padding: 54px 20px 62px;
  overflow: hidden;
}

.hero-inner {
  max-width: 1180px;
  margin: 0 auto;
  position: relative;
  z-index: 2;
}

.hero-text h1 {
  font-size: 34px;
  margin: 0 0 12px;
  font-weight: 800;
  letter-spacing: 0.5px;
}

.hero-text p {
  margin: 0 0 26px;
  font-size: 14.5px;
  opacity: 0.9;
}

.search {
  display: flex;
  gap: 10px;
  max-width: 560px;
}

.search :deep(.el-input__wrapper) {
  border-radius: 10px;
  box-shadow: none;
  padding: 4px 14px;
}

.search-btn {
  border-radius: 10px;
  padding: 0 26px;
  background: #fff;
  color: var(--brand);
  border: none;
  font-weight: 700;
}

.search-btn:hover {
  background: #eef5ff;
  color: var(--brand-deep);
}

.hero-glow {
  position: absolute;
  width: 520px;
  height: 520px;
  border-radius: 50%;
  right: -140px;
  top: -240px;
  background: radial-gradient(circle, rgba(255, 255, 255, 0.22), transparent 70%);
}

.filter-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 22px;
  flex-wrap: wrap;
  gap: 12px;
}

.cats {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.cat {
  padding: 7px 18px;
  border-radius: 22px;
  font-size: 13.5px;
  color: #5a6b80;
  background: #fff;
  cursor: pointer;
  transition: all 0.18s;
  box-shadow: 0 2px 10px rgba(43, 127, 255, 0.06);
}

.cat:hover {
  color: var(--brand);
}

.cat.active {
  background: linear-gradient(135deg, #2b7fff, #4facfe);
  color: #fff;
  font-weight: 600;
  box-shadow: 0 6px 18px rgba(43, 127, 255, 0.28);
}

.total {
  font-size: 13px;
  color: #93a1b4;
}

.grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(258px, 1fr));
  gap: 22px;
  min-height: 200px;
}

.play-card {
  background: #fff;
  border-radius: 14px;
  overflow: hidden;
  cursor: pointer;
  transition: transform 0.22s, box-shadow 0.22s;
  box-shadow: 0 2px 12px rgba(43, 127, 255, 0.07);
}

.play-card:hover {
  transform: translateY(-5px);
  box-shadow: 0 14px 34px rgba(43, 127, 255, 0.18);
}

.poster {
  position: relative;
  height: 148px;
  display: grid;
  place-items: center;
  overflow: hidden;
}

.poster-char {
  font-size: 58px;
  font-weight: 800;
  color: rgba(255, 255, 255, 0.94);
  text-shadow: 0 6px 18px rgba(0, 0, 0, 0.14);
  z-index: 2;
  font-family: 'Songti SC', serif;
}

/* 真实海报：铺满卡片上半部分，高度由 .poster 固定，不会把卡片撑变形 */
.poster-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  z-index: 1;
}

.poster-cat {
  position: absolute;
  left: 12px;
  top: 12px;
  font-size: 11px;
  padding: 3px 9px;
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.24);
  backdrop-filter: blur(4px);
  z-index: 3;
}

.poster-mask {
  position: absolute;
  inset: 0;
  background: radial-gradient(circle at 78% 18%, rgba(255, 255, 255, 0.24), transparent 55%);
}

.card-body {
  padding: 15px 16px 14px;
}

.title {
  margin: 0 0 8px;
  font-size: 16px;
  font-weight: 700;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.meta {
  font-size: 12.5px;
  color: #8b99ac;
  display: flex;
  align-items: center;
  gap: 5px;
}

.dot {
  color: #c8d2de;
}

.meta-sub {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12.5px;
  color: #8b99ac;
  margin-top: 6px;
}

.card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 14px;
  padding-top: 13px;
  border-top: 1px dashed #eef3fa;
}

.price {
  color: #e6483d;
  display: flex;
  align-items: baseline;
  gap: 1px;
}

.price .symbol {
  font-size: 13px;
  font-weight: 600;
}

.price .num {
  font-size: 21px;
  font-weight: 800;
}

.price .from {
  font-size: 11px;
  color: #98a6b8;
  margin-left: 3px;
}

.buy-btn {
  background: linear-gradient(135deg, #2b7fff, #4facfe);
  color: #fff;
  border: none;
  font-weight: 600;
  padding: 0 16px;
}

.buy-btn:hover {
  color: #fff;
  opacity: 0.9;
}

.empty {
  grid-column: 1 / -1;
  padding: 60px 0;
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: 38px;
}
</style>
