/**
 * 后端接口的数据结构（JSDoc，只用于编辑器提示）和错误码。
 *
 * @typedef {{ code: number, message: string, data: T }} ApiResult
 * @template T
 *
 * @typedef {'zh-CN' | 'en-US'} Language
 * @typedef {'light' | 'dark' | 'system'} ColorMode
 * @typedef {'grape' | 'strawberry'} ThemeName
 *
 * @typedef {Object} UserProfile
 * @property {number} id
 * @property {string} phone        脱敏后的手机号，如 138****0000
 * @property {string} nickname
 * @property {string} [avatarUrl]
 * @property {'USER' | 'ADMIN'} role
 * @property {Language} language
 * @property {ThemeName} theme
 * @property {ColorMode} colorMode
 *
 * @typedef {Object} TokenResponse
 * @property {string} accessToken
 * @property {string} refreshToken
 * @property {number} expiresIn    accessToken 有效秒数
 * @property {boolean} newUser     本次登录是否新注册
 * @property {UserProfile} user
 *
 * @typedef {Object} LedgerView
 * @property {number} id
 * @property {string} name
 * @property {'PERSONAL' | 'COUPLE' | 'FAMILY'} type
 * @property {string} currency
 * @property {'ACTIVE' | 'ARCHIVED'} status
 * @property {'OWNER' | 'ADMIN' | 'MEMBER' | 'VIEWER'} myRole
 *
 * @typedef {Object} CategoryNode
 * @property {number} id
 * @property {number} [parentId]  为空 = 一级分类
 * @property {'EXPENSE' | 'INCOME'} type
 * @property {string} [code]       默认分类的编码；自定义分类没有
 * @property {boolean} system      true = 默认分类（不能改名、删除），false = 自定义分类
 * @property {string} nameZh
 * @property {string} nameEn
 * @property {string} icon
 * @property {string} color
 * @property {number} sortOrder
 * @property {boolean} hidden
 * @property {CategoryNode[]} children
 *
 * @typedef {Object} TransactionView
 * @property {number} id
 * @property {string} clientId
 * @property {'EXPENSE' | 'INCOME'} type
 * @property {number} amount          分
 * @property {number} categoryId
 * @property {string} categoryNameZh
 * @property {string} categoryNameEn
 * @property {string} categoryIcon
 * @property {string} categoryColor
 * @property {number} [parentCategoryId]       二级分类的上级；一级分类没有
 * @property {string} [parentCategoryNameZh]
 * @property {string} [parentCategoryNameEn]
 * @property {string} occurredAt      yyyy-MM-dd HH:mm:ss
 * @property {string} [note]
 * @property {number} recorderId
 * @property {number} payerId
 * @property {'NONE' | 'TREAT' | 'AA' | 'RATIO'} splitMode
 * @property {string} source
 *
 * @typedef {Object} DayGroup
 * @property {string} date            yyyy-MM-dd
 * @property {number} income          当天收入（分）
 * @property {number} expense         当天支出（分）
 * @property {TransactionView[]} items
 *
 * @typedef {Object} MonthTransactions
 * @property {string} month           yyyy-MM
 * @property {number} income          分
 * @property {number} expense         分
 * @property {number} balance         收入 − 支出（分）
 * @property {number} count
 * @property {DayGroup[]} days        日期倒序
 *
 * @typedef {Object} TransactionQuery   账单明细的筛选条件，都可以不传
 * @property {string} [month]         yyyy-MM，优先于 from / to；都不传为本月
 * @property {string} [from]          yyyy-MM-dd（含）
 * @property {string} [to]            yyyy-MM-dd（含）
 * @property {'EXPENSE' | 'INCOME'} [type]
 * @property {number} [categoryId]    一级分类包含其子分类
 * @property {string} [keyword]       搜备注和商户，最多 50 字
 * @property {number} [minAmount]     分（含）
 * @property {number} [maxAmount]     分（含）
 * @property {number} [page]          从 1 开始
 * @property {number} [size]          1 ~ 100，默认 30
 *
 * @typedef {Object} TransactionPage
 * @property {number} income          全部符合条件的收入合计（分）
 * @property {number} expense         全部符合条件的支出合计（分）
 * @property {number} balance
 * @property {number} count           符合条件的总笔数
 * @property {number} page
 * @property {number} size
 * @property {boolean} hasMore
 * @property {DayGroup[]} days        只含这一页的账目；每天的 income / expense 是当天全部符合条件的小计
 *
 * @typedef {Object} PeriodTotals
 * @property {string} from            yyyy-MM-dd（含）
 * @property {string} to              yyyy-MM-dd（含）
 * @property {number} income          分
 * @property {number} expense         分
 * @property {number} balance
 * @property {number} count
 *
 * @typedef {Object} CategoryStat
 * @property {number} categoryId
 * @property {string} nameZh
 * @property {string} nameEn
 * @property {string} [icon]
 * @property {string} [color]
 * @property {number} amount          分
 * @property {number} count
 * @property {boolean} self           true：直接记在上级分类上的部分（只出现在 children 里）
 * @property {CategoryStat[]} children  二级分类，按金额倒序；没有二级分类的账时为空
 *
 * @typedef {Object} TrendPoint
 * @property {string} key             月统计 yyyy-MM-dd，年统计 yyyy-MM
 * @property {number} income
 * @property {number} expense
 *
 * @typedef {Object} StatsSummary
 * @property {'MONTH' | 'YEAR'} unit
 * @property {string} label           2026-12 / 2026
 * @property {PeriodTotals} current
 * @property {PeriodTotals} previous  本期没过完时是上期同期
 * @property {boolean} partial
 * @property {number} avgExpense      月统计 = 日均，年统计 = 月均（分）
 * @property {CategoryStat[]} expenseCategories
 * @property {CategoryStat[]} incomeCategories
 * @property {TrendPoint[]} trend
 *
 * @typedef {Object} SaveTransactionBody
 * @property {'EXPENSE' | 'INCOME'} type
 * @property {number} amount          分，1 ~ 10000000000
 * @property {number} categoryId
 * @property {string} occurredAt      yyyy-MM-dd HH:mm:ss
 * @property {string} [note]          最多 200 字
 * @property {string} [clientId]      新增时可传，重复提交只记一次
 *
 * @typedef {Object} PingInfo
 * @property {string} app
 * @property {string[]} profiles
 * @property {string} serverTime
 * @property {string} mysql
 * @property {string} redis
 */

