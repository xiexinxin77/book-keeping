import { ref } from 'vue'

/** 页面底部的轻提示，几秒后自动消失 */
export function useToast(duration = 2200) {
  const message = ref('')
  let timer
  function show(text) {
    message.value = text
    clearTimeout(timer)
    timer = setTimeout(() => (message.value = ''), duration)
  }
  return { message, show }
}
