import { defineStore } from 'pinia'
import { ref, watch } from 'vue'
import { findTheme, resolveColorMode } from '@sugarjar/shared'
import { i18n } from '@/i18n'

function read(key, fallback) {
  try {
    return localStorage.getItem(key) || fallback
  } catch {
    return fallback
  }
}
function write(key, value) {
  try {
    localStorage.setItem(key, value)
  } catch {
    /* ignore */
  }
}

/** 语言、深浅色、主题。本地先生效，登录后再同步到服务器。 */
export const usePrefsStore = defineStore('prefs', () => {
  const language = ref(i18n.global.locale.value) // 'zh-CN' | 'en-US'
  const colorMode = ref(read('sugarjar.colorMode', 'system')) // 'light' | 'dark' | 'system'
  const theme = ref(findTheme(read('sugarjar.theme', '')).name) // 'grape' | 'strawberry'
  /** 实际生效的深浅色：'light' | 'dark' */
  const resolvedMode = ref('light')

  const media = window.matchMedia('(prefers-color-scheme: dark)')

  function apply() {
    resolvedMode.value = resolveColorMode(colorMode.value, media.matches)
    const root = document.documentElement
    root.dataset.theme = theme.value
    root.dataset.mode = resolvedMode.value
    root.lang = language.value
    i18n.global.locale.value = language.value
    document
      .querySelector('meta[name="theme-color"]')
      ?.setAttribute('content', findTheme(theme.value).themeColor[resolvedMode.value])
  }

  media.addEventListener('change', apply)
  watch([language, colorMode, theme], () => {
    write('sugarjar.language', language.value)
    write('sugarjar.colorMode', colorMode.value)
    write('sugarjar.theme', theme.value)
    apply()
  })
  apply()

  function setAll(p) {
    if (p.language) language.value = p.language
    if (p.colorMode) colorMode.value = p.colorMode
    if (p.theme) theme.value = findTheme(p.theme).name // 不认识的皮肤名退回默认
  }

  return { language, colorMode, theme, resolvedMode, setAll }
})