/** 后端错误码（与 server 的 ErrorCode.java 保持一致） */
export const ErrorCodes = Object.freeze({
  SUCCESS: 0,
  BAD_REQUEST: 400,
  UNAUTHORIZED: 401,
  FORBIDDEN: 403,
  SMS_TOO_FREQUENT: 1001,
  SMS_DAILY_LIMIT: 1002,
  CODE_INVALID: 1003,
  CODE_EXPIRED: 1004,
  TOKEN_INVALID: 1005,
  ACCOUNT_DISABLED: 1006,
  PHONE_ALREADY_REGISTERED: 1007,
  PASSWORD_INVALID: 1008,
  PASSWORD_LOCKED: 1009,
  LEDGER_NOT_FOUND: 1101,
  NOT_LEDGER_MEMBER: 1102,
  LEDGER_READONLY: 1103,
  CATEGORY_NOT_FOUND: 1201,
  CATEGORY_NAME_DUPLICATE: 1202,
  CATEGORY_LEVEL_EXCEEDED: 1203,
  CATEGORY_SYSTEM_READONLY: 1204,
  CATEGORY_IN_USE: 1205,
  CATEGORY_HAS_CHILDREN: 1206,
  CATEGORY_SORT_MISMATCH: 1207,
  TXN_NOT_FOUND: 1221,
  TXN_CATEGORY_INVALID: 1222,
  TXN_CLIENT_ID_USED: 1223,
  TXN_CONCURRENT_MODIFIED: 1224,
})
