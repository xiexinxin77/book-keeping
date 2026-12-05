import axios from 'axios'
import { ApiError, ErrorCodes, createApi } from '@sugarjar/shared'
import { saveTokens, tokens } from './tokens'

const BASE = import.meta.env.VITE_API_BASE ?? ''
const instance = axios.create({ baseURL: BASE, timeout: 15000 })

instance.interceptors.request.use((config) => {
  const at = tokens.value?.accessToken
  if (at) config.headers.Authorization = `Bearer ${at}`
  return config
})

/** 登录失效时的回调（由 router 设置为跳转登录页） */
let onAuthExpired = () => {}
export function setOnAuthExpired(fn) {
  onAuthExpired = fn
}

/** 多个请求同时 401 时只刷新一次 */
let refreshing = null
async function tryRefresh() {
  const rt = tokens.value?.refreshToken
  if (!rt) return false
  refreshing ??= axios
    .post(`${BASE}/api/auth/refresh`, { refreshToken: rt })
    .then((res) => {
      if (res.data.code !== ErrorCodes.SUCCESS) return false
      saveTokens({ accessToken: res.data.data.accessToken, refreshToken: res.data.data.refreshToken })
      return true
    })
    .catch(() => false)
    .finally(() => {
      refreshing = null
    })
  return refreshing
}

async function request(config, retried = false) {
  try {
    const res = await instance.request(config)
    if (res.data.code !== ErrorCodes.SUCCESS) throw new ApiError(res.data.code, res.data.message, res.status)
    return res.data.data
  } catch (e) {
    if (e instanceof ApiError) throw e
    const status = e.response?.status
    const body = e.response?.data
    const isAuthCall = config.url?.startsWith('/api/auth/')
    if (status === 401 && !retried && !isAuthCall) {
      if (await tryRefresh()) return request(config, true)
      saveTokens(null)
      onAuthExpired()
    }
    if (body && typeof body === 'object' && 'code' in body) throw new ApiError(body.code, body.message, status)
    throw new ApiError(-1, e.message || 'network error', status)
  }
}

/** @type {import('@sugarjar/shared/src/api/client').HttpClient} */
const http = {
  get: (url, params) => request({ method: 'GET', url, params }),
  post: (url, body) => request({ method: 'POST', url, data: body }),
  put: (url, body) => request({ method: 'PUT', url, data: body }),
  delete: (url) => request({ method: 'DELETE', url }),
}

export const api = createApi(http)
