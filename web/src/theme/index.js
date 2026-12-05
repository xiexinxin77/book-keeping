/**
 * 已有皮肤。新增皮肤：tokens.less 里加变量（Naive UI 主题会自动跟着生成，见 theme/naive.js），再在这里登记。
 * - labelKey / darkLabelKey：i18n 文案（深色有专门名字的写 darkLabelKey，如草莓牛奶的「夜樱」）
 * - swatch：设置页色块预览 { bg, accent, primary }，light / dark 各一组
 * - themeColor：浏览器地址栏颜色（meta theme-color）
 * - mascot：吉祥物（null 表示暂无）
 */
export const THEMES = [
  {
    name: 'grape',
    labelKey: 'theme.grape',
    darkLabelKey: null,
    swatch: {
      light: { bg: '#F3F2F8', accent: '#FFE066', primary: '#5847E8' },
      dark: { bg: '#121120', accent: '#FFE066', primary: '#8F84FF' },
    },
    themeColor: { light: '#5847E8', dark: '#121120' },
    mascot: null,
  },
  {
    name: 'strawberry',
    labelKey: 'theme.strawberry',
    darkLabelKey: 'theme.strawberryDark',
    swatch: {
      light: { bg: '#FFF5F7', accent: '#FF8FAB', primary: '#C93463' },
      dark: { bg: '#1E1419', accent: '#FF8FAB', primary: '#5A2E43' },
    },
    themeColor: { light: '#FFC9D8', dark: '#1E1419' },
    mascot: 'bunny',
  },
]

export const DEFAULT_THEME = 'grape'

/**
 * 找皮肤配置；名字不认识（比如服务器上存了以后才有的皮肤）时退回默认皮肤
 * @param {string | null | undefined} name
 */
export function findTheme(name) {
  return THEMES.find((t) => t.name === name) ?? THEMES.find((t) => t.name === DEFAULT_THEME)
}

/**
 * 把「跟随系统」解析成实际的 light / dark
 * @param {'light' | 'dark' | 'system'} mode
 * @param {boolean} prefersDark
 * @returns {'light' | 'dark'}
 */
export function resolveColorMode(mode, prefersDark) {
  if (mode === 'system') return prefersDark ? 'dark' : 'light'
  return mode
}

/** 读取当前生效的图表配色（ECharts 用），主题或深浅色切换后重新调用 */
export function readChartPalette(el = document.documentElement) {
  const style = getComputedStyle(el)
  return Array.from({ length: 8 }, (_, i) => style.getPropertyValue(`--sj-chart-${i + 1}`).trim()).filter(Boolean)
}

/** 读取单个设计变量，如 readToken('ink') */
export function readToken(name, el = document.documentElement) {
  return getComputedStyle(el).getPropertyValue(`--sj-${name}`).trim()
}
