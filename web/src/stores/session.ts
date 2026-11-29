/**
 * 会话状态 Store（Pinia）：
 * 管理登录令牌、当前用户、菜单与主题偏好，并负责与 localStorage 双向同步，
 * 使刷新页面后仍保持登录态、菜单与深浅色主题。
 */
import { defineStore } from 'pinia'
import { authApi } from '@/api'
import { getToken, setToken } from '@/api/http'

// localStorage 中用户信息与菜单的持久化键名
const USER_KEY = 'eduagent-user'
const MENU_KEY = 'eduagent-menus'

export const useSessionStore = defineStore('session', {
  // 初始状态直接从本地存储恢复，避免首屏登录态丢失
  state: () => ({
    token: getToken(),
    user: JSON.parse(localStorage.getItem(USER_KEY) || 'null'),
    menus: JSON.parse(localStorage.getItem(MENU_KEY) || '[]') as any[],
    theme: localStorage.getItem('eduagent-theme') || 'light'
  }),
  getters: {
    /** 是否已登录（以是否存在令牌为准） */
    isLoggedIn: (state) => Boolean(state.token),
    /** 当前用户角色编码 */
    role: (state) => state.user?.role || '',
    /** 当前用户展示名，未登录时为「访客」 */
    displayName: (state) => state.user?.name || '访客'
  },
  actions: {
    /**
     * 账号密码登录：保存令牌与用户/菜单信息到 state 及 localStorage。
     * @returns 后端返回的登录数据（token、user、menus）
     */
    async login(username: string, password: string) {
      const data: any = await authApi.login(username, password)
      this.token = data.token
      this.user = data.user
      this.menus = data.menus
      setToken(data.token)
      localStorage.setItem(USER_KEY, JSON.stringify(data.user))
      localStorage.setItem(MENU_KEY, JSON.stringify(data.menus))
      return data
    },
    /**
     * 刷新当前用户信息与菜单（常用于刷新页面后同步最新权限）。
     */
    async refresh() {
      const data: any = await authApi.me()
      this.user = data.user
      this.menus = data.menus
      localStorage.setItem(USER_KEY, JSON.stringify(data.user))
      localStorage.setItem(MENU_KEY, JSON.stringify(data.menus))
    },
    /**
     * 退出登录：调用后端登出接口并清空本地登录态。
     * 后端调用失败不阻断本地清理。
     */
    async logout() {
      try {
        await authApi.logout()
      } catch {
        // 忽略登出失败
      }
      this.token = ''
      this.user = null
      this.menus = []
      setToken('')
      localStorage.removeItem(USER_KEY)
      localStorage.removeItem(MENU_KEY)
    },
    /**
     * 切换深色 / 浅色主题：同步 <html> 的 dark 类并持久化。
     */
    toggleTheme() {
      this.theme = this.theme === 'dark' ? 'light' : 'dark'
      document.documentElement.classList.toggle('dark', this.theme === 'dark')
      localStorage.setItem('eduagent-theme', this.theme)
    },
    /**
     * 应用当前主题到 DOM（页面初始化时调用，不改变偏好值）。
     */
    applyTheme() {
      document.documentElement.classList.toggle('dark', this.theme === 'dark')
    }
  }
})
