import { useMessage } from 'naive-ui'

/**
 * 页面底部的轻提示（Naive UI 的 Message，样式在 theme/naive.js 的 Message 段）。
 * 只能在 App.vue 的 NMessageProvider 里面的组件中调用。
 */
export function useToast() {
  const message = useMessage()
  return {
    /** 普通成功提示，如「已保存」 */
    show: (text) => message.success(text),
    /** 出错提示 */
    error: (text) => message.error(text),
  }
}
