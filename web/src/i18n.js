import { createI18n } from 'vue-i18n'
import zhCN from './locales/zh-CN'
import enUS from './locales/en-US'

export const messages = { 'zh-CN': zhCN, 'en-US': enUS }

export const SUPPORTED_LANGUAGES = [
  { value: 'zh-CN', label: '简体中文' },
  { value: 'en-US', label: 'English' },
]

/**
 * 浏览器语言 → 支持的语言，默认中文
 * @param {string} [navLang]
 * @returns {'zh-CN' | 'en-US'}
 */
export function detectLanguage(navLang) {
  return navLang?.toLowerCase().startsWith('en') ? 'en-US' : 'zh-CN'
}

function initialLanguage() {
  try {
    const saved = localStorage.getItem('sugarjar.language')
    if (saved === 'zh-CN' || saved === 'en-US') return saved
  } catch {
    /* ignore */
  }
  return detectLanguage(navigator.language)
}

export const i18n = createI18n({
  legacy: false,
  locale: initialLanguage(),
  fallbackLocale: 'zh-CN',
  messages,
})
