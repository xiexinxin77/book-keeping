<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { api } from '@/api/http'
import { useLedgerStore } from '@/stores/ledger'
import { useErrorText } from '@/composables/useErrorText'
import { useFormat } from '@/composables/useFormat'
import { parseDate, shiftMonth, toMonthStr } from '@/composables/useDates'
import PageHeader from '@/components/PageHeader.vue'
import DonutChart from '@/components/DonutChart.vue'
import TrendChart from '@/components/TrendChart.vue'
import SlideText from '@/components/SlideText.vue'
import CategoryIcon from '@/components/CategoryIcon.vue'
import { useCountUp } from '@/composables/useMotion'
import { ArrowDownRight, ArrowLeft, ArrowUpRight, ChevronLeft, ChevronRight, ReceiptText } from 'lucide-vue-next'
import { NAlert, NButton, NEmpty, NSkeleton, NTab, NTabs } from 'naive-ui'

/**
 * 统计页（排期 E1–E3、E5–E7）：按月 / 按年看收支合计、和上期对比、分类占比（点一级分类下钻到二级）、
 * 分类排行和趋势。点分类（没有子分类时）跳到账单明细并按这个分类筛选。
 * 月份 / 年份、收支都同步到地址栏。图表颜色取 --sj-chart-*，跟皮肤和深浅色走。
 */
const MAX_SLICES = 7 // 环形图最多 7 个分类，其余并进「其他」（第 8 个颜色是灰色）

const { t, locale } = useI18n()
const route = useRoute()
const router = useRouter()
const ledgerStore = useLedgerStore()
const errorText = useErrorText()
const { money, monthLabel, name } = useFormat()

const thisMonth = toMonthStr()
const thisYear = thisMonth.slice(0, 4)
const q = route.query
const state = reactive({
  unit: /^\d{4}$/.test(q.year) ? 'YEAR' : 'MONTH',
  month: /^\d{4}-\d{2}$/.test(q.month) ? q.month : thisMonth,
  year: /^\d{4}$/.test(q.year) ? q.year : thisYear,
  type: q.type === 'INCOME' ? 'INCOME' : 'EXPENSE',
})
/** 下钻中的一级分类 id */
const drillId = ref(null)

/** @type {import('vue').Ref<import('@/api/types').StatsSummary | null>} */
const data = ref(null)
const loading = ref(true)
const error = ref('')
let seq = 0

const ledgerId = computed(() => ledgerStore.current?.id ?? null)
const yearly = computed(() => state.unit === 'YEAR')
const typeLabel = computed(() => t(state.type === 'EXPENSE' ? 'home.expense' : 'home.income'))

// ---------- 周期 ----------

const periodTitle = computed(() => (yearly.value ? t('stats.yearTitle', { y: state.year }) : monthLabel(state.month)))
const atLatest = computed(() => (yearly.value ? state.year >= thisYear : state.month >= thisMonth))
const isNow = computed(() => (yearly.value ? state.year === thisYear : state.month === thisMonth))

function go(delta) {
  if (yearly.value) state.year = delta === 0 ? thisYear : String(Number(state.year) + delta)
  else state.month = delta === 0 ? thisMonth : shiftMonth(state.month, delta)
}

function setUnit(unit) {
  // 月 ↔ 年 切换时保持在同一年：从 2025-03 切到年 = 2025；从 2025 切回月 = 2025 年当前选中的月份
  if (unit === 'YEAR') state.year = state.month.slice(0, 4)
  else if (state.month.slice(0, 4) !== state.year) state.month = state.year === thisYear ? thisMonth : `${state.year}-12`
  state.unit = unit
}

/** 标题左右滑动用的可比较值：年 '2026' / 月 '2026-12' */
const periodKey = computed(() => (yearly.value ? state.year : state.month))

/** 账单明细的周期参数 */
const billsPeriod = computed(() => (yearly.value ? { year: state.year } : { month: state.month }))

// ---------- 数据 ----------

async function load() {
  if (!ledgerId.value) return
  const mySeq = ++seq
  error.value = ''
  loading.value = true
  try {
    const res = await api.stats.summary(ledgerId.value, yearly.value ? { year: state.year } : { month: state.month })
    if (mySeq === seq) data.value = res
  } catch (e) {
    if (mySeq === seq) error.value = errorText(e)
  } finally {
    if (mySeq === seq) loading.value = false
  }
}

function syncUrl() {
  const query = {}
  if (yearly.value) query.year = state.year
  else if (state.month !== thisMonth) query.month = state.month
  if (state.type === 'INCOME') query.type = 'INCOME'
  router.replace({ query })
}

