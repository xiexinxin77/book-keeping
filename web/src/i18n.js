import { createI18n } from 'vue-i18n'
import { detectLanguage, messages } from '@sugarjar/shared'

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
