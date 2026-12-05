import axios from 'axios'

/** 管理后台用到的错误码（完整列表见 web/src/api/types.js，与 server 的 ErrorCode.java 一致） */
export const ErrorCodes = Object.freeze({
  SUCCESS: 0,
  FORBIDDEN: 403,
})

export class ApiError extends Error {
  /**
   * @param {number} code        后端错误码；-1 表示网络错误
   * @param {string} message
   * @param {number} [httpStatus]
   */
  constructor(code, message, httpStatus) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.httpStatus = httpStatus
  }
}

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

/** 管理后台用到的接口；每个方法返回后端 ApiResult 里的 data */
export const api = {
  auth: {
    /** @returns {Promise<{ resendAfter: number }>} */
    sendSmsCode: (phone) => http.post('/api/auth/sms-code', { phone }),
    /** @returns {Promise<{ accessToken: string, refreshToken: string }>} */
    login: (phone, code) => http.post('/api/auth/login', { phone, code }),
    /** @returns {Promise<{ accessToken: string, refreshToken: string }>} */
    loginByPassword: (phone, password) => http.post('/api/auth/login-password', { phone, password }),
  },
  admin: {
    /** @returns {Promise<{ userCount: number, ledgerCount: number, recognitionPrimary?: Record<string, string>, recognitionFallback?: Record<string, string> }>} */
    overview: () => http.get('/admin/overview'),
  },
}