watch(
  () => [state.unit, state.month, state.year],
  () => {
    syncUrl()
    load()
  },
)
watch(
  () => state.type,
  () => {
    syncUrl()
    drillId.value = null
  },
)

async function init() {
  error.value = ''
  try {
    await ledgerStore.ensure()
    await load()
  } catch (e) {
    error.value = errorText(e)
    loading.value = false
  }
}

// ---------- 合计和对比 ----------

const pctFormat = computed(
  () => new Intl.NumberFormat(locale.value, { style: 'percent', maximumFractionDigits: 1, minimumFractionDigits: 0 }),
)

/** 和上期比：{ dir: 'up' | 'down' | 'same', text } 或 null（两期都没有时不显示） */
function compare(field) {
  if (!data.value) return null
  const cur = data.value.current[field]
  const prev = data.value.previous[field]
  if (!cur && !prev) return null
  const vs = t(`stats.vs.${data.value.unit}${data.value.partial ? '_partial' : ''}`)
  if (!prev) return { dir: 'none', text: t('stats.noPrev') }
  const diff = (cur - prev) / prev
  if (Math.abs(diff) < 0.0005) return { dir: 'same', text: `${vs} ${t('stats.same')}` }
  return { dir: diff > 0 ? 'up' : 'down', text: `${vs} ${diff > 0 ? '+' : '−'}${pctFormat.value.format(Math.abs(diff))}` }
}
const expenseVs = computed(() => compare('expense'))

/** 合计金额滚动到新值 */
const expenseShown = useCountUp(() => data.value?.current.expense)
const incomeShown = useCountUp(() => data.value?.current.income)
const balanceShown = useCountUp(() => data.value?.current.balance)
const avgShown = useCountUp(() => data.value?.avgExpense)
const incomeVs = computed(() => compare('income'))

/** 对比的日期范围，放在 title 里 */
const previousRange = computed(() => {
  if (!data.value) return ''
  const f = new Intl.DateTimeFormat(locale.value, { year: 'numeric', month: 'short', day: 'numeric' })
  const p = data.value.previous
  return `${f.format(parseDate(p.from))} – ${f.format(parseDate(p.to))}`
})

// ---------- 分类 ----------

const categories = computed(() =>
  data.value ? (state.type === 'EXPENSE' ? data.value.expenseCategories : data.value.incomeCategories) : [],
)
const drilled = computed(() => categories.value.find((c) => c.categoryId === drillId.value && c.children.length) ?? null)
/** 当前显示的一层：一级分类，或下钻后的二级分类 */
const level = computed(() => (drilled.value ? drilled.value.children : categories.value))
const levelTotal = computed(() => level.value.reduce((s, c) => s + c.amount, 0))

const label = (c) => (c.self ? t('stats.selfItem', { name: name(c) }) : name(c))

/** 排行榜的每一行：颜色下标和环形图一致（前 7 个按金额排的分类有自己的颜色，其余是「其他」的灰色） */
const rows = computed(() =>
  level.value.map((c, i) => ({
    ...c,
    label: label(c),
    colorIndex: Math.min(i, MAX_SLICES),
    share: levelTotal.value ? c.amount / levelTotal.value : 0,
  })),
)

const slices = computed(() => {
  const head = rows.value.slice(0, MAX_SLICES)
  const rest = rows.value.slice(MAX_SLICES)
  const out = head.map((r) => ({ id: r.categoryId, self: r.self, name: r.label, value: r.amount, colorIndex: r.colorIndex }))
  if (rest.length) {
    out.push({ id: null, name: t('stats.other'), value: rest.reduce((s, r) => s + r.amount, 0), colorIndex: MAX_SLICES })
  }
  return out
})

const centerSub = computed(() => (drilled.value ? name(drilled.value) : typeLabel.value))

function billsLink(categoryId) {
  return { name: 'bills', query: { ...billsPeriod.value, type: state.type, categoryId } }
}

/** 点一个分类：有子分类就下钻，否则去账单明细 */
function openCategory(c) {
  if (!c || c.categoryId == null) return
  if (!drilled.value && c.children?.length) {
    drillId.value = c.categoryId
    return
  }
  router.push(billsLink(c.categoryId))
}

function onSliceSelect(slice) {
  if (!slice?.id) return
  openCategory(level.value.find((c) => c.categoryId === slice.id && !!c.self === !!slice.self))
}

const pct = (v) => pctFormat.value.format(v)

/** 排行榜换了一批数据（换周期、收支、下钻）时重新挂载，让每行重新依次浮现、进度条重新长出来 */
const rankKey = ref(0)
watch([data, () => state.type, drillId], () => rankKey.value++)

