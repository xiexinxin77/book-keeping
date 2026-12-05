<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { api } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { useLedgerStore } from '@/stores/ledger'
import { usePrefsStore } from '@/stores/prefs'
import { useErrorText } from '@/composables/useErrorText'
import { useToast } from '@/composables/useToast'
import { shiftMonth, toDateStr, toMonthStr } from '@/composables/useDates'
import { useFormat } from '@/composables/useFormat'
import DonutChart from '@/components/DonutChart.vue'
import { ChevronLeft, ChevronRight } from 'lucide-vue-next'
import { NAlert, NButton, NEmpty, NSelect, NSkeleton, NTag } from 'naive-ui'
import TransactionDialog from '@/components/TransactionDialog.vue'
import DayGroupList from '@/components/DayGroupList.vue'
import AddButton from '@/components/AddButton.vue'
import BunnyMascot from '@/components/BunnyMascot.vue'
import SlideText from '@/components/SlideText.vue'
import { useCountUp } from '@/composables/useMotion'
import { findTheme } from '@/theme'

const { t } = useI18n()
const { money, monthLabel, catName, parentName } = useFormat()
const auth = useAuthStore()
const ledgerStore = useLedgerStore()
const prefs = usePrefsStore()
const errorText = useErrorText()
const toast = useToast()

const thisMonth = toMonthStr()
const month = ref(thisMonth)
/** @type {import('vue').Ref<import('@/api/types').MonthTransactions | null>} */
const data = ref(null)
const loading = ref(true)
const error = ref('')
const ping = ref(null)

const dialog = reactive({ open: false, transaction: null })

const ledgerId = computed(() => ledgerStore.current?.id ?? null)
const readonly = computed(() => ledgerStore.current?.status === 'ARCHIVED')

// ---------- 显示 ----------

const monthTitle = computed(() => monthLabel(month.value))

/** 合计金额滚动到新值（翻月、记账后） */
const expenseShown = useCountUp(() => data.value?.expense)
const incomeShown = useCountUp(() => data.value?.income)
const balanceShown = useCountUp(() => data.value?.balance)

/** 列表整体换掉（翻月、换账本）时重新挂载，从头依次浮现；同一个月里增删一笔只动那一笔 */
const listKey = computed(() => `${ledgerId.value}-${month.value}`)

/** 支出按一级分类汇总，给环形图用（单位：元） */
const breakdown = computed(() => {
  if (!data.value) return []
  const map = new Map()
  for (const day of data.value.days) {
    for (const tx of day.items) {
      if (tx.type !== 'EXPENSE') continue
      const key = tx.parentCategoryId ?? tx.categoryId
      const name = parentName(tx) || catName(tx)
      const item = map.get(key) ?? { id: key, name, value: 0 }
      item.value += tx.amount
      map.set(key, item)
    }
  }
  return [...map.values()]
    .sort((a, b) => b.value - a.value)
    .map((x) => ({ id: x.id, name: x.name, value: x.value / 100 }))
})

// ---------- 数据 ----------

async function loadMonth() {
  if (!ledgerId.value) return
  const m = month.value
  const res = await api.transaction.month(ledgerId.value, m)
  if (m === month.value) data.value = res // 快速切月份时丢弃过期的结果
}

async function load() {
  error.value = ''
  loading.value = true
  try {
    const [me] = await Promise.all([auth.fetchMe(), ledgerStore.ensure()])
    prefs.setAll({ language: me.language, colorMode: me.colorMode, theme: me.theme })
    await loadMonth()
  } catch (e) {
    error.value = errorText(e)
  } finally {
    loading.value = false
  }
  api.system
    .ping()
    .then((p) => (ping.value = p))
    .catch(() => {})
}

async function goMonth(delta) {
  month.value = delta === 0 ? thisMonth : shiftMonth(month.value, delta)
  data.value = null
  try {
    await loadMonth()
  } catch (e) {
    error.value = errorText(e)
  }
}

const ledgerOptions = computed(() =>
  ledgerStore.ledgers.map((l) => ({ value: l.id, label: `${l.name} · ${t(`ledgerType.${l.type}`)}` })),
)

async function switchLedger(id) {
  try {
    await ledgerStore.switchTo(id)
    await loadMonth()
  } catch (err) {
    error.value = errorText(err)
  }
}

// ---------- 记一笔 / 改一笔 ----------

/** 在看别的月份时，新记的账默认记到那个月的 1 号（本月则是今天） */
const defaultDate = computed(() => (month.value === thisMonth ? toDateStr() : `${month.value}-01`))

function openCreate() {
  Object.assign(dialog, { open: true, transaction: null })
}
function openEdit(tx) {
  if (readonly.value) return
  Object.assign(dialog, { open: true, transaction: tx })
}

async function onSaved(saved, { created, again }) {
  toast.show(created ? t('txn.saved') : t('txn.updated'))
  if (!again) dialog.open = false
  // 记到别的月份时跳过去，让人看到刚记的那笔
  const savedMonth = saved.occurredAt.slice(0, 7)
  if (savedMonth !== month.value) month.value = savedMonth
  await loadMonth().catch((e) => (error.value = errorText(e)))
}

