import { useI18n } from 'vue-i18n'
import { ApiError } from '@sugarjar/shared'

/** 把接口错误转成当前语言的提示：优先按错误码翻译，没有翻译就用后端返回的 message */
export function useErrorText() {
  const { t, te } = useI18n()
  return (e) => {
    if (e instanceof ApiError) {
      if (e.code === -1) return t('errors.network')
      // 参数校验类错误（400）直接显示后端的具体说明
      if (e.code !== 400 && te(`errors.${e.code}`)) return t(`errors.${e.code}`)
      return e.message || t('errors.unknown')
    }
    return t('errors.unknown')
  }
}
