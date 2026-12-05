import axios from 'axios'
import { ApiError, ErrorCodes, createApi } from '@sugarjar/shared'

/** 管理后台用 sessionStorage 存令牌：关闭浏览器标签即退出；不做自动刷新，过期重新登录 */
const KEY = 'sugarjar.admin.accessToken'

export const tokenStore = {
  get: () => sessionStorage.getItem(KEY),
  set: (t) => (t ? sessionStorage.setItem(KEY, t) : sessionStorage.removeItem(KEY)),
}

let onUnauthorized = () => {}
export function setOnUnauthorized(fn) {
  onUnauthorized = fn
}

const instance = axios.create({ timeout: 15000 })
instance.interceptors.request.use((config) => {
  const t = tokenStore.get()
  if (t) config.headers.Authorization = `Bearer ${t}`
  return config
})

async function request(config) {
  try {
    const res = await instance.request(config)
    if (res.data.code !== ErrorCodes.SUCCESS) throw new ApiError(res.data.code, res.data.message, res.status)
    return res.data.data
  } catch (e) {
    if (e instanceof ApiError) throw e
    const status = e.response?.status
    const body = e.response?.data
    if (status === 401 && !config.url?.startsWith('/api/auth/')) {
      tokenStore.set(null)
      onUnauthorized()
    }
    if (body && typeof body === 'object' && 'code' in body) throw new ApiError(body.code, body.message, status)
    throw new ApiError(-1, e.message || 'network error', status)
  }
}

const http = {
  get: (url, params) => request({ method: 'GET', url, params }),
  post: (url, body) => request({ method: 'POST', url, data: body }),
  put: (url, body) => request({ method: 'PUT', url, data: body }),
  delete: (url) => request({ method: 'DELETE', url }),
}

export const api = createApi(http)
