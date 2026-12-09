import { defineStore } from 'pinia'
import { authApi } from '@/api'

/**
 * 用户状态（Pinia）
 * token 与用户信息同时写 localStorage，刷新页面不丢登录态
 */
export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('token') || '',
    info: JSON.parse(localStorage.getItem('userInfo') || 'null')
  }),

  getters: {
    isLogin: (state) => !!state.token,
    nickname: (state) => state.info?.nickname || state.info?.username || '',
    roles: (state) => state.info?.roles || [],
    permissions: (state) => state.info?.permissions || [],
    isSuperAdmin: (state) => (state.info?.roles || []).includes('SUPER_ADMIN'),
    /** 是否是后台身份（管理员或超管） */
    isAdmin: (state) => {
      const roles = state.info?.roles || []
      return roles.includes('ADMIN') || roles.includes('SUPER_ADMIN')
    }
  },

  actions: {
    async login(form) {
      const res = await authApi.login(form)
      const data = res.data
      this.token = data.token
      this.info = data
      localStorage.setItem('token', data.token)
      localStorage.setItem('userInfo', JSON.stringify(data))
      return data
    },

    async register(form) {
      return await authApi.register(form)
    },

    /** 刷新页面后同步一次最新权限（管理员改了权限能立刻生效） */
    async refresh() {
      if (!this.token) return
      try {
        const res = await authApi.info()
        this.info = res.data
        localStorage.setItem('userInfo', JSON.stringify(res.data))
      } catch (e) {
        this.logout()
      }
    },

    logout() {
      this.token = ''
      this.info = null
      localStorage.removeItem('token')
      localStorage.removeItem('userInfo')
    },

    /** 按钮级权限判断，仅用于隐藏入口，真正的拦截在后端 */
    hasPerm(code) {
      if (!code) return true
      if (this.isSuperAdmin) return true
      return this.permissions.includes(code)
    }
  }
})
