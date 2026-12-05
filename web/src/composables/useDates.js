/** 本地日期时间工具。后端按北京时间存 LocalDateTime，格式 yyyy-MM-dd HH:mm:ss，不带时区。 */

const pad = (n) => String(n).padStart(2, '0')

/** Date → 'yyyy-MM-dd'（本地时间） */
export function toDateStr(d = new Date()) {
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

/** Date → 'HH:mm:ss'（本地时间） */
export function toTimeStr(d = new Date()) {
  return `${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

/** Date → 'yyyy-MM' */
export function toMonthStr(d = new Date()) {
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}`
}

/** 'yyyy-MM' 加减月份 */
export function shiftMonth(month, delta) {
  const [y, m] = month.split('-').map(Number)
  return toMonthStr(new Date(y, m - 1 + delta, 1))
}

/** 'yyyy-MM-dd' → 本地 Date（不要用 new Date('yyyy-MM-dd')，那是按 UTC 解析） */
export function parseDate(s) {
  const [y, m, d] = s.split('-').map(Number)
  return new Date(y, m - 1, d)
}

/** 客户端生成的唯一 ID：重试同一次提交时复用，后端据此去重 */
export function newClientId() {
  if (globalThis.crypto?.randomUUID) return globalThis.crypto.randomUUID()
  // 通过局域网 IP 用 http 访问时 randomUUID 不可用
  return `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 12)}`
}