// ---------- 趋势 ----------

const compactFormat = computed(
  () => new Intl.NumberFormat(locale.value, { notation: 'compact', maximumFractionDigits: 1 }),
)
const axisMoney = (cents) => (cents === 0 ? '0' : `¥${compactFormat.value.format(cents / 100)}`)

const trendPoints = computed(() => {
  if (!data.value) return []
  const field = state.type === 'EXPENSE' ? 'expense' : 'income'
  const dayTitle = new Intl.DateTimeFormat(locale.value, { month: 'short', day: 'numeric', weekday: 'short' })
  const monthShort = new Intl.DateTimeFormat(locale.value, { month: 'short' })
  return data.value.trend.map((p) => {
    if (data.value.unit === 'YEAR') {
      const [y, m] = p.key.split('-').map(Number)
      return { key: p.key, label: monthShort.format(new Date(y, m - 1, 1)), title: monthLabel(p.key), value: p[field] }
    }
    const d = parseDate(p.key)
    return { key: p.key, label: String(d.getDate()), title: dayTitle.format(d), value: p[field] }
  })
})
const hasTrend = computed(() => trendPoints.value.some((p) => p.value > 0))

function onTrendSelect(p) {
  // 年统计点某个月 → 那个月的账单
  if (yearly.value) router.push({ name: 'bills', query: { month: p.key, type: state.type } })
}

onMounted(init)
</script>

