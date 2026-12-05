/** 金额换算：后端存「分」，输入框里是「元」 */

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
