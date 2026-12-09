import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'

/**
 * Axios 统一封装
 * 职责：
 * 1. 自动携带 token（拦截器注入请求头）
 * 2. 统一解包后端 Result 结构
 * 3. 401 自动跳登录、403 提示无权限、其他错误统一提示
 */
const request = axios.create({
  baseURL: '/api',
  timeout: 20000
})

// ---------- 请求拦截：带 token ----------
request.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

// ---------- 响应拦截：统一处理业务码 ----------
request.interceptors.response.use(
  (response) => {
    const res = response.data

    // 文件流等非标准结构直接返回
    if (res === null || typeof res !== 'object' || res.code === undefined) {
      return res
    }

    if (res.code === 200) {
      return res
    }

    // 未登录 / token 过期
    if (res.code === 401) {
      localStorage.removeItem('token')
      localStorage.removeItem('userInfo')
      ElMessage.error(res.message || '请先登录')
      const current = router.currentRoute.value
      if (current.path !== '/login') {
        router.push({ path: '/login', query: { redirect: current.fullPath } })
      }
      return Promise.reject(new Error(res.message))
    }

    // 无权限
    if (res.code === 403) {
      ElMessage.error(res.message || '没有操作权限')
      return Promise.reject(new Error(res.message))
    }

    ElMessage.error(res.message || '请求失败')
    return Promise.reject(new Error(res.message))
  },
  (error) => {
    const status = error.response?.status
    if (status === 401) {
      localStorage.removeItem('token')
      localStorage.removeItem('userInfo')
      router.push('/login')
      ElMessage.error('登录已过期，请重新登录')
    } else if (status === 403) {
      ElMessage.error('没有操作权限')
    } else if (error.code === 'ECONNABORTED') {
      ElMessage.error('请求超时，请检查后端服务是否启动')
    } else {
      ElMessage.error('网络异常，请稍后再试')
    }
    return Promise.reject(error)
  }
)

export default request