async function onDeleted() {
  dialog.open = false
  toast.show(t('txn.deleted'))
  await loadMonth().catch((e) => (error.value = errorText(e)))
}

const ok = (s) => !!s && s.startsWith('ok')

/** 当前皮肤有吉祥物（草莓牛奶的小兔子）时，在概览卡上显示，结余为负就换成担心的表情 */
const hasBunny = computed(() => findTheme(prefs.theme).mascot === 'bunny')
const mood = computed(() => (data.value && data.value.balance < 0 ? 'worried' : 'happy'))

onMounted(load)
</script>

<template>
  <div class="page">

    <NAlert v-if="error" type="error" class="banner" role="alert">
      {{ error }}
      <NButton size="small" secondary class="retry" @click="load">{{ t('common.retry') }}</NButton>
    </NAlert>

    <main class="grid sj-stagger">
      <!-- 本月概览 -->
      <section class="sj-card sj-hero summary">
        <div class="month-nav">
          <NButton quaternary circle :aria-label="t('home.prevMonth')" @click="goMonth(-1)">
            <template #icon><ChevronLeft :size="20" /></template>
          </NButton>
          <h1 class="num"><SlideText :value="month" :text="monthTitle" /></h1>
          <NButton
            quaternary
            circle
            :aria-label="t('home.nextMonth')"
            :disabled="month >= thisMonth"
            @click="goMonth(1)"
          >
            <template #icon><ChevronRight :size="20" /></template>
          </NButton>
          <NButton v-if="month !== thisMonth" size="tiny" secondary class="back-now" @click="goMonth(0)">
            {{ t('home.thisMonth') }}
          </NButton>
          <NSelect
            v-if="ledgerStore.ledgers.length > 1"
            class="ledger-select"
            size="small"
            :aria-label="t('home.ledger')"
            :value="ledgerId"
            :options="ledgerOptions"
            :consistent-menu-width="false"
            @update:value="switchLedger"
          />
          <NTag v-else-if="ledgerStore.current" round :bordered="false" class="ledger-chip">
            {{ ledgerStore.current.name }}
          </NTag>
        </div>

        <div class="totals">
          <div class="total main">
            <span class="sj-muted">{{ t('home.expense') }}</span>
            <strong class="num expense">{{ data ? money(expenseShown) : '—' }}</strong>
          </div>
          <div class="total">
            <span class="sj-muted">{{ t('home.income') }}</span>
            <strong class="num income">{{ data ? money(incomeShown) : '—' }}</strong>
          </div>
          <div class="total">
            <span class="sj-muted">{{ t('home.balance') }}</span>
            <strong class="num">{{ data ? money(balanceShown) : '—' }}</strong>
          </div>
        </div>

        <div class="hero-side">
          <BunnyMascot
            v-if="hasBunny"
            class="mascot"
            :mood="mood"
            :size="88"
            :label="t(mood === 'worried' ? 'mascot.bunnyWorried' : 'mascot.bunnyHappy')"
          />
          <AddButton class="add" :disabled="!ledgerId || readonly" @click="openCreate" />
        </div>
      </section>

      <!-- 流水 -->
      <section class="sj-card list">
        <div class="list-head">
          <h2>{{ t('home.listTitle') }}</h2>
          <span v-if="data?.count" class="list-meta">
            <span class="sj-muted small">{{ t('home.count', { n: data.count }) }}</span>
            <RouterLink class="view-all small" :to="{ name: 'bills', query: { month } }">
              {{ t('home.viewAll') }}<ChevronRight :size="16" />
            </RouterLink>
          </span>
        </div>

        <!-- 骨架屏 / 空状态：出现时淡入，消失时立即让位（列表条目会自己依次浮现，不会先留一块空白再跳上去） -->
        <Transition name="sj-fade-in">
          <div v-if="loading || (!data && !error)" class="skeleton" :aria-label="t('common.loading')">
            <NSkeleton text :repeat="4" />
          </div>
          <NEmpty v-else-if="data && !data.days.length" class="empty" :description="t('home.empty')">
            <template #icon>
              <BunnyMascot v-if="hasBunny" :size="96" />
              <span v-else class="empty-icon" aria-hidden="true">🫙</span>
            </template>
            <template #extra>
              <span class="sj-muted small">{{ t('home.emptyHint') }}</span>
            </template>
          </NEmpty>
        </Transition>

        <DayGroupList :key="listKey" :days="data?.days ?? []" :readonly="readonly" @edit="openEdit" />
      </section>

      <!-- 支出构成 -->
      <section class="sj-card chart">
        <h2>{{ t('home.chartTitle') }}</h2>
        <Transition name="sj-fade" mode="out-in">
          <DonutChart v-if="breakdown.length" :data="breakdown" :center-label="money(data.expense)" />
          <NEmpty v-else-if="data" size="small" :description="t('home.chartEmpty')" class="chart-empty" />
        </Transition>
        <TransitionGroup v-if="breakdown.length" tag="ul" name="sj-list" class="legend" appear>
          <li v-for="(b, i) in breakdown.slice(0, 6)" :key="b.id" :style="{ '--i': i }">
            <RouterLink :to="{ name: 'bills', query: { month, type: 'EXPENSE', categoryId: b.id } }">
              <span>{{ b.name }}</span>
              <span class="num">{{ money(Math.round(b.value * 100)) }}</span>
            </RouterLink>
          </li>
        </TransitionGroup>
      </section>
    </main>

    <footer v-if="ping" class="status sj-muted">
      <NTag size="small" round :bordered="false" type="success">{{ t('home.backend') }}</NTag>
      <NTag size="small" round :bordered="false" :type="ok(ping.mysql) ? 'success' : 'error'">MySQL</NTag>
      <NTag size="small" round :bordered="false" :type="ok(ping.redis) ? 'success' : 'error'">Redis</NTag>
    </footer>

    <TransactionDialog
      :open="dialog.open"
      :ledger-id="ledgerId"
      :transaction="dialog.transaction"
      :default-date="defaultDate"
      @close="dialog.open = false"
      @saved="onSaved"
      @deleted="onDeleted"
    />
  </div>
