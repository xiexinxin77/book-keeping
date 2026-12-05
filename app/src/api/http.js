import { ApiError, createApi } from '@sugarjar/shared'

const BASE = import.meta.env.VITE_API_BASE ?? ''
const ACCESS = 'sugarjar.accessToken'
const REFRESH = 'sugarjar.refreshToken'

export const hasToken = () => !!uni.getStorageSync(ACCESS)

export function saveTokens(access, refresh) {
  if (access) uni.setStorageSync(ACCESS, access)
  else uni.removeStorageSync(ACCESS)
  if (refresh) uni.setStorageSync(REFRESH, refresh)
  else uni.removeStorageSync(REFRESH)
}

/** 发请求，返回 { status, body }，body 是后端的 { code, message, data } */
function raw(method, url, data) {
  const token = uni.getStorageSync(ACCESS)
  return new Promise((resolve, reject) => {
    uni.request({
      url: BASE + url,
      method,
      data,
      header: token ? { Authorization: `Bearer ${token}` } : {},
      success: (res) => resolve({ status: res.statusCode, body: res.data }),
      fail: (err) => reject(new ApiError(-1, err.errMsg || 'network error')),
    })
  })
}

async function refresh() {
  const rt = uni.getStorageSync(REFRESH)
  if (!rt) return false
  try {
    const { body } = await raw('POST', '/api/auth/refresh', { refreshToken: rt })
    if (body?.code !== 0) return false
    saveTokens(body.data.accessToken, body.data.refreshToken)
    return true
  } catch {
    return false
  }
}

/** uni.request 版的 HttpClient：401 时自动刷新一次令牌，仍失败则回到登录页 */
async function request(method, url, data, retried = false) {
  const { status, body } = await raw(method, url, data)
  if (status === 401 && !retried && !url.startsWith('/api/auth/')) {
    if (await refresh()) return request(method, url, data, true)
    saveTokens(null, null)
    uni.reLaunch({ url: '/pages/login/login' })
  }
  if (!body || typeof body !== 'object') throw new ApiError(-1, 'bad response', status)
  if (body.code !== 0) throw new ApiError(body.code, body.message, status)
  return body.data
}

const http = {
  get: (url, params) => request('GET', url, params),
  post: (url, body) => request('POST', url, body),
  put: (url, body) => request('PUT', url, body),
  delete: (url) => request('DELETE', url),
}

export const api = createApi(http)