<template>
  <div class="page">
    <PageHeader :title="t('stats.title')">
      <NTabs
        type="segment"
        size="small"
        class="unit-tabs"
        :value="state.unit"
        :aria-label="t('stats.period')"
        @update:value="setUnit"
      >
        <NTab name="MONTH">{{ t('stats.month') }}</NTab>
        <NTab name="YEAR">{{ t('stats.year') }}</NTab>
      </NTabs>
    </PageHeader>

    <NAlert v-if="error" type="error" class="banner" role="alert">
      {{ error }}
      <NButton size="small" secondary class="retry" @click="init">{{ t('common.retry') }}</NButton>
    </NAlert>

    <main class="grid sj-stagger">
      <!-- 周期 + 合计 -->
      <section class="sj-card sj-hero summary" data-testid="stats-summary">
        <div class="period-nav">
          <NButton
            quaternary
            circle
            :aria-label="t(yearly ? 'stats.prevYear' : 'home.prevMonth')"
            @click="go(-1)"
          >
            <template #icon><ChevronLeft :size="20" /></template>
          </NButton>
          <h2 class="num"><SlideText :value="periodKey" :text="periodTitle" /></h2>
          <NButton
            quaternary
            circle
            :aria-label="t(yearly ? 'stats.nextYear' : 'home.nextMonth')"
            :disabled="atLatest"
            @click="go(1)"
          >
            <template #icon><ChevronRight :size="20" /></template>
          </NButton>
          <NButton v-if="!isNow" size="tiny" secondary class="back-now" @click="go(0)">
            {{ t(yearly ? 'stats.thisYear' : 'stats.thisMonth') }}
          </NButton>
        </div>

        <div class="totals">
          <div class="total main">
            <span class="sj-muted">{{ t('home.expense') }}</span>
            <strong class="num expense">{{ data ? money(expenseShown) : '—' }}</strong>
            <span v-if="expenseVs" class="vs" :title="previousRange">
              <ArrowUpRight v-if="expenseVs.dir === 'up'" :size="14" />
              <ArrowDownRight v-else-if="expenseVs.dir === 'down'" :size="14" />
              {{ expenseVs.text }}
            </span>
          </div>
          <div class="total">
            <span class="sj-muted">{{ t('home.income') }}</span>
            <strong class="num income">{{ data ? money(incomeShown) : '—' }}</strong>
            <span v-if="incomeVs" class="vs" :title="previousRange">
              <ArrowUpRight v-if="incomeVs.dir === 'up'" :size="14" />
              <ArrowDownRight v-else-if="incomeVs.dir === 'down'" :size="14" />
              {{ incomeVs.text }}
            </span>
          </div>
          <div class="total">
            <span class="sj-muted">{{ t('home.balance') }}</span>
            <strong class="num">{{ data ? money(balanceShown) : '—' }}</strong>
          </div>
          <div class="total">
            <span class="sj-muted">{{ t(`stats.avg.${state.unit}`) }}</span>
            <strong class="num">{{ data ? money(avgShown) : '—' }}</strong>
          </div>
        </div>
      </section>

      <div class="type-row">
        <NTabs
          type="segment"
          class="type-tabs"
          :value="state.type"
          :theme-overrides="{ tabTextColorActiveSegment: state.type === 'EXPENSE' ? 'var(--sj-expense)' : 'var(--sj-income)' }"
          @update:value="(v) => (state.type = v)"
        >
          <NTab name="EXPENSE">{{ t('home.expense') }}</NTab>
          <NTab name="INCOME">{{ t('home.income') }}</NTab>
        </NTabs>
      </div>

      <!-- 分类占比 + 排行 -->
      <section class="sj-card categories" :class="{ stale: loading && data }" data-testid="stats-categories">
        <div class="card-head">
          <template v-if="drilled">
            <NButton quaternary circle size="small" :aria-label="t('stats.back')" @click="drillId = null">
              <template #icon><ArrowLeft :size="18" /></template>
            </NButton>
            <h2>
              <span class="crumb">{{ t('stats.all') }} /</span>
              <CategoryIcon :icon="drilled.icon" /> {{ name(drilled) }}
            </h2>
            <RouterLink class="link small" :to="billsLink(drilled.categoryId)">
              <ReceiptText :size="16" />{{ t('stats.viewBills') }}
            </RouterLink>
          </template>
          <h2 v-else>{{ t('stats.categoryTitle') }}</h2>
        </div>

        <Transition name="sj-fade-in">
          <div v-if="loading && !data" class="skeleton"><NSkeleton circle :width="180" :height="180" /></div>
          <NEmpty
            v-else-if="!level.length"
            class="empty"
            :description="t('stats.emptyCategory', { type: typeLabel })"
          />
          <div v-else class="cat-body">
            <DonutChart
              class="donut"
              :data="slices"
              :center-label="money(drilled ? drilled.amount : levelTotal)"
              :center-sub="centerSub"
              :value-formatter="money"
              :height="240"
              :label="t('stats.chartLabel', { type: typeLabel })"
              @select="onSliceSelect"
            />
            <div class="rank">
              <h3 class="sj-muted small">{{ t('stats.rankTitle') }}</h3>
              <ol :key="rankKey" class="rank-list">
                <li v-for="(r, i) in rows" :key="`${r.categoryId}-${r.self}`" :style="{ '--i': Math.min(i, 10) }">
                  <button type="button" class="rank-row sj-press-row" @click="openCategory(r)">
                    <span class="idx num sj-muted">{{ i + 1 }}</span>
                    <span class="icon" aria-hidden="true"><CategoryIcon :icon="r.icon" /></span>
                    <span class="main">
                      <span class="line1">
                        <span class="name">
                          <span class="dot" :style="{ background: `var(--sj-chart-${r.colorIndex + 1})` }" />{{ r.label }}
                        </span>
                        <span class="num amount">{{ money(r.amount) }}</span>
                      </span>
                      <span class="bar" aria-hidden="true">
                        <span
                          :style="{ width: `${Math.max(r.share * 100, 1)}%`, background: `var(--sj-chart-${r.colorIndex + 1})` }"
                        />
                      </span>
                      <span class="line2 sj-muted">
                        <span class="num">{{ pct(r.share) }}</span>
                        <span>{{ t('stats.count', { n: r.count }) }}</span>
                      </span>
                    </span>
                    <span class="go sj-muted" :title="!drilled && r.children.length ? t('stats.drill') : t('stats.viewBills')">
                      <ChevronRight :size="18" />
                    </span>
                  </button>
                </li>
              </ol>
            </div>
          </div>
        </Transition>
      </section>

      <!-- 趋势 -->
      <section class="sj-card trend" :class="{ stale: loading && data }" data-testid="stats-trend">
        <div class="card-head">
          <h2>{{ t(`stats.trendTitle.${state.unit}`, { type: typeLabel }) }}</h2>
          <span v-if="yearly && hasTrend" class="sj-muted small">{{ t('stats.trendHint') }}</span>
        </div>
        <Transition name="sj-fade-in">
          <div v-if="loading && !data" class="skeleton"><NSkeleton text :repeat="4" /></div>
          <NEmpty v-else-if="!hasTrend" class="empty" :description="t('stats.emptyCategory', { type: typeLabel })" />
          <TrendChart
            v-else
            :points="trendPoints"
            :tone="state.type === 'EXPENSE' ? 'expense' : 'income'"
            :average="state.type === 'EXPENSE' ? data.avgExpense : null"
            :average-label="t(`stats.avgLine.${state.unit}`)"
            :value-formatter="money"
            :axis-formatter="axisMoney"
            :clickable="yearly"
            :label="t('stats.trendLabel', { type: typeLabel })"
            @select="onTrendSelect"
          />
        </Transition>
      </section>
    </main>
  </div>
