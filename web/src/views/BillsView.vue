<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { yuanToCents, centsToYuanInput } from '@sugarjar/shared'
import { api } from '@/api/http'
import { useLedgerStore } from '@/stores/ledger'
import { useErrorText } from '@/composables/useErrorText'
import { useToast } from '@/composables/useToast'
import { useFormat } from '@/composables/useFormat'
import { shiftMonth, toDateStr, toMonthStr } from '@/composables/useDates'
import PageHeader from '@/components/PageHeader.vue'
import SjIcon from '@/components/SjIcon.vue'
import DayGroupList from '@/components/DayGroupList.vue'
import AddButton from '@/components/AddButton.vue'
import TransactionDialog from '@/components/TransactionDialog.vue'

/**
 * 账单明细（排期 C8、C9）：按月看全部流水，按天分组 + 当日小计，滚动加载；
 * 可按收支、分类（一级含子分类）、备注关键字、金额区间筛选。筛选条件同步到地址栏，刷新或分享链接后不丢。
 */
const PAGE_SIZE = 30

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const ledgerStore = useLedgerStore()
const errorText = useErrorText()
const toast = useToast()
const { money, monthLabel, name } = useFormat()

const thisMonth = toMonthStr()
const q = route.query
const filters = reactive({
  month: /^\d{4}-\d{2}$/.test(q.month) ? q.month : thisMonth,
  type: q.type === 'EXPENSE' || q.type === 'INCOME' ? q.type : '',
  categoryId: q.categoryId ? Number(q.categoryId) || null : null,
  keyword: typeof q.q === 'string' ? q.q : '',
  min: typeof q.min === 'string' ? q.min : '',
  max: typeof q.max === 'string' ? q.max : '',
})
const showMore = ref(!!(filters.min || filters.max))

/** 合计（按全部符合条件的账目算） */
const summary = ref(null)
/** 已加载的天（多页合并） */
const days = ref([])
const page = ref(0)
const hasMore = ref(false)
const loading = ref(false)
const error = ref('')
let seq = 0

const trees = reactive({ EXPENSE: [], INCOME: [] })
const dialog = reactive({ open: false, transaction: null })
const sentinel = ref(null)

const ledgerId = computed(() => ledgerStore.current?.id ?? null)
const readonly = computed(() => ledgerStore.current?.status === 'ARCHIVED')
const filtered = computed(
  () => !!(filters.type || filters.categoryId || filters.keyword.trim() || filters.min || filters.max),
)

// ---------- 筛选条件 ----------

/** 分类下拉：选了收支就只列那一种；「全部」时两种分组列出。子分类缩进显示 */
const categoryGroups = computed(() => {
  const types = filters.type ? [filters.type] : ['EXPENSE', 'INCOME']
  return types.map((tp) => ({
    type: tp,
    label: t(tp === 'EXPENSE' ? 'bills.expense' : 'bills.income'),
    options: trees[tp].flatMap((p) => [
      { id: p.id, label: `${p.icon} ${name(p)}` },
      ...p.children.map((c) => ({ id: c.id, label: `　${c.icon} ${name(c)}` })),
    ]),
  }))
})

function categoryType(id) {
  for (const tp of ['EXPENSE', 'INCOME']) {
    if (trees[tp].some((p) => p.id === id || p.children.some((c) => c.id === id))) return tp
  }
  return null
}

const amountRange = computed(() => {
  const min = filters.min ? yuanToCents(filters.min) : null
  const max = filters.max ? yuanToCents(filters.max) : null
  return { min, max, invalid: min !== null && max !== null && min > max }
})

function buildQuery(p) {
  return {
    month: filters.month,
    type: filters.type,
    categoryId: filters.categoryId,
    keyword: filters.keyword.trim(),
    minAmount: amountRange.value.min,
    maxAmount: amountRange.value.max,
    page: p,
    size: PAGE_SIZE,
  }
}

/** 地址栏只放有值的条件 */
function syncUrl() {
  const query = {}
  if (filters.month !== thisMonth) query.month = filters.month
  if (filters.type) query.type = filters.type
  if (filters.categoryId) query.categoryId = String(filters.categoryId)
  if (filters.keyword.trim()) query.q = filters.keyword.trim()
  if (filters.min) query.min = filters.min
  if (filters.max) query.max = filters.max
  router.replace({ query })
}

// ---------- 数据 ----------

