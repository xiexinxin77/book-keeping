import zhCN from './zh-CN'
import enUS from './en-US'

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