</template>

<style lang="less" scoped>
.page {
  max-width: 1080px;
  margin: 0 auto;
  padding: var(--sj-space-2) var(--sj-space-4) var(--sj-space-4);
}
.unit-tabs {
  width: 132px;
}
.banner {
  margin: 0 0 var(--sj-space-4);
  .retry {
    margin-left: var(--sj-space-2);
  }
}
.grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: var(--sj-space-4);
}
h2 {
  margin: 0;
  font-size: var(--sj-fs-md);
}
h3 {
  margin: 0 0 var(--sj-space-2);
  font-weight: var(--sj-fw-medium);
}
.small {
  font-size: var(--sj-fs-sm);
}

/* 合计卡 */
.summary {
  display: flex;
  flex-direction: column;
  gap: var(--sj-space-4);
}
.period-nav {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sj-space-1);
  h2 {
    min-width: 9ch;
    text-align: center;
    font-size: var(--sj-fs-xl);
    white-space: nowrap;
  }
}
.back-now {
  margin-left: var(--sj-space-2);
}
.totals {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, auto));
  justify-content: start;
  align-items: end;
  gap: var(--sj-space-4) var(--sj-space-6);
}
@media @screen-md {
  .totals {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .total.main {
    grid-column: 1 / -1;
  }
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
.vs {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  color: var(--sj-muted);
  font-size: 12px;
  white-space: nowrap;
}
.expense {
  color: var(--sj-expense);
}
.income {
  color: var(--sj-income);
}

.type-row {
  display: flex;
}
.type-tabs {
  width: 200px;
}

/* 换周期加载中：旧内容先变淡，新数据到了再恢复（不清空，避免高度跳动） */
.categories,
.trend {
  transition: opacity var(--sj-dur-base) var(--sj-ease-standard);
  &.stale {
    opacity: 0.55;
  }
}

/* 分类卡 */
.card-head {
  display: flex;
  align-items: center;
  gap: var(--sj-space-2);
  min-height: 32px;
  margin-bottom: var(--sj-space-3);
  h2 {
    flex: 1;
  }
}
.crumb {
  color: var(--sj-muted);
  font-weight: var(--sj-fw-medium);
}
.link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--sj-primary-text);
  font-weight: var(--sj-fw-medium);
  text-decoration: none;
}
.cat-body {
  display: grid;
  grid-template-columns: 280px minmax(0, 1fr);
  gap: var(--sj-space-5);
  align-items: start;
}
@media @screen-lg {
  .cat-body {
    grid-template-columns: minmax(0, 1fr);
  }
}
.rank-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.rank-list > li {
  animation: sj-rise-in var(--sj-dur-base) var(--sj-ease-out) backwards;
  animation-delay: calc(var(--i, 0) * var(--sj-stagger));
}
.rank-row {
  .sj-reset-button();
  width: 100%;
  display: grid;
  grid-template-columns: 20px 32px minmax(0, 1fr) 20px;
  align-items: center;
  gap: var(--sj-space-2);
  padding: var(--sj-space-2);
  border-radius: var(--sj-radius-md);
  text-align: left;
  cursor: pointer;
  &:hover {
    background: var(--sj-soft);
    .go {
      transform: translateX(3px);
    }
  }
}
.idx {
  font-size: var(--sj-fs-sm);
  text-align: center;
}
.icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: var(--sj-soft);
  font-size: 18px;
}
.main {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}
.line1,
.line2 {
  display: flex;
  justify-content: space-between;
  gap: var(--sj-space-2);
}
.line2 {
  font-size: 12px;
}
.name {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.dot {
  flex: none;
  width: 8px;
  height: 8px;
  border-radius: 50%;
}
.amount {
  font-weight: var(--sj-fw-bold);
  white-space: nowrap;
}
.bar {
  display: block;
  height: 6px;
  border-radius: 3px;
  background: var(--sj-soft);
  overflow: hidden;
  > span {
    display: block;
    height: 100%;
    border-radius: 3px;
    transform-origin: left center;
    /* 进度条从左边长出来（只在这一行出现时播一次） */
    animation: sj-grow-x var(--sj-dur-slow) var(--sj-ease-out) backwards;
    animation-delay: calc(var(--i, 0) * var(--sj-stagger) + var(--sj-dur-fast));
  }
}
.go {
  display: inline-flex;
  transition: transform var(--sj-dur-base) var(--sj-ease-spring);
}
.skeleton {
  display: flex;
  justify-content: center;
  padding: var(--sj-space-4) 0;
}
.trend .skeleton {
  display: block;
}
.empty {
  padding: var(--sj-space-6) 0;
}
</style>