/** 新一页的天并进已加载的列表：同一天被分在两页时，接在那天后面 */
function mergeDays(list, incoming) {
  const out = list.slice()
  const seen = new Set(out.flatMap((d) => d.items.map((x) => x.id)))
  for (const day of incoming) {
    const items = day.items.filter((x) => !seen.has(x.id))
    const last = out[out.length - 1]
    if (last && last.date === day.date) {
      out[out.length - 1] = { ...last, items: [...last.items, ...items] }
    } else if (items.length) {
      out.push({ ...day, items })
    }
  }
  return out
}

async function loadPage(reset) {
  if (!ledgerId.value || amountRange.value.invalid) return
  if (!reset && (loading.value || !hasMore.value)) return
  const mySeq = reset ? ++seq : seq
  const next = reset ? 1 : page.value + 1
  loading.value = true
  error.value = ''
  try {
    const res = await api.transaction.search(ledgerId.value, buildQuery(next))
    if (mySeq !== seq) return // 条件已经变了，丢掉过期结果
    summary.value = {
      income: res.income,
      expense: res.expense,
      balance: res.balance,
      count: res.count,
    }
    days.value = reset ? res.days : mergeDays(days.value, res.days)
    page.value = next
    hasMore.value = res.hasMore
  } catch (e) {
    if (mySeq === seq) error.value = errorText(e)
  } finally {
    if (mySeq === seq) loading.value = false
  }
}

function reload() {
  syncUrl()
  hasMore.value = false
  return loadPage(true)
}

async function loadCategories() {
  const [expense, income] = await Promise.all([
    api.category.tree(ledgerId.value, 'EXPENSE'),
    api.category.tree(ledgerId.value, 'INCOME'),
  ])
  trees.EXPENSE = expense
  trees.INCOME = income
}

async function init() {
  error.value = ''
  try {
    await ledgerStore.ensure()
    await loadCategories()
    // 地址里带的分类不属于这个账本时去掉
    if (filters.categoryId && !categoryType(filters.categoryId)) filters.categoryId = null
    await reload()
  } catch (e) {
    error.value = errorText(e)
  }
}

// 收支、分类、月份、金额一变就重新查；关键字停顿 300ms 再查
watch(
  () => [filters.month, filters.type, filters.categoryId, filters.min, filters.max],
  () => {
    if (!amountRange.value.invalid) reload()
  },
)
let keywordTimer = 0
watch(
  () => filters.keyword,
  () => {
    clearTimeout(keywordTimer)
    keywordTimer = setTimeout(reload, 300)
  },
)

function setType(tp) {
  filters.type = tp
  // 分类和收支类型对不上时清掉
  if (tp && filters.categoryId && categoryType(filters.categoryId) !== tp) filters.categoryId = null
}

function onCategoryChange(e) {
  const id = e.target.value ? Number(e.target.value) : null
  filters.categoryId = id
  // 「全部」下选了分类，收支跟着分类走
  if (id && !filters.type) filters.type = categoryType(id) ?? ''
}

function goMonth(delta) {
  filters.month = delta === 0 ? thisMonth : shiftMonth(filters.month, delta)
}

function resetFilters() {
  Object.assign(filters, {
    type: '',
    categoryId: null,
    keyword: '',
    min: '',
    max: '',
  })
}

/** 金额输入框失焦时规范成「12.5」这样的写法，不合法的清空 */
function normalizeAmount(key) {
  if (!filters[key]) return
  const cents = yuanToCents(filters[key])
  filters[key] = cents === null ? '' : centsToYuanInput(cents)
}

// ---------- 滚动加载 ----------

let observer = null
onMounted(() => {
  init()
  if ('IntersectionObserver' in window) {
    observer = new IntersectionObserver(
      (entries) => {
        if (entries.some((e) => e.isIntersecting)) loadPage(false)
      },
      { rootMargin: '240px' },
    )
    watch(
      sentinel,
      (el, old) => {
        if (old) observer.unobserve(old)
        if (el) observer.observe(el)
      },
      { immediate: true },
    )
  }
})
onBeforeUnmount(() => {
  observer?.disconnect()
  clearTimeout(keywordTimer)
})

// ---------- 记一笔 / 改一笔 ----------

const defaultDate = computed(() => (filters.month === thisMonth ? toDateStr() : `${filters.month}-01`))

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
  const savedMonth = saved.occurredAt.slice(0, 7)
  if (savedMonth !== filters.month)
    filters.month = savedMonth // watch 会重新查
  else await reload()
}
async function onDeleted() {
  dialog.open = false
  toast.show(t('txn.deleted'))
  await reload()
}
</script>

