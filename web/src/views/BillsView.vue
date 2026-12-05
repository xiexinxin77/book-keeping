<script setup>
import { computed, h, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { yuanToCents, centsToYuanInput } from '@/utils/money'
import { api } from '@/api/http'
import { useLedgerStore } from '@/stores/ledger'
import { useErrorText } from '@/composables/useErrorText'
import { useToast } from '@/composables/useToast'
import { useFormat } from '@/composables/useFormat'
import { shiftMonth, toDateStr, toMonthStr } from '@/composables/useDates'
import PageHeader from '@/components/PageHeader.vue'
import CategoryIcon from '@/components/CategoryIcon.vue'
import { ChevronLeft, ChevronRight, Funnel, Search } from 'lucide-vue-next'
import {
  NAlert,
  NButton,
  NDivider,
  NEmpty,
  NInput,
  NInputNumber,
  NSelect,
  NSpin,
  NTab,
  NTabs,
  NTag,
} from 'naive-ui'
import DayGroupList from '@/components/DayGroupList.vue'
import AddButton from '@/components/AddButton.vue'
import TransactionDialog from '@/components/TransactionDialog.vue'
import SlideText from '@/components/SlideText.vue'
import { useCountUp } from '@/composables/useMotion'

/**
 * 账单明细（排期 C8、C9）：按月看全部流水，按天分组 + 当日小计，滚动加载；
 * 可按收支、分类（一级含子分类）、备注关键字、金额区间筛选。筛选条件同步到地址栏，刷新或分享链接后不丢。
 * 地址栏带 year（从统计页的年统计点进来）时按整年看。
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
const thisYear = thisMonth.slice(0, 4)
const q = route.query
const filters = reactive({
  month: /^\d{4}-\d{2}$/.test(q.month) ? q.month : thisMonth,
  /** 按整年看时为 'yyyy'，否则为空 */
  year: /^\d{4}$/.test(q.year) ? q.year : '',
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
/** 换条件后重新查的那一段时间：旧列表先变淡，新结果到了再换（不清空，避免页面高度跳动） */
const refreshing = ref(false)
const error = ref('')
let seq = 0

/**
 * 列表整体换掉（换月份、换筛选）时改 key 让列表重新挂载、从头依次浮现；
 * 记账 / 删除后的刷新不改 key，只让那一笔进出场，其余平滑补位。
 */
const listKey = ref(0)
let swapList = true

const expenseShown = useCountUp(() => summary.value?.expense)
const incomeShown = useCountUp(() => summary.value?.income)
const balanceShown = useCountUp(() => summary.value?.balance)

const trees = reactive({ EXPENSE: [], INCOME: [] })
const dialog = reactive({ open: false, transaction: null })
const sentinel = ref(null)

const ledgerId = computed(() => ledgerStore.current?.id ?? null)
const readonly = computed(() => ledgerStore.current?.status === 'ARCHIVED')
const filtered = computed(
  () => !!(filters.type || filters.categoryId || filters.keyword.trim() || filters.min || filters.max),
)

// ---------- 筛选条件 ----------

/** 分类下拉（NSelect）：选了收支就只列那一种；「全部」时两种分组列出。子分类缩进显示，可输入搜索 */
const categoryOptions = computed(() => {
  const types = filters.type ? [filters.type] : ['EXPENSE', 'INCOME']
  return types.map((tp) => ({
    type: 'group',
    key: tp,
    label: t(tp === 'EXPENSE' ? 'bills.expense' : 'bills.income'),
    children: trees[tp].flatMap((p) => [
      { value: p.id, label: name(p), icon: p.icon, indent: false },
      ...p.children.map((c) => ({ value: c.id, label: name(c), icon: c.icon, indent: true })),
    ]),
  }))
})

function renderCategoryOption(option) {
  if (option.type === 'group' || !option.icon) return option.label
  return h(
    'span',
    { style: `display:inline-flex;align-items:center;gap:6px;${option.indent ? 'padding-left:14px' : ''}` },
    [h(CategoryIcon, { icon: option.icon, size: 17 }), option.label],
  )
}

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
  const period = filters.year
    ? { from: `${filters.year}-01-01`, to: `${filters.year}-12-31` }
    : { month: filters.month }
  return {
    ...period,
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
  if (filters.year) query.year = filters.year
  else if (filters.month !== thisMonth) query.month = filters.month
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
  if (reset) refreshing.value = true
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
    if (reset && swapList) listKey.value++
    if (reset) swapList = false
    days.value = reset ? res.days : mergeDays(days.value, res.days)
    page.value = next
    hasMore.value = res.hasMore
  } catch (e) {
    if (mySeq === seq) error.value = errorText(e)
  } finally {
    if (mySeq === seq) {
      loading.value = false
      refreshing.value = false
    }
  }
}

