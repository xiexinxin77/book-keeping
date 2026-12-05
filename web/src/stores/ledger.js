import { defineStore } from 'pinia'
import { ref } from 'vue'
import { api } from '@/api/http'

/**
 * 当前账本（排期 A2）。
 * 后端记在账号上：上次切换到哪个账本，下次登录（换浏览器、换手机也一样）就打开哪个；
 * 没切换过时是个人账本。
 */
export const useLedgerStore = defineStore('ledger', () => {
  /** @type {import('vue').Ref<import('@sugarjar/shared/src/types/api').LedgerView[]>} */
  const ledgers = ref([])
  /** @type {import('vue').Ref<import('@sugarjar/shared/src/types/api').LedgerView | null>} */
  const current = ref(null)

  async function ensure() {
    if (current.value) return current.value
    const [list, cur] = await Promise.all([api.ledger.mine(), api.ledger.current()])
    ledgers.value = list
    current.value = cur ?? list[0] ?? null
    return current.value
  }

  /** 切换账本，并让后端记住 */
  async function switchTo(ledgerId) {
    current.value = await api.ledger.setCurrent(ledgerId)
    return current.value
  }

  function reset() {
    ledgers.value = []
    current.value = null
  }

  return { ledgers, current, ensure, switchTo, reset }
})
