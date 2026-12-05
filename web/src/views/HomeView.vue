<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { api } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { useLedgerStore } from '@/stores/ledger'
import { usePrefsStore } from '@/stores/prefs'
import { useErrorText } from '@/composables/useErrorText'
import { useToast } from '@/composables/useToast'
import { shiftMonth, toDateStr, toMonthStr } from '@/composables/useDates'
import { useFormat } from '@/composables/useFormat'
import PrefsBar from '@/components/PrefsBar.vue'
import DonutChart from '@/components/DonutChart.vue'
import SjIcon from '@/components/SjIcon.vue'
import TransactionDialog from '@/components/TransactionDialog.vue'
import DayGroupList from '@/components/DayGroupList.vue'
import AddButton from '@/components/AddButton.vue'
import BunnyMascot from '@/components/BunnyMascot.vue'
import { findTheme } from '@sugarjar/shared'

const { t } = useI18n()
const { money, monthLabel, catName, parentName } = useFormat()
const router = useRouter()
const auth = useAuthStore()
const ledgerStore = useLedgerStore()
const prefs = usePrefsStore()
const errorText = useErrorText()
const toast = useToast()

const thisMonth = toMonthStr()
const month = ref(thisMonth)
/** @type {import('vue').Ref<import('@sugarjar/shared/src/types/api').MonthTransactions | null>} */
const data = ref(null)
const loading = ref(true)
const error = ref('')
const ping = ref(null)

const dialog = reactive({ open: false, transaction: null })

const ledgerId = computed(() => ledgerStore.current?.id ?? null)
const readonly = computed(() => ledgerStore.current?.status === 'ARCHIVED')

// ---------- 显示 ----------

const monthTitle = computed(() => monthLabel(month.value))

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