<template>
  <div class="page">
    <PageHeader :title="t('bills.title')">
      <AddButton class="add" :icon-size="20" :disabled="!ledgerId || readonly" @click="openCreate" />
    </PageHeader>

    <!-- 月份 + 合计 + 筛选 -->
    <section class="sj-card panel">
      <div class="top">
        <div class="month-nav">
          <button class="sj-icon-btn" type="button" :aria-label="t('home.prevMonth')" @click="goMonth(-1)">
            <SjIcon name="back" />
          </button>
          <h2 class="num">{{ monthLabel(filters.month) }}</h2>
          <button
            class="sj-icon-btn"
            type="button"
            :aria-label="t('home.nextMonth')"
            :disabled="filters.month >= thisMonth"
            @click="goMonth(1)"
          >
            <SjIcon name="chevron" />
          </button>
          <button v-if="filters.month !== thisMonth" class="sj-chip back-now" type="button" @click="goMonth(0)">
            {{ t('home.thisMonth') }}
          </button>
        </div>
        <div class="totals" data-testid="bills-totals">
          <div class="total">
            <span class="sj-muted">{{ t('home.expense') }}</span>
            <strong class="num expense">{{ summary ? money(summary.expense) : '—' }}</strong>
          </div>
          <div class="total">
            <span class="sj-muted">{{ t('home.income') }}</span>
            <strong class="num income">{{ summary ? money(summary.income) : '—' }}</strong>
          </div>
          <div class="total">
            <span class="sj-muted">{{ t('home.balance') }}</span>
            <strong class="num">{{ summary ? money(summary.balance) : '—' }}</strong>
          </div>
        </div>
      </div>

      <div class="filters">
        <div class="sj-segmented" role="group" :aria-label="t('txn.expense') + '/' + t('txn.income')">
          <button
            v-for="tp in ['', 'EXPENSE', 'INCOME']"
            :key="tp || 'ALL'"
            type="button"
            :aria-pressed="filters.type === tp"
            :data-type="tp || 'ALL'"
            @click="setType(tp)"
          >
            {{ t(tp === 'EXPENSE' ? 'bills.expense' : tp === 'INCOME' ? 'bills.income' : 'bills.all') }}
          </button>
        </div>

        <select
          class="select"
          :aria-label="t('txn.category')"
          :value="filters.categoryId ?? ''"
          data-testid="category-filter"
          @change="onCategoryChange"
        >
          <option value="">{{ t('bills.allCategories') }}</option>
          <optgroup v-for="g in categoryGroups" :key="g.type" :label="g.label">
            <option v-for="o in g.options" :key="o.id" :value="o.id">
              {{ o.label }}
            </option>
          </optgroup>
        </select>

        <label class="search">
          <SjIcon name="search" :size="18" />
          <input
            v-model="filters.keyword"
            type="search"
            maxlength="50"
            :placeholder="t('bills.searchPlaceholder')"
            :aria-label="t('bills.searchPlaceholder')"
          />
        </label>

        <button type="button" class="more-btn" :aria-expanded="showMore" @click="showMore = !showMore">
          <SjIcon name="filter" :size="16" />{{ showMore ? t('bills.less') : t('bills.more') }}
        </button>
      </div>

      <div v-if="showMore" class="filters more">
        <label class="range">
          <span class="sj-muted">{{ t('bills.minAmount') }}</span>
          <input
            v-model="filters.min"
            class="num"
            inputmode="decimal"
            maxlength="12"
            placeholder="0"
            @blur="normalizeAmount('min')"
          />
        </label>
        <span class="sj-muted">—</span>
        <label class="range">
          <span class="sj-muted">{{ t('bills.maxAmount') }}</span>
          <input
            v-model="filters.max"
            class="num"
            inputmode="decimal"
            maxlength="12"
            placeholder="∞"
            @blur="normalizeAmount('max')"
          />
        </label>
        <p v-if="amountRange.invalid" class="sj-error range-error">
          {{ t('bills.amountRangeInvalid') }}
        </p>
      </div>

      <div v-if="filtered" class="filtered-bar">
        <span class="sj-chip">{{ t('bills.filteredCount', { n: summary?.count ?? 0 }) }}</span>
        <button type="button" class="link-btn" @click="resetFilters">
          {{ t('bills.reset') }}
        </button>
      </div>
    </section>

    <p v-if="error" class="sj-error banner" role="alert">
      {{ error }}
      <button class="sj-btn-ghost" type="button" @click="init">
        {{ t('common.retry') }}
      </button>
    </p>

    <!-- 流水 -->
    <section class="sj-card list">
      <div v-if="summary && !filtered && summary.count" class="list-head sj-muted small">
        {{ t('bills.count', { n: summary.count }) }}
      </div>

      <div v-if="summary && !days.length && !loading" class="empty">
        <div class="empty-icon" aria-hidden="true">
          {{ filtered ? '🔍' : '🫙' }}
        </div>
        <p>{{ filtered ? t('bills.emptyFiltered') : t('bills.empty') }}</p>
        <p class="sj-muted small">
          {{ filtered ? t('bills.emptyFilteredHint') : t('home.emptyHint') }}
        </p>
      </div>

      <DayGroupList :days="days" :readonly="readonly" @edit="openEdit" />

      <div ref="sentinel" class="sentinel" />
      <p v-if="loading" class="sj-muted center">{{ t('common.loading') }}</p>
      <div v-else-if="hasMore" class="center">
        <button type="button" class="sj-btn-ghost" @click="loadPage(false)">
          {{ t('bills.loadMore') }}
        </button>
      </div>
      <p v-else-if="days.length && page > 1" class="sj-muted center small">
        {{ t('bills.noMore') }}
      </p>
    </section>

    <TransactionDialog
      :open="dialog.open"
      :ledger-id="ledgerId"
      :transaction="dialog.transaction"
      :default-date="defaultDate"
      @close="dialog.open = false"
      @saved="onSaved"
      @deleted="onDeleted"
    />
    <div v-if="toast.message.value" class="sj-toast" role="status">
      {{ toast.message.value }}
    </div>
  </div>