/** @param {boolean} [swap] true = 条件变了，列表整体换掉（见 listKey） */
function reload(swap = true) {
  if (swap) swapList = true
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
  () => [filters.month, filters.year, filters.type, filters.categoryId, filters.min, filters.max],
  () => {
    if (!amountRange.value.invalid) reload()
  },
)
let keywordTimer = 0
watch(
  () => filters.keyword,
  () => {
    clearTimeout(keywordTimer)
    keywordTimer = setTimeout(() => reload(), 300)
  },
)

function setType(tp) {
  filters.type = tp
  // 分类和收支类型对不上时清掉
  if (tp && filters.categoryId && categoryType(filters.categoryId) !== tp) filters.categoryId = null
}

function onCategoryChange(id) {
  id = id ?? null
  filters.categoryId = id
  // 「全部」下选了分类，收支跟着分类走
  if (id && !filters.type) filters.type = categoryType(id) ?? ''
}

function goMonth(delta) {
  if (delta === 0) {
    filters.year = ''
    filters.month = thisMonth
  } else if (filters.year) {
    filters.year = String(Number(filters.year) + delta)
  } else {
    filters.month = shiftMonth(filters.month, delta)
  }
}

const periodTitle = computed(() => (filters.year ? t('stats.yearTitle', { y: filters.year }) : monthLabel(filters.month)))
const atLatest = computed(() => (filters.year ? filters.year >= thisYear : filters.month >= thisMonth))
const isNow = computed(() => !filters.year && filters.month === thisMonth)

function resetFilters() {
  Object.assign(filters, {
    type: '',
    categoryId: null,
    keyword: '',
    min: '',
    max: '',
  })
}

/** 分类下拉做成胶囊形，和搜索框一致 */
const pillSelect = { peers: { InternalSelection: { borderRadius: '999px' } } }