async function switchLedger(e) {
  try {
    await ledgerStore.switchTo(Number(e.target.value))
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

async function logout() {
  await auth.logout()
  router.replace({ name: 'login' })
}

const ok = (s) => !!s && s.startsWith('ok')

/** 当前皮肤有吉祥物（草莓牛奶的小兔子）时，在概览卡上显示，结余为负就换成担心的表情 */
const hasBunny = computed(() => findTheme(prefs.theme).mascot === 'bunny')
const mood = computed(() => (data.value && data.value.balance < 0 ? 'worried' : 'happy'))

onMounted(load)
</script>

<template>
  <div class="page">
    <header class="bar">
      <div class="brand">
        <img src="/favicon.svg" alt="" />
        <strong>{{ t('app.name') }}</strong>
        <select
          v-if="ledgerStore.ledgers.length > 1"
          class="ledger-select"
          :aria-label="t('home.ledger')"
          :value="ledgerId"
          @change="switchLedger"
        >
          <option v-for="l in ledgerStore.ledgers" :key="l.id" :value="l.id">
            {{ l.name }} · {{ t(`ledgerType.${l.type}`) }}
          </option>
        </select>
        <span v-else-if="ledgerStore.current" class="sj-chip">{{ ledgerStore.current.name }}</span>
      </div>
      <div class="actions">
        <RouterLink class="nav-link" :to="{ name: 'bills' }"><SjIcon name="list" :size="18" />{{ t('nav.bills') }}</RouterLink>
        <RouterLink class="nav-link" :to="{ name: 'categories' }"><SjIcon name="grid" :size="18" />{{ t('nav.categories') }}</RouterLink>
        <RouterLink class="nav-link" :to="{ name: 'profile' }"><SjIcon name="user" :size="18" />{{ t('nav.profile') }}</RouterLink>
        <PrefsBar />
        <button class="sj-btn-ghost" type="button" @click="logout">{{ t('common.logout') }}</button>
      </div>
    </header>

    <p v-if="error" class="sj-error banner" role="alert">
      {{ error }} <button class="sj-btn-ghost" type="button" @click="load">{{ t('common.retry') }}</button>
    </p>

    <main class="grid">
      <!-- 本月概览 -->
      <section class="sj-card sj-hero summary">
        <div class="month-nav">
          <button class="sj-icon-btn" type="button" :aria-label="t('home.prevMonth')" @click="goMonth(-1)">
            <SjIcon name="back" />
          </button>
          <h1 class="num">{{ monthTitle }}</h1>
          <button
            class="sj-icon-btn"
            type="button"
            :aria-label="t('home.nextMonth')"
            :disabled="month >= thisMonth"
            @click="goMonth(1)"
          >
            <SjIcon name="chevron" />
          </button>
          <button v-if="month !== thisMonth" class="sj-chip back-now" type="button" @click="goMonth(0)">
            {{ t('home.thisMonth') }}
          </button>
        </div>

        <div class="totals">
          <div class="total main">
            <span class="sj-muted">{{ t('home.expense') }}</span>
            <strong class="num expense">{{ data ? money(data.expense) : '—' }}</strong>
          </div>
          <div class="total">
            <span class="sj-muted">{{ t('home.income') }}</span>
            <strong class="num income">{{ data ? money(data.income) : '—' }}</strong>
          </div>
          <div class="total">
            <span class="sj-muted">{{ t('home.balance') }}</span>
            <strong class="num">{{ data ? money(data.balance) : '—' }}</strong>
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
              {{ t('home.viewAll') }}<SjIcon name="chevron" :size="16" />
            </RouterLink>
          </span>
        </div>

        <p v-if="loading || (!data && !error)" class="sj-muted">{{ t('common.loading') }}</p>
        <div v-else-if="data && !data.days.length" class="empty">
          <BunnyMascot v-if="hasBunny" class="empty-mascot" :size="96" />
          <div v-else class="empty-icon" aria-hidden="true">🫙</div>
          <p>{{ t('home.empty') }}</p>
          <p class="sj-muted small">{{ t('home.emptyHint') }}</p>
        </div>

        <DayGroupList :days="data?.days ?? []" :readonly="readonly" @edit="openEdit" />
      </section>

      <!-- 支出构成 -->
      <section class="sj-card chart">
        <h2>{{ t('home.chartTitle') }}</h2>
        <DonutChart v-if="breakdown.length" :data="breakdown" :center-label="money(data.expense)" />
        <p v-else class="sj-muted small">{{ t('home.chartEmpty') }}</p>
        <ul v-if="breakdown.length" class="legend">
          <li v-for="b in breakdown.slice(0, 6)" :key="b.id">
            <RouterLink :to="{ name: 'bills', query: { month, type: 'EXPENSE', categoryId: b.id } }">
              <span>{{ b.name }}</span>
              <span class="num">{{ money(Math.round(b.value * 100)) }}</span>
            </RouterLink>
          </li>
        </ul>
      </section>
    </main>

    <footer v-if="ping" class="status sj-muted">
      <span><i class="dot ok" />{{ t('home.backend') }}</span>
      <span><i class="dot" :class="{ ok: ok(ping.mysql) }" />MySQL</span>
      <span><i class="dot" :class="{ ok: ok(ping.redis) }" />Redis</span>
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
    <div v-if="toast.message.value" class="sj-toast" role="status">{{ toast.message.value }}</div>
  </div>
</template>

<style scoped>
.page {
  max-width: 1080px;
  margin: 0 auto;
  padding: var(--sj-space-4);
}
.bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--sj-space-3);
  margin-bottom: var(--sj-space-5);
}
.brand {
  display: flex;
  align-items: center;
  gap: var(--sj-space-2);
  font-size: var(--sj-fs-lg);
}
.brand img {
  width: 36px;
  height: 36px;
}
.ledger-select {
  height: 32px;
  padding: 0 var(--sj-space-2);
  border: 1.5px solid var(--sj-divider);
  border-radius: var(--sj-radius-pill);
  background: var(--sj-card);
  font-size: var(--sj-fs-sm);
}
.actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sj-space-2);
}
.banner {
  margin: 0 0 var(--sj-space-4);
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
@media (max-width: 820px) {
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
  align-items: center;
  gap: var(--sj-space-1);
}
.back-now {
  margin-left: var(--sj-space-2);
  border: none;
  cursor: pointer;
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
}
.total strong {
  font-size: var(--sj-fs-lg);
}
.total.main strong {
  font-size: var(--sj-fs-amount);
  line-height: 1.1;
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
@media (max-width: 820px) {
  .hero-side .add {
    flex: 1;
  }
}
.empty-mascot {
  margin: 0 auto var(--sj-space-2);
}
.list-head {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
}
.empty {
  text-align: center;
  padding: var(--sj-space-6) 0;
}
.empty p {
  margin: var(--sj-space-1) 0;
}
.empty-icon {
  font-size: 44px;
}
ul {
  list-style: none;
  margin: 0;
  padding: 0;
}
.legend a {
  display: flex;
  justify-content: space-between;
  padding: 4px var(--sj-space-2);
  margin: 0 calc(-1 * var(--sj-space-2));
  border-radius: var(--sj-radius-sm);
  color: inherit;
  font-size: var(--sj-fs-sm);
  text-decoration: none;
}
.legend a:hover {
  background: var(--sj-soft);
}
.list-meta {
  display: inline-flex;
  align-items: baseline;
  gap: var(--sj-space-3);
}
.view-all {
  display: inline-flex;
  align-items: center;
  color: var(--sj-primary-text);
  font-weight: var(--sj-fw-medium);
  text-decoration: none;
}
.status {
  display: flex;
  justify-content: center;
  gap: var(--sj-space-4);
  margin-top: var(--sj-space-6);
  font-size: var(--sj-fs-xs);
}
.status span {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--sj-danger);
}
.dot.ok {
  background: var(--sj-income);
}
.nav-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 36px;
  padding: 0 var(--sj-space-3);
  border-radius: var(--sj-radius-pill);
  background: var(--sj-card);
  color: var(--sj-primary-text);
  font-size: var(--sj-fs-sm);
  font-weight: var(--sj-fw-medium);
  text-decoration: none;
  box-shadow: var(--sj-shadow-card);
}
</style>
