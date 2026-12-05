/**
 * 记账键盘的金额算式（排期 C5）：只支持加减，如「25+18」「100-12.5+3」。
 * 全程用「分」做整数运算，避免 0.1 + 0.2 这类浮点误差。
 */

/** 单个数字最多 9 位整数（1 亿以内）、2 位小数 */
const MAX_INT_DIGITS = 9
/** 整个算式最长字符数 */
export const MAX_EXPR_LENGTH = 40

const OPS = ['+', '-']

/** 把全角符号、减号变体统一成 ASCII，去掉空格和千分位逗号 */
export function normalizeAmountExpr(input) {
  return String(input ?? '')
    .replace(/[＋]/g, '+')
    .replace(/[−–—－]/g, '-')
    .replace(/[．。]/g, '.')
    .replace(/[,，\s]/g, '')
}

/** 算式里有没有运算（不算开头的数字本身） */
export function hasOperator(expr) {
  return /[+-]/.test(normalizeAmountExpr(expr))
}

/**
 * 计算算式，返回分（整数，可能为 0 或负数）；算式不完整或不合法时返回 null。
 * 末尾多一个运算符（如「25+」）按没写处理，方便边输边看结果。
 * @param {string} expr
 * @returns {number | null}
 */
export function evalAmountExpr(expr) {
  let s = normalizeAmountExpr(expr)
  if (OPS.includes(s.slice(-1))) s = s.slice(0, -1)
  if (!s) return null
  if (!/^\d*\.?\d{0,2}([+-]\d*\.?\d{0,2})*$/.test(s)) return null
  let total = 0
  const re = /([+-]?)(\d*)(?:\.(\d{0,2}))?/gy
  let m
  while (re.lastIndex < s.length && (m = re.exec(s))) {
    const [, op, int, dec] = m
    if (int === '' && !dec) return null // 「.」或「+.」这种空数字
    if (int.length > MAX_INT_DIGITS) return null
    const cents = Number(int || '0') * 100 + Number((dec || '').padEnd(2, '0'))
    total += op === '-' ? -cents : cents
  }
  return Number.isSafeInteger(total) ? total : null
}

/**
 * 键盘按一个键后的新算式。key：'0'-'9'、'.'、'+'、'-'、'back'、'clear'。
 * 规则：每个数字最多两位小数、一个小数点；开头不能是运算符；连按运算符时替换上一个；去掉多余的前导 0。
 * @param {string} expr 当前算式
 * @param {string} key
 * @returns {string}
 */
export function pressAmountKey(expr, key) {
  const s = normalizeAmountExpr(expr)
  if (key === 'clear') return ''
  if (key === 'back') return s.slice(0, -1)
  const last = s.slice(-1)
  // 当前正在输入的那个数字
  const current = s.split(/[+-]/).pop()

  if (OPS.includes(key)) {
    if (!s) return s
    if (OPS.includes(last)) return s.slice(0, -1) + key
    if (last === '.') return s.slice(0, -1) + key
    return s.length < MAX_EXPR_LENGTH ? s + key : s
  }
  if (s.length >= MAX_EXPR_LENGTH) return s
  if (key === '.') {
    if (current.includes('.')) return s
    return s + (current === '' ? '0.' : '.')
  }
  if (/^\d$/.test(key)) {
    if (current.includes('.')) {
      if (current.split('.')[1].length >= 2) return s
      return s + key
    }
    if (current === '0') return s.slice(0, -1) + key // 「0」后按「5」→「5」
    if (current.length >= MAX_INT_DIGITS) return s
    return s + key
  }
  return s
}

/**
 * 只保留算式能用的字符（电脑键盘直接输入、粘贴时用）。
 * @param {string} input
 */
export function sanitizeAmountExpr(input) {
  return normalizeAmountExpr(input)
    .replace(/[^\d.+-]/g, '')
    .slice(0, MAX_EXPR_LENGTH)
}
