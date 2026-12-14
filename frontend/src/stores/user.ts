import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import http from '@/api/request'

export interface UserInfo {
  id?: number
  email?: string
  nickname?: string
  role?: string
  companyName?: string
  industry?: string
  companyDesc?: string
  avatarColor?: string
  avatarUrl?: string
  school?: string
  major?: string
  phone?: string
  status?: string
  auditStatus?: string
  createdAt?: string
}

export const useUserStore = defineStore('user', () => {
  const token = ref<string>('')
  const user = ref<UserInfo | null>(null)
  const guestRole = ref<string>('')

  function loadFromStorage() {
    try {
      token.value = sessionStorage.getItem('ai_token') || ''
      guestRole.value = sessionStorage.getItem('forum_guest_role') || ''
    } catch (e) {
      /* ignore */
    }
  }

  const isLogin = computed(() => !!token.value)
  const role = computed(() => user.value?.role || guestRole.value || 'guest')

  async function fetchMe() {
    if (!token.value) {
      user.value = null
      return null
    }
    try {
      user.value = await http.get('/auth/me')
      return user.value
    } catch (e) {
      user.value = null
      return null
    }
  }

  function setToken(t: string) {
    token.value = t
    try {
      if (t) sessionStorage.setItem('ai_token', t)
      else sessionStorage.removeItem('ai_token')
    } catch (e) {
      /* ignore */
    }
  }

  function setGuestRole(r: string) {
    guestRole.value = r
    try {
      if (r) sessionStorage.setItem('forum_guest_role', r)
      else sessionStorage.removeItem('forum_guest_role')
    } catch (e) {
      /* ignore */
    }
  }

  function logout() {
    setToken('')
    setGuestRole('')
    user.value = null
  }

  return { token, user, guestRole, isLogin, role, loadFromStorage, fetchMe, setToken, setGuestRole, logout }
})