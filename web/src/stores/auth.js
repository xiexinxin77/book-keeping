import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { api } from '@/api/http'
import { saveTokens, tokens } from '@/api/tokens'
import { usePrefsStore } from './prefs'
import { useLedgerStore } from './ledger'

export const useAuthStore = defineStore('auth', () => {
  /** @type {import('vue').Ref<import('@sugarjar/shared/src/types/api').UserProfile | null>} */
  const user = ref(null)
  const isLoggedIn = computed(() => !!tokens.value)

  async function login(phone, code) {
    const res = await api.auth.login(phone, code)
    saveTokens({ accessToken: res.accessToken, refreshToken: res.refreshToken })
    user.value = res.user
    // 登录后以服务器上保存的偏好为准
    usePrefsStore().setAll({ language: res.user.language, colorMode: res.user.colorMode, theme: res.user.theme })
    return res
  }

  async function fetchMe() {
    user.value = await api.user.me()
    return user.value
  }

  async function logout() {
    const rt = tokens.value?.refreshToken
    saveTokens(null)
    user.value = null
    useLedgerStore().reset()
    if (rt) await api.auth.logout(rt).catch(() => {})
  }

  return { user, isLoggedIn, login, fetchMe, logout }
})
