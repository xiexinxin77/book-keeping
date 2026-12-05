/**
 * 用户端的接口定义。HTTP 部分由 ./http.js 用 axios 实现，
 * 它负责：拼接基础地址、带上 accessToken、code != 0 时抛出 ApiError、401 时刷新令牌。
 * 每个方法返回后端 ApiResult 里的 data。
 *
 * @typedef {Object} HttpClient
 * @property {(url: string, params?: Object) => Promise<any>} get
 * @property {(url: string, body?: any) => Promise<any>} post
 * @property {(url: string, body?: any) => Promise<any>} put
 * @property {(url: string) => Promise<any>} delete
 */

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

/**
 * 所有接口集中定义在这里
 * @param {HttpClient} http
 */
export function createApi(http) {
  return {
    system: {
      /** @returns {Promise<import('./types').PingInfo>} */
      ping: () => http.get('/api/ping'),
    },
    auth: {
      /** @returns {Promise<{ resendAfter: number }>} */
      sendSmsCode: (phone) => http.post('/api/auth/sms-code', { phone }),
      /** @returns {Promise<import('./types').TokenResponse>} */
      login: (phone, code) => http.post('/api/auth/login', { phone, code }),
      /** @returns {Promise<import('./types').TokenResponse>} */
      loginByPassword: (phone, password) => http.post('/api/auth/login-password', { phone, password }),
      /** @returns {Promise<import('./types').TokenResponse>} */
      registerByPassword: (phone, password) => http.post('/api/auth/register', { phone, password }),
      /** @returns {Promise<import('./types').TokenResponse>} */
      refresh: (refreshToken) => http.post('/api/auth/refresh', { refreshToken }),
      logout: (refreshToken) => http.post('/api/auth/logout', { refreshToken }),
    },
    user: {
      /** @returns {Promise<import('./types').UserProfile>} */
      me: () => http.get('/api/user/me'),
      /**
       * 只更新传入的字段
       * @param {{ nickname?: string, language?: string, theme?: string, colorMode?: string }} patch
       * @returns {Promise<import('./types').UserProfile>}
       */
      update: (patch) => http.put('/api/user/me', patch),
    },
    ledger: {
      /** @returns {Promise<import('./types').LedgerView[]>} */
      mine: () => http.get('/api/ledgers'),
      /** @returns {Promise<import('./types').CategoryNode[]>} */
      categories: (ledgerId, type = 'EXPENSE') => http.get(`/api/ledgers/${ledgerId}/categories`, { type }),
      /** 账本详情。@returns {Promise<import('./types').LedgerView>} */
      get: (ledgerId) => http.get(`/api/ledgers/${ledgerId}`),
      /** 当前账本（上次使用的；没有就是个人账本）。@returns {Promise<import('./types').LedgerView | null>} */
      current: () => http.get('/api/ledgers/current'),
      /** 切换并记住当前账本。@returns {Promise<import('./types').LedgerView>} */
      setCurrent: (ledgerId) => http.put('/api/ledgers/current', { ledgerId }),
    },
    transaction: {
      /**
       * 某个月的流水（当月合计 + 按天分组）
       * @param {number} ledgerId
       * @param {string} [month] yyyy-MM，不传为本月
       * @returns {Promise<import('./types').MonthTransactions>}
       */
      month: (ledgerId, month) => http.get(`/api/ledgers/${ledgerId}/transactions`, month ? { month } : undefined),
      /**
       * 账单明细：筛选、搜索、分页。合计和每天小计按全部符合条件的账目算，days 只含这一页
       * @param {number} ledgerId
       * @param {import('./types').TransactionQuery} query
       * @returns {Promise<import('./types').TransactionPage>}
       */
      search: (ledgerId, query) => http.get(`/api/ledgers/${ledgerId}/transactions/search`, dropEmpty(query)),
      /** @returns {Promise<import('./types').TransactionView>} */
      get: (ledgerId, id) => http.get(`/api/ledgers/${ledgerId}/transactions/${id}`),
      /**
       * 记一笔。amount 单位是分；occurredAt 格式 yyyy-MM-dd HH:mm:ss
       * @param {import('./types').SaveTransactionBody} body
       * @returns {Promise<import('./types').TransactionView>}
       */
      create: (ledgerId, body) => http.post(`/api/ledgers/${ledgerId}/transactions`, body),
      /**
       * @param {import('./types').SaveTransactionBody} body
       * @returns {Promise<import('./types').TransactionView>}
       */
      update: (ledgerId, id, body) => http.put(`/api/ledgers/${ledgerId}/transactions/${id}`, body),
      remove: (ledgerId, id) => http.delete(`/api/ledgers/${ledgerId}/transactions/${id}`),
    },
    stats: {
      /**
       * 统计：按月（{ month: 'yyyy-MM' }）或按年（{ year: 2026 }），都不传为本月。
       * 一次返回合计、上期对比、日均 / 月均、分类占比（含二级分类）、趋势
       * @param {number} ledgerId
       * @param {{ month?: string, year?: number | string }} period
       * @returns {Promise<import('./types').StatsSummary>}
       */
      summary: (ledgerId, period) => http.get(`/api/ledgers/${ledgerId}/stats`, dropEmpty(period)),
    },
    category: {
      /** 分类树（含已隐藏）。@returns {Promise<import('./types').CategoryNode[]>} */
      tree: (ledgerId, type = 'EXPENSE') => http.get(`/api/ledgers/${ledgerId}/categories`, { type }),
      /**
       * 新建自定义分类；parentId 为空 = 一级分类
       * @param {{ type: 'EXPENSE' | 'INCOME', parentId?: number | null, name: string, icon: string, color?: string }} body
       * @returns {Promise<import('./types').CategoryNode>}
       */
      create: (ledgerId, body) => http.post(`/api/ledgers/${ledgerId}/categories`, body),
      /**
       * 只更新传入的字段；默认分类不能改名
       * @param {{ name?: string, icon?: string, color?: string }} patch
       * @returns {Promise<import('./types').CategoryNode>}
       */
      update: (ledgerId, id, patch) => http.put(`/api/ledgers/${ledgerId}/categories/${id}`, patch),
      setHidden: (ledgerId, id, hidden) => http.put(`/api/ledgers/${ledgerId}/categories/${id}/hidden`, { hidden }),
      /** ids：同一层全部分类的新顺序 */
      sort: (ledgerId, type, parentId, ids) =>
        http.put(`/api/ledgers/${ledgerId}/categories/sort`, { type, parentId, ids }),
      remove: (ledgerId, id) => http.delete(`/api/ledgers/${ledgerId}/categories/${id}`),
    },
  }
}

/** 去掉值为空的查询参数，避免传出 ?type=&keyword= */
function dropEmpty(obj = {}) {
  return Object.fromEntries(Object.entries(obj).filter(([, v]) => v !== undefined && v !== null && v !== ''))
}