/** 金额区间用 NInputNumber（数字），filters 里仍存「12.5」这样的字符串，方便放进地址栏 */
const amountValue = (key) => {
  const cents = filters[key] ? yuanToCents(filters[key]) : null
  return cents === null ? null : cents / 100
}
function setAmount(key, v) {
  if (v === null || v === undefined || Number.isNaN(v)) {
    filters[key] = ''
    return
  }
  const cents = yuanToCents(String(v))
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

const defaultDate = computed(() => {
  if (filters.year) return filters.year === thisYear ? toDateStr() : `${filters.year}-01-01`
  return filters.month === thisMonth ? toDateStr() : `${filters.month}-01`
})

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
  if (filters.year) {
    if (savedMonth.slice(0, 4) !== filters.year) filters.year = savedMonth.slice(0, 4)
    else await reload(false)
  } else if (savedMonth !== filters.month) {
    filters.month = savedMonth // watch 会重新查
  } else await reload(false)
}
async function onDeleted() {
  dialog.open = false
  toast.show(t('txn.deleted'))
  await reload(false)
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
          <NButton
            quaternary
            circle
            :aria-label="t(filters.year ? 'stats.prevYear' : 'home.prevMonth')"
            @click="goMonth(-1)"
          >
            <template #icon><ChevronLeft :size="20" /></template>
          </NButton>
          <h2 class="num"><SlideText :value="filters.year || filters.month" :text="periodTitle" /></h2>
          <NButton
            quaternary
            circle
            :aria-label="t(filters.year ? 'stats.nextYear' : 'home.nextMonth')"
            :disabled="atLatest"
            @click="goMonth(1)"
          >
            <template #icon><ChevronRight :size="20" /></template>
          </NButton>
          <NButton v-if="!isNow" size="tiny" secondary class="back-now" @click="goMonth(0)">
            {{ t('home.thisMonth') }}
          </NButton>
        </div>
        <div class="totals" data-testid="bills-totals">
          <div class="total">
            <span class="sj-muted">{{ t('home.expense') }}</span>
            <strong class="num expense">{{ summary ? money(expenseShown) : '—' }}</strong>
          </div>
          <div class="total">
            <span class="sj-muted">{{ t('home.income') }}</span>
            <strong class="num income">{{ summary ? money(incomeShown) : '—' }}</strong>
          </div>
          <div class="total">
            <span class="sj-muted">{{ t('home.balance') }}</span>
            <strong class="num">{{ summary ? money(balanceShown) : '—' }}</strong>
          </div>
        </div>
      </div>

      <div class="filters">
        <NTabs
          type="segment"
          class="type-tabs"
          :value="filters.type || 'ALL'"
          :aria-label="t('txn.expense') + '/' + t('txn.income')"
          @update:value="(v) => setType(v === 'ALL' ? '' : v)"
        >
          <NTab name="ALL">{{ t('bills.all') }}</NTab>
          <NTab name="EXPENSE">{{ t('bills.expense') }}</NTab>
          <NTab name="INCOME">{{ t('bills.income') }}</NTab>
        </NTabs>

        <NSelect
          class="select"
          :aria-label="t('txn.category')"
          :value="filters.categoryId"
          :options="categoryOptions"
          :render-label="renderCategoryOption"
          :placeholder="t('bills.allCategories')"
          :consistent-menu-width="false"
          :theme-overrides="pillSelect"
          filterable
          clearable
          data-testid="category-filter"
          @update:value="onCategoryChange"
        />

        <NInput
          v-model:value="filters.keyword"
          class="search"
          round
          clearable
          :maxlength="50"
          :placeholder="t('bills.searchPlaceholder')"
          :input-props="{ type: 'search', 'aria-label': t('bills.searchPlaceholder') }"
        >
          <template #prefix><Search :size="18" /></template>
        </NInput>

        <NButton text type="primary" class="more-btn" :aria-expanded="showMore" @click="showMore = !showMore">
          <template #icon><Funnel :size="16" /></template>
          {{ showMore ? t('bills.less') : t('bills.more') }}
        </NButton>
      </div>

      <Transition name="sj-fade-in">
        <div v-if="showMore" class="filters more">
          <label class="range">
            <span class="sj-muted">{{ t('bills.minAmount') }}</span>
            <NInputNumber
              class="num"
              :value="amountValue('min')"
              :min="0"
              :precision="2"
              :show-button="false"
              :update-value-on-input="false"
              round
              placeholder="0"
              clearable
              @update:value="(v) => setAmount('min', v)"
            />
          </label>
          <span class="sj-muted">—</span>
          <label class="range">
            <span class="sj-muted">{{ t('bills.maxAmount') }}</span>
            <NInputNumber
              class="num"
              :value="amountValue('max')"
              :min="0"
              :precision="2"
              :show-button="false"
              :update-value-on-input="false"
              round
              placeholder="∞"
              clearable
              @update:value="(v) => setAmount('max', v)"
            />
          </label>
          <p v-if="amountRange.invalid" class="sj-error range-error">
            {{ t('bills.amountRangeInvalid') }}
          </p>
        </div>
      </Transition>

      <Transition name="sj-fade-in">
        <div v-if="filtered" class="filtered-bar">
          <NTag round :bordered="false" type="primary" size="small">
            {{ t('bills.filteredCount', { n: summary?.count ?? 0 }) }}
          </NTag>
          <NButton text type="primary" size="small" @click="resetFilters">
            {{ t('bills.reset') }}
          </NButton>
        </div>
      </Transition>
    </section>

    <NAlert v-if="error" type="error" class="banner" role="alert">
      {{ error }}
      <NButton size="small" secondary class="retry" @click="init">{{ t('common.retry') }}</NButton>
    </NAlert>

    <!-- 流水 -->
    <section class="sj-card list" :class="{ stale: refreshing && days.length }">
      <div v-if="summary && !filtered && summary.count" class="list-head sj-muted small">
        {{ t('bills.count', { n: summary.count }) }}
      </div>

      <Transition name="sj-fade-in">
        <NEmpty
          v-if="summary && !days.length && !loading"
          class="empty"
          :description="filtered ? t('bills.emptyFiltered') : t('bills.empty')"
        >
          <template #icon>
            <span class="empty-icon" aria-hidden="true">{{ filtered ? '🔍' : '🫙' }}</span>
          </template>
          <template #extra>
            <span class="sj-muted small">{{ filtered ? t('bills.emptyFilteredHint') : t('home.emptyHint') }}</span>
          </template>
        </NEmpty>
      </Transition>

      <DayGroupList :key="listKey" :days="days" :readonly="readonly" @edit="openEdit" />

      <div ref="sentinel" class="sentinel" />
      <div v-if="loading && (!refreshing || !days.length)" class="center"><NSpin size="small" :description="t('common.loading')" /></div>
      <div v-else-if="hasMore" class="center">
        <NButton secondary @click="loadPage(false)">
          {{ t('bills.loadMore') }}
        </NButton>
      </div>
      <NDivider v-else-if="days.length && page > 1" class="no-more">
        {{ t('bills.noMore') }}
      </NDivider>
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
  </div>
</template>

<style lang="less" scoped>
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
  h2 {
    margin: 0;
    min-width: 8ch;
    text-align: center;
    font-size: var(--sj-fs-lg);
  }
}
.back-now {
  margin-left: var(--sj-space-2);
}
.totals {
  display: flex;
  gap: var(--sj-space-5);
}
.total {
  display: flex;
  flex-direction: column;
  font-size: var(--sj-fs-xs);
  strong {
    font-size: var(--sj-fs-md);
  }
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
.type-tabs {
  width: auto;
  :deep(.n-tabs-tab) {
    padding: 6px var(--sj-space-4);
  }
}
.select {
  width: 200px;
}
.search {
  flex: 1;
  min-width: 180px;
  color: var(--sj-muted);
}
.more-btn {
  padding: 0 var(--sj-space-2);
}
.more {
  padding-top: var(--sj-space-1);
}
.range {
  display: inline-flex;
  align-items: center;
  gap: var(--sj-space-2);
  font-size: var(--sj-fs-sm);
  :deep(.n-input-number) {
    width: 120px;
  }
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
  .retry {
    margin-left: var(--sj-space-2);
  }
}
.list-head {
  margin-bottom: var(--sj-space-2);
}
.list {
  transition: opacity var(--sj-dur-base) var(--sj-ease-standard);
  &.stale {
    opacity: 0.55;
  }
}
.small {
  font-size: var(--sj-fs-sm);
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
.no-more.n-divider {
  margin: var(--sj-space-4) 0 0;
  font-size: var(--sj-fs-sm);
}
.sentinel {
  height: 1px;
}
.center {
  text-align: center;
  margin: var(--sj-space-3) 0 0;
}
@media @screen-sm {
  .totals {
    width: 100%;
    justify-content: space-between;
  }
  .select {
    width: auto;
    flex: 1;
  }
}
</style>