</template>

<style scoped>
.page {
  max-width: 820px;
  margin: 0 auto;
  padding: var(--sj-space-4) var(--sj-space-4) 96px;
  display: flex;
  flex-direction: column;
  gap: var(--sj-space-4);
}
.add {
  min-height: 44px;
  padding: 0 var(--sj-space-5);
}
.panel {
  display: flex;
  flex-direction: column;
  gap: var(--sj-space-4);
}
.top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--sj-space-3) var(--sj-space-5);
}
.month-nav {
  display: flex;
  align-items: center;
  gap: var(--sj-space-1);
}
.month-nav h2 {
  margin: 0;
  min-width: 8ch;
  text-align: center;
  font-size: var(--sj-fs-lg);
}
.back-now {
  margin-left: var(--sj-space-2);
  border: none;
  cursor: pointer;
}
.totals {
  display: flex;
  gap: var(--sj-space-5);
}
.total {
  display: flex;
  flex-direction: column;
  font-size: var(--sj-fs-xs);
}
.total strong {
  font-size: var(--sj-fs-md);
}
.expense {
  color: var(--sj-expense);
}
.income {
  color: var(--sj-income);
}
.filters {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sj-space-2);
}
.filters .sj-segmented button {
  padding: 6px var(--sj-space-4);
}
.select,
.search,
.range input {
  height: 40px;
  border: 1.5px solid var(--sj-divider);
  border-radius: var(--sj-radius-pill);
  background: var(--sj-card);
}
.select {
  max-width: 220px;
  padding: 0 var(--sj-space-3);
  font-size: var(--sj-fs-sm);
}
.search {
  flex: 1;
  min-width: 180px;
  display: flex;
  align-items: center;
  gap: var(--sj-space-2);
  padding: 0 var(--sj-space-3);
  color: var(--sj-muted);
}
.search:focus-within,
.select:focus,
.range input:focus {
  border-color: var(--sj-primary);
  outline: none;
}
.search input {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  color: var(--sj-ink);
  font-size: var(--sj-fs-sm);
}
.more-btn,
.link-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  min-height: 36px;
  padding: 0 var(--sj-space-2);
  border: none;
  background: transparent;
  color: var(--sj-primary-text);
  font-size: var(--sj-fs-sm);
  font-weight: var(--sj-fw-medium);
  cursor: pointer;
}
.more {
  padding-top: var(--sj-space-1);
}
.range {
  display: inline-flex;
  align-items: center;
  gap: var(--sj-space-2);
  font-size: var(--sj-fs-sm);
}
.range input {
  width: 110px;
  padding: 0 var(--sj-space-3);
  font-size: var(--sj-fs-sm);
}
.range-error {
  width: 100%;
  margin: 0;
}
.filtered-bar {
  display: flex;
  align-items: center;
  gap: var(--sj-space-2);
}
.banner {
  margin: 0;
}
.list-head {
  margin-bottom: var(--sj-space-2);
}
.small {
  font-size: var(--sj-fs-sm);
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
.sentinel {
  height: 1px;
}
.center {
  text-align: center;
  margin: var(--sj-space-3) 0 0;
}
@media (max-width: 560px) {
  .totals {
    width: 100%;
    justify-content: space-between;
  }
  .select {
    max-width: none;
    flex: 1;
  }
}
</style>
