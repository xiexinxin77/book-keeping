/**
 * 各端各自实现的最小 HTTP 接口：Web / 管理后台用 axios，uni-app 用 uni.request。
 * 实现方负责：拼接基础地址、带上 accessToken、code != 0 时抛出 ApiError、401 时刷新令牌。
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
 * 所有接口集中定义在这里，三端共用
 * @param {HttpClient} http
 */
export function createApi(http) {
  return {
    system: {
      /** @returns {Promise<import('../types/api').PingInfo>} */
      ping: () => http.get('/api/ping'),
    },
    auth: {
      /** @returns {Promise<{ resendAfter: number }>} */
      sendSmsCode: (phone) => http.post('/api/auth/sms-code', { phone }),
      /** @returns {Promise<import('../types/api').TokenResponse>} */
      login: (phone, code) => http.post('/api/auth/login', { phone, code }),
      /** @returns {Promise<import('../types/api').TokenResponse>} */
      refresh: (refreshToken) => http.post('/api/auth/refresh', { refreshToken }),
      logout: (refreshToken) => http.post('/api/auth/logout', { refreshToken }),
    },
    user: {
      /** @returns {Promise<import('../types/api').UserProfile>} */
      me: () => http.get('/api/user/me'),
      /**
       * 只更新传入的字段
       * @param {{ nickname?: string, language?: string, theme?: string, colorMode?: string }} patch
       * @returns {Promise<import('../types/api').UserProfile>}
       */
      update: (patch) => http.put('/api/user/me', patch),
    },
    ledger: {
      /** @returns {Promise<import('../types/api').LedgerView[]>} */
      mine: () => http.get('/api/ledgers'),
      /** @returns {Promise<import('../types/api').CategoryNode[]>} */
      categories: (ledgerId, type = 'EXPENSE') => http.get(`/api/ledgers/${ledgerId}/categories`, { type }),
      /** 账本详情。@returns {Promise<import('../types/api').LedgerView>} */
      get: (ledgerId) => http.get(`/api/ledgers/${ledgerId}`),
      /** 当前账本（上次使用的；没有就是个人账本）。@returns {Promise<import('../types/api').LedgerView | null>} */
      current: () => http.get('/api/ledgers/current'),
      /** 切换并记住当前账本。@returns {Promise<import('../types/api').LedgerView>} */
      setCurrent: (ledgerId) => http.put('/api/ledgers/current', { ledgerId }),
    },
    transaction: {
      /**
       * 某个月的流水（当月合计 + 按天分组）
       * @param {number} ledgerId
       * @param {string} [month] yyyy-MM，不传为本月
       * @returns {Promise<import('../types/api').MonthTransactions>}
       */
      month: (ledgerId, month) => http.get(`/api/ledgers/${ledgerId}/transactions`, month ? { month } : undefined),
      /**
       * 账单明细：筛选、搜索、分页。合计和每天小计按全部符合条件的账目算，days 只含这一页
       * @param {number} ledgerId
       * @param {import('../types/api').TransactionQuery} query
       * @returns {Promise<import('../types/api').TransactionPage>}
       */
      search: (ledgerId, query) => http.get(`/api/ledgers/${ledgerId}/transactions/search`, dropEmpty(query)),
      /** @returns {Promise<import('../types/api').TransactionView>} */
      get: (ledgerId, id) => http.get(`/api/ledgers/${ledgerId}/transactions/${id}`),
      /**
       * 记一笔。amount 单位是分；occurredAt 格式 yyyy-MM-dd HH:mm:ss
       * @param {import('../types/api').SaveTransactionBody} body
       * @returns {Promise<import('../types/api').TransactionView>}
       */
      create: (ledgerId, body) => http.post(`/api/ledgers/${ledgerId}/transactions`, body),
      /**
       * @param {import('../types/api').SaveTransactionBody} body
       * @returns {Promise<import('../types/api').TransactionView>}
       */
      update: (ledgerId, id, body) => http.put(`/api/ledgers/${ledgerId}/transactions/${id}`, body),
      remove: (ledgerId, id) => http.delete(`/api/ledgers/${ledgerId}/transactions/${id}`),
    },
    category: {
      /** 分类树（含已隐藏）。@returns {Promise<import('../types/api').CategoryNode[]>} */
      tree: (ledgerId, type = 'EXPENSE') => http.get(`/api/ledgers/${ledgerId}/categories`, { type }),
      /**
       * 新建自定义分类；parentId 为空 = 一级分类
       * @param {{ type: 'EXPENSE' | 'INCOME', parentId?: number | null, name: string, icon: string, color?: string }} body
       * @returns {Promise<import('../types/api').CategoryNode>}
       */
      create: (ledgerId, body) => http.post(`/api/ledgers/${ledgerId}/categories`, body),
      /**
       * 只更新传入的字段；默认分类不能改名
       * @param {{ name?: string, icon?: string, color?: string }} patch
       * @returns {Promise<import('../types/api').CategoryNode>}
       */
      update: (ledgerId, id, patch) => http.put(`/api/ledgers/${ledgerId}/categories/${id}`, patch),
      setHidden: (ledgerId, id, hidden) => http.put(`/api/ledgers/${ledgerId}/categories/${id}/hidden`, { hidden }),
      /** ids：同一层全部分类的新顺序 */
      sort: (ledgerId, type, parentId, ids) =>
        http.put(`/api/ledgers/${ledgerId}/categories/sort`, { type, parentId, ids }),
      remove: (ledgerId, id) => http.delete(`/api/ledgers/${ledgerId}/categories/${id}`),
    },
    admin: {
      /** @returns {Promise<import('../types/api').AdminOverview>} */
      overview: () => http.get('/admin/overview'),
    },
  }
}

/** 去掉值为空的查询参数，避免传出 ?type=&keyword= */
function dropEmpty(obj = {}) {
  return Object.fromEntries(Object.entries(obj).filter(([, v]) => v !== undefined && v !== null && v !== ''))
}

/**
 * 把用户输入的金额（元）转成分。支持「25」「25.8」「25.80」「.5」，最多两位小数。
 * 不合法（空、负数、超过两位小数、不是数字）时返回 null。用字符串运算，避免 0.1 + 0.2 这类浮点误差。
 * @param {string | number} input
 * @returns {number | null}
 */
export function yuanToCents(input) {
  const s = String(input ?? '').trim().replace(/[,，\s]/g, '')
  const m = /^(\d*)(?:\.(\d{0,2}))?$/.exec(s)
  if (!m || (m[1] === '' && !m[2])) return null
  const cents = Number(m[1] || '0') * 100 + Number((m[2] || '').padEnd(2, '0'))
  return Number.isSafeInteger(cents) ? cents : null
}

/**
 * 分转成不带货币符号的元字符串，编辑时回填输入框用：2580 → '25.8'，2500 → '25'
 * @param {number} cents
 */
export function centsToYuanInput(cents) {
  const yuan = Math.floor(cents / 100)
  const rest = cents % 100
  if (rest === 0) return String(yuan)
  return `${yuan}.${String(rest).padStart(2, '0').replace(/0$/, '')}`
}

/**
 * 金额：后端存「分」，显示时转成元
 * @param {number} cents
 */
export function formatCents(cents, locale = 'zh-CN', currency = 'CNY') {
  return new Intl.NumberFormat(locale, { style: 'currency', currency }).format(cents / 100)
}
