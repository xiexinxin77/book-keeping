import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { parseDate, toDateStr } from './useDates'

/** 首页和账单明细共用的显示格式：金额、日期标题、分类名 */
export function useFormat() {
  const { t, locale } = useI18n()
  const en = computed(() => locale.value === 'en-US')
  const nf = computed(
    () =>
      new Intl.NumberFormat(locale.value, {
        minimumFractionDigits: 2,
        maximumFractionDigits: 2,
      }),
  )

  /** 分 → ¥1,234.50 */
  const money = (cents) => `${cents < 0 ? '-' : ''}¥${nf.value.format(Math.abs(cents) / 100)}`

  /** 'yyyy-MM-dd' → 「今天 · 12月5日 周六」 */
  function dayLabel(dateStr) {
    const today = toDateStr()
    const yesterday = toDateStr(new Date(Date.now() - 86400000))
    const d = parseDate(dateStr)
    const base = new Intl.DateTimeFormat(locale.value, {
      month: 'short',
      day: 'numeric',
      weekday: 'short',
    }).format(d)
    if (dateStr === today) return `${t('home.today')} · ${base}`
    if (dateStr === yesterday) return `${t('home.yesterday')} · ${base}`
    return base
  }

  /** 'yyyy-MM' → 「2026 年 12 月」/「December 2026」 */
  function monthLabel(month) {
    const [y, m] = month.split('-').map(Number)
    const monthName = new Intl.DateTimeFormat('en-US', {
      month: 'long',
    }).format(new Date(y, m - 1, 1))
    return t('home.monthTitle', { y, m, monthName })
  }

  const name = (c) => (en.value ? c.nameEn : c.nameZh)
  const catName = (tx) => (en.value ? tx.categoryNameEn : tx.categoryNameZh)
  const parentName = (tx) => (en.value ? tx.parentCategoryNameEn : tx.parentCategoryNameZh)

  return { money, dayLabel, monthLabel, name, catName, parentName }
}
