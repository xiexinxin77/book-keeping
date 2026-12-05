import { ref } from 'vue'

/** 令牌存在 localStorage，同时放在一个响应式 ref 里，供 http 拦截器和 Pinia store 共用 */
const KEY = 'sugarjar.tokens'

function load() {
  try {
    const raw = localStorage.getItem(KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

/** @type {import('vue').Ref<{ accessToken: string, refreshToken: string } | null>} */
export const tokens = ref(load())

export function saveTokens(t) {
  tokens.value = t
  try {
    if (t) localStorage.setItem(KEY, JSON.stringify(t))
    else localStorage.removeItem(KEY)
  } catch {
    /* 隐私模式下 localStorage 可能不可用，忽略 */
  }
}