</template>

<style lang="less" scoped>
.page {
  max-width: 1080px;
  margin: 0 auto;
  padding: var(--sj-space-2) var(--sj-space-4) var(--sj-space-4);
}
.ledger-select,
.ledger-chip {
  margin-left: auto;
  white-space: nowrap;
}
.ledger-select {
  width: auto;
  min-width: 140px;
  max-width: 50%;
}
.banner {
  margin: 0 0 var(--sj-space-4);
  .retry {
    margin-left: var(--sj-space-2);
  }
}
.grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 340px;
  gap: var(--sj-space-4);
  align-items: start;
}
.summary {
  grid-column: 1 / -1;
  display: grid;
  grid-template-columns: 1fr auto;
  align-items: center;
  gap: var(--sj-space-4);
}
.list {
  grid-row: span 2;
}
@media @screen-lg {
  .grid {
    grid-template-columns: 1fr;
  }
  .summary {
    grid-template-columns: 1fr;
  }
  .list {
    grid-row: auto;
  }
}
h1 {
  margin: 0;
  white-space: nowrap;
  font-size: var(--sj-fs-xl);
  min-width: 9ch;
  text-align: center;
}
h2 {
  margin: 0 0 var(--sj-space-3);
  font-size: var(--sj-fs-md);
}
.small {
  font-size: var(--sj-fs-sm);
}
.month-nav {
  grid-column: 1 / -1;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sj-space-1);
}
.back-now {
  margin-left: var(--sj-space-2);
}
.totals {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: var(--sj-space-6);
}
.total {
  display: flex;
  flex-direction: column;
  gap: 2px;
  font-size: var(--sj-fs-sm);
  strong {
    font-size: var(--sj-fs-lg);
  }
  &.main strong {
    font-size: var(--sj-fs-amount);
    line-height: 1.1;
  }
}
.expense {
  color: var(--sj-expense);
}
.income {
  color: var(--sj-income);
}
.add {
  font-size: var(--sj-fs-lg);
  min-height: 56px;
}
.hero-side {
  display: flex;
  align-items: flex-end;
  gap: var(--sj-space-3);
}
.mascot {
  margin: -8px 0 -6px;
}
@media @screen-lg {
  .hero-side .add {
    flex: 1;
  }
}
.list-head {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
}
.empty {
  padding: var(--sj-space-6) 0;
  :deep(.n-empty__icon) {
    width: auto;
    height: auto;
  }
}
.empty-icon {
  font-size: 44px;
  line-height: 1;
}
.chart-empty {
  padding: var(--sj-space-4) 0;
}
.skeleton {
  padding: var(--sj-space-2) 0;
}
ul {
  list-style: none;
  margin: 0;
  padding: 0;
}
.legend {
  position: relative;
}
.legend a {
  transition: background-color var(--sj-dur-fast) var(--sj-ease-standard);
  display: flex;
  justify-content: space-between;
  padding: 4px var(--sj-space-2);
  margin: 0 calc(-1 * var(--sj-space-2));
  border-radius: var(--sj-radius-sm);
  color: inherit;
  font-size: var(--sj-fs-sm);
  text-decoration: none;
  &:hover {
    background: var(--sj-soft);
  }
}
.list-meta {
  display: inline-flex;
  align-items: baseline;
  gap: var(--sj-space-3);
}
.view-all {
  svg {
    transition: transform var(--sj-dur-base) var(--sj-ease-spring);
  }
  &:hover svg {
    transform: translateX(3px);
  }
  display: inline-flex;
  align-items: center;
  color: var(--sj-primary-text);
  font-weight: var(--sj-fw-medium);
  text-decoration: none;
}
.status {
  display: flex;
  justify-content: center;
  gap: var(--sj-space-2);
  margin-top: var(--sj-space-6);
}
</style>
