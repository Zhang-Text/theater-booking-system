import request from './request'

/**
 * 所有后端接口的集中定义
 * 好处：接口路径只在这里出现一次，改地址不用满项目搜
 */

// ---------------- 认证 ----------------
export const authApi = {
  login: (data) => request.post('/auth/login', data),
  register: (data) => request.post('/auth/register', data),
  info: () => request.get('/auth/info'),
  logout: () => request.post('/auth/logout'),
  // 个人中心
  profile: () => request.get('/auth/profile'),
  updateProfile: (data) => request.put('/auth/profile', data),
  changePassword: (data) => request.put('/auth/password', data)
}

// ---------------- 剧目 ----------------
export const playApi = {
  list: (params) => request.get('/plays', { params }),
  detail: (id) => request.get(`/plays/${id}`),
  // 后台
  adminList: (params) => request.get('/admin/plays', { params }),
  create: (data) => request.post('/admin/plays', data),
  update: (id, data) => request.put(`/admin/plays/${id}`, data),
  remove: (id) => request.delete(`/admin/plays/${id}`)
}

// ---------------- 文件上传 ----------------
export const uploadApi = {
  /**
   * 上传剧目海报
   * 注意不要手动设置 Content-Type，交给浏览器/axios 自动补 boundary，
   * 手动写 'multipart/form-data' 反而会因为缺 boundary 导致后端解析失败。
   */
  poster: (file) => {
    const formData = new FormData()
    formData.append('file', file)
    return request.post('/upload/poster', formData, { timeout: 60000 })
  },
  /** 上传头像，任何登录用户都能调（不需要后台权限） */
  avatar: (file) => {
    const formData = new FormData()
    formData.append('file', file)
    return request.post('/upload/avatar', formData, { timeout: 60000 })
  }
}

// ---------------- 演出厅 ----------------
export const hallApi = {
  list: () => request.get('/admin/halls'),
  create: (data) => request.post('/admin/halls', data),
  update: (id, data) => request.put(`/admin/halls/${id}`, data),
  remove: (id) => request.delete(`/admin/halls/${id}`),
  // 前台下拉用，游客可访问
  options: () => request.get('/halls')
}

// ---------------- 场次与座位 ----------------
export const sessionApi = {
  list: (params) => request.get('/sessions', { params }),
  detail: (id) => request.get(`/sessions/${id}`),
  seats: (id) => request.get(`/sessions/${id}/seats`),
  halls: () => request.get('/halls'),
  // 后台
  adminList: (params) => request.get('/admin/sessions', { params }),
  create: (data) => request.post('/admin/sessions', data),
  update: (id, data) => request.put(`/admin/sessions/${id}`, data),
  remove: (id) => request.delete(`/admin/sessions/${id}`)
}

// ---------------- 订单 ----------------
export const orderApi = {
  create: (data) => request.post('/orders', data),
  my: (params) => request.get('/orders/my', { params }),
  unpaidCount: () => request.get('/orders/unpaid/count'),
  detail: (id) => request.get(`/orders/${id}`),
  pay: (id) => request.post(`/orders/${id}/pay`),
  cancel: (id) => request.delete(`/orders/${id}`),
  /** 用户自助退票（限开演前 2 小时） */
  refundByUser: (id, data) => request.post(`/orders/${id}/refund`, data || {}),
  // 后台
  adminList: (params) => request.get('/orders/admin/list', { params }),
  refund: (id, data) => request.post(`/orders/admin/${id}/refund`, data || {}),
  /** 后台退款记录 */
  refundRecords: (params) => request.get('/orders/admin/refunds', { params })
}

// ---------------- 用户管理 ----------------
export const userApi = {
  list: (params) => request.get('/admin/users', { params }),
  create: (data) => request.post('/admin/users', data),
  update: (id, data) => request.put(`/admin/users/${id}`, data),
  remove: (id) => request.delete(`/admin/users/${id}`),
  resetPassword: (id) => request.post(`/admin/users/${id}/reset-password`)
}

// ---------------- 角色权限 ----------------
export const roleApi = {
  list: () => request.get('/admin/roles'),
  permissions: () => request.get('/admin/permissions'),
  rolePermissions: (roleId) => request.get(`/admin/roles/${roleId}/permissions`),
  assign: (data) => request.post('/admin/roles/assign', data)
}

// ---------------- 统计 ----------------
export const statApi = {
  overview: () => request.get('/admin/stat/overview')
}
