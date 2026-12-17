import { defineStore } from 'pinia'
import { ref } from 'vue'
import { apiLogin, apiMe, apiRegister, type RegisterPayload } from '@/api/auth'
import { getToken, setToken, clearToken } from '@/api/request'
import type { UserInfo } from '@/types'

export const useUserStore = defineStore('user', () => {
  const token = ref<string | null>(getToken())
  const user = ref<UserInfo | null>(null)

  const isLoggedIn = () => !!token.value

  async function login(username: string, password: string) {
    const res = await apiLogin(username, password)
    token.value = res.token
    user.value = res.user
    setToken(res.token)
    return res.user
  }

  async function register(payload: RegisterPayload) {
    return apiRegister(payload)
  }

  async function fetchMe() {
    if (!token.value) return null
    const info = await apiMe()
    user.value = info
    return info
  }

  function logout() {
    token.value = null
    user.value = null
    clearToken()
  }

  return { token, user, isLoggedIn, login, register, fetchMe, logout }
})
