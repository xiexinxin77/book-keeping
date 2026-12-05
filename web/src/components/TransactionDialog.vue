<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { centsToYuanInput } from '@/utils/money'
import { evalAmountExpr, hasOperator, pressAmountKey, sanitizeAmountExpr } from '@/utils/amountExpr'
import { api } from '@/api/http'
import { useErrorText } from '@/composables/useErrorText'
import { newClientId, toDateStr, toTimeStr } from '@/composables/useDates'
import { Trash2 } from 'lucide-vue-next'
import { NAlert, NButton, NDatePicker, NInput, NModal, NPopconfirm, NSpin, NTab, NTabs, NTag } from 'naive-ui'
import AmountKeypad from './AmountKeypad.vue'
import CategoryIcon from './CategoryIcon.vue'

/**
 * 记一笔 / 改一笔弹窗。
 * 新建：transaction 为空；保存后关闭，或「再记一笔」（保留收支类型、分类、日期，清空金额和备注）。
 * 编辑：传入一笔账；可以改所有字段，也可以删除（气泡确认）。
 * 弹窗、日期、备注、按钮用 Naive UI；金额框、数字键盘、分类格子是原型里有特色的部分，保留手写。
 * 金额支持加减算式（如 12+8），用屏幕上的数字键盘或电脑键盘输入都行；保存时自动算出结果（C5）。
 */
const props = defineProps({
  open: { type: Boolean, default: false },
  ledgerId: { type: Number, default: null },
  /** 编辑时传入的账目（TransactionView）；新建时为 null */
  transaction: { type: Object, default: null },
  /** 新建时默认的日期 yyyy-MM-dd（首页在看上个月时，默认记到那个月） */
  defaultDate: { type: String, default: '' },
})
const emit = defineEmits(['close', 'saved', 'deleted'])
const { t, locale } = useI18n()
const errorText = useErrorText()

const MAX_CENTS = 100_000_000_00

const amountInput = ref(null)
const type = ref('EXPENSE')
/** 金额输入框里的内容：可能是算式，如「12+8」 */
const amount = ref('')
const parentId = ref(null)
const childId = ref(null)
const date = ref(toDateStr())
const note = ref('')
const busy = ref(false)
const error = ref('')
/** 一次提交一个 clientId；网络失败重试时沿用，后端据此去重，不会记两笔 */
let clientId = newClientId()

/** 两种类型的分类树，打开时加载 */
const trees = reactive({ EXPENSE: [], INCOME: [] })
const loadingCats = ref(false)

const isEdit = computed(() => !!props.transaction)

/** 触屏设备用屏幕键盘，不弹系统键盘 */
const touch = typeof window !== 'undefined' && window.matchMedia?.('(pointer: coarse)').matches
/** 算式的实时结果（分）；不是算式时为 null，不显示 */
const preview = computed(() => (hasOperator(amount.value) ? evalAmountExpr(amount.value) : null))
const nf = computed(
  () => new Intl.NumberFormat(locale.value, { minimumFractionDigits: 2, maximumFractionDigits: 2 }),
)
const previewText = computed(() => {
  const v = preview.value
  if (v === null) return ''
  return `= ${v < 0 ? '-' : ''}¥${nf.value.format(Math.abs(v) / 100)}`
})

function onKey(k) {
  error.value = ''
  amount.value = pressAmountKey(amount.value, k)
}

/** 「=」：把算式换成结果；结果不大于 0 时提示 */
function onEquals() {
  if (!hasOperator(amount.value)) return
  const cents = evalAmountExpr(amount.value)
  if (cents === null || cents <= 0) {
    error.value = t('txn.amountNotPositive')
    return
  }
  amount.value = centsToYuanInput(cents)
}

/** 电脑键盘直接输入：只留数字、小数点、加减号；按「=」计算 */
function onAmountInput(e) {
  const clean = sanitizeAmountExpr(e.target.value)
  if (clean !== e.target.value) e.target.value = clean
  amount.value = clean
  error.value = ''
}
function onAmountKeydown(e) {
  if (e.key === '=') {
    e.preventDefault()
    onEquals()
  }
}
const name = (c) => (locale.value === 'en-US' ? c.nameEn : c.nameZh)

/** 可选的一级分类：不显示已隐藏的，但编辑时原来的分类即使隐藏了也保留 */
const keepIds = computed(() => {
  const tx = props.transaction
  return tx ? [tx.categoryId, tx.parentCategoryId].filter(Boolean) : []
})
const visible = (c) => !c.hidden || keepIds.value.includes(c.id)
const parents = computed(() => trees[type.value].filter(visible))
const selectedParent = computed(() => parents.value.find((c) => c.id === parentId.value) ?? null)
const children = computed(() => (selectedParent.value?.children ?? []).filter(visible))
const categoryId = computed(() => childId.value ?? parentId.value)

async function loadCategories() {
  if (!props.ledgerId) return
  loadingCats.value = true
  try {
    const [expense, income] = await Promise.all([
      api.category.tree(props.ledgerId, 'EXPENSE'),
      api.category.tree(props.ledgerId, 'INCOME'),
    ])
    trees.EXPENSE = expense
    trees.INCOME = income
  } catch (e) {
    error.value = errorText(e)
  } finally {
    loadingCats.value = false
  }
}

/** 根据 categoryId 找到它的一级 / 二级位置 */
function selectCategoryById(id) {
  for (const p of trees[type.value]) {
    if (p.id === id) {
      parentId.value = p.id
      childId.value = null
      return
    }
    const c = p.children.find((x) => x.id === id)
    if (c) {
      parentId.value = p.id
      childId.value = c.id
      return
    }
  }
  parentId.value = null
  childId.value = null
}

function reset() {
  error.value = ''
  busy.value = false
  clientId = newClientId()
  const tx = props.transaction
  if (tx) {
    type.value = tx.type
    amount.value = centsToYuanInput(tx.amount)
    date.value = tx.occurredAt.slice(0, 10)
    note.value = tx.note ?? ''
    selectCategoryById(tx.categoryId)
  } else {
    amount.value = ''
    date.value = props.defaultDate || toDateStr()
    note.value = ''
    // 收支类型和分类沿用上一次，连续记账更顺手；分类不存在了就清空
    selectCategoryById(categoryId.value)
  }
}

watch(
  () => props.open,
  async (open) => {
    if (!open) return
    await loadCategories()
    reset()
    await nextTick()
    if (!touch) {
      amountInput.value?.focus()
      amountInput.value?.select()
    }
  },
)

/** 支出 / 收入切换：选中项文字用支出红 / 收入绿 */
const typeTabColors = computed(() => ({
  tabTextColorActiveSegment: type.value === 'EXPENSE' ? 'var(--sj-expense)' : 'var(--sj-income)',
}))

/** 日期选择只允许 2000~2099 年（和后端校验一致） */
const outOfRange = (ts) => {
  const y = new Date(ts).getFullYear()
  return y < 2000 || y > 2099
}

function switchType(tp) {
  if (type.value === tp) return
  type.value = tp
  parentId.value = null
  childId.value = null
}

function pickParent(c) {
  parentId.value = c.id
  childId.value = null
}

/** 发生时间：保留原来的时刻（编辑）或用现在的时刻（新建），只换日期 */
function occurredAt() {
  const time = isEdit.value ? props.transaction.occurredAt.slice(11, 19) : toTimeStr()
  return `${date.value} ${time}`
}

async function submit(again = false) {
  error.value = ''
  const cents = evalAmountExpr(amount.value)
  if (cents === null) {
    error.value = t('txn.amountInvalid')
    amountInput.value?.focus()
    return
  }
  if (cents <= 0) {
    error.value = t(hasOperator(amount.value) ? 'txn.amountNotPositive' : 'txn.amountInvalid')
    return
  }
  if (cents > MAX_CENTS) {
    error.value = t('txn.amountTooLarge')
    return
  }
  if (!categoryId.value) {
    error.value = t('txn.categoryRequired')
    return
  }
  if (!date.value) return
  const body = {
    type: type.value,
    amount: cents,
    categoryId: categoryId.value,
    occurredAt: occurredAt(),
    note: note.value.trim(),
  }
  busy.value = true
  try {
    let saved
    if (isEdit.value) {
      saved = await api.transaction.update(props.ledgerId, props.transaction.id, body)
    } else {
      saved = await api.transaction.create(props.ledgerId, { ...body, clientId })
      clientId = newClientId()
    }
    emit('saved', saved, { created: !isEdit.value, again })
    if (again) {
      amount.value = ''
      note.value = ''
      await nextTick()
      if (!touch) amountInput.value?.focus()
    }
  } catch (e) {
    error.value = errorText(e)
  } finally {
    busy.value = false
  }
}

async function onDelete() {
  busy.value = true
  error.value = ''
  try {
    await api.transaction.remove(props.ledgerId, props.transaction.id)
    emit('deleted', props.transaction)
  } catch (e) {
    error.value = errorText(e)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <NModal
    :show="open"
    preset="card"
    class="sj-modal"
    transform-origin="center"
    style="width: min(880px, calc(100vw - 24px))"
    :title="isEdit ? t('txn.editTitle') : t('txn.newTitle')"
    :bordered="false"
    :mask-closable="false"
    :auto-focus="false"
    :close-aria-label="t('common.close')"
    @update:show="(v) => !v && emit('close')"
  >
    <form class="body" @submit.prevent="submit(false)">
      <div class="cols">
        <div class="col-left">
          <NTabs
            type="segment"
            class="type-switch"
            :value="type"
            :theme-overrides="typeTabColors"
            :aria-label="t('txn.expense') + '/' + t('txn.income')"
            @update:value="switchType"
          >
            <NTab name="EXPENSE">{{ t('txn.expense') }}</NTab>
            <NTab name="INCOME">{{ t('txn.income') }}</NTab>
          </NTabs>

          <label class="amount" :class="type.toLowerCase()">
            <span class="label">{{ t('txn.amount') }}</span>
            <span class="amount-row">
              <span class="currency num">¥</span>
              <input
                ref="amountInput"
                :value="amount"
                class="num"
                :inputmode="touch ? 'none' : 'decimal'"
                autocomplete="off"
                maxlength="40"
                :placeholder="t('txn.amountPlaceholder')"
                data-testid="amount"
                @input="onAmountInput"
                @keydown="onAmountKeydown"
              />
            </span>
            <span class="preview num" aria-live="polite" data-testid="amount-preview">{{ previewText }}</span>
          </label>

          <AmountKeypad @key="onKey" @equals="onEquals" />
        </div>

        <div class="col-right">
          <fieldset class="field">
            <legend class="label">{{ t('txn.category') }}</legend>
            <NSpin v-if="loadingCats" size="small" class="cats-loading" />
            <p v-else-if="!parents.length" class="sj-muted small">
              {{ t('txn.noCategories') }}
              <RouterLink :to="{ name: 'categories' }">{{ t('txn.manageCategories') }}</RouterLink>
            </p>
            <div v-else :key="type" class="cats">
              <button
                v-for="(c, i) in parents"
                :key="c.id"
                type="button"
                class="cat sj-pressable"
                :aria-pressed="parentId === c.id"
                :style="{ '--c': c.color, '--i': Math.min(i, 12) }"
                @click="pickParent(c)"
              >
                <span class="icon"><CategoryIcon :icon="c.icon" /></span>
                <span class="cat-name">{{ name(c) }}</span>
              </button>
            </div>
            <Transition name="sj-fade-in">
              <div v-if="children.length" :key="parentId" class="subs" role="group" :aria-label="t('txn.subcategory')">
                <NTag round checkable :checked="childId === null" @update:checked="childId = null">
                  {{ t('txn.noSub') }}
                </NTag>
                <NTag
                  v-for="c in children"
                  :key="c.id"
                  round
                  checkable
                  :checked="childId === c.id"
                  @update:checked="childId = c.id"
                >
                  <span class="sub-chip"><CategoryIcon :icon="c.icon" :size="15" />{{ name(c) }}</span>
                </NTag>
              </div>
            </Transition>
          </fieldset>

          <div class="row">
            <label class="field date">
              <span class="label">{{ t('txn.date') }}</span>
              <NDatePicker
                v-model:formatted-value="date"
                type="date"
                value-format="yyyy-MM-dd"
                :is-date-disabled="outOfRange"
                :clearable="false"
                :input-readonly="touch"
                data-testid="date"
              />
            </label>
            <label class="field note">
              <span class="label">{{ t('txn.note') }}</span>
              <NInput v-model:value="note" :maxlength="200" :placeholder="t('txn.notePlaceholder')" clearable />
            </label>
          </div>
        </div>
      </div>

      <NAlert v-if="error" type="error" :show-icon="false" role="alert">{{ error }}</NAlert>

      <div class="foot">
        <NPopconfirm
          v-if="isEdit"
          :positive-text="t('common.delete')"
          :negative-text="t('common.cancel')"
          :positive-button-props="{ type: 'error' }"
          @positive-click="onDelete"
        >
          <template #trigger>
            <NButton type="error" quaternary :disabled="busy">
              <template #icon><Trash2 :size="18" /></template>
              {{ t('common.delete') }}
            </NButton>
          </template>
          {{ t('txn.deleteConfirm') }}
        </NPopconfirm>
        <span class="spacer" />
        <NButton v-if="!isEdit" secondary :disabled="busy" @click="submit(true)">
          {{ t('txn.saveAndNext') }}
        </NButton>
        <NButton type="primary" attr-type="submit" :loading="busy" :disabled="busy">
          {{ t('common.save') }}
        </NButton>
      </div>
    </form>
  </NModal>
</template>

<style lang="less" scoped>
.cols {
  display: grid;
  grid-template-columns: 300px minmax(0, 1fr);
  gap: var(--sj-space-5);
  align-items: start;
}
.col-left,
.col-right {
  display: flex;
  flex-direction: column;
  gap: var(--sj-space-4);
  min-width: 0;
}
@media @screen-dialog {
  .cols {
    grid-template-columns: 1fr;
  }
}
.body {
  display: flex;
  flex-direction: column;
  gap: var(--sj-space-4);
}
.type-switch {
  align-self: flex-start;
  width: auto;
  :deep(.n-tabs-tab) {
    padding: 6px var(--sj-space-5);
  }
}
.label {
  padding: 0;
  font-size: var(--sj-fs-sm);
  font-weight: var(--sj-fw-medium);
  color: var(--sj-muted);
}
.amount {
  display: flex;
  flex-direction: column;
  gap: var(--sj-space-1);
  padding: var(--sj-space-3) var(--sj-space-4);
  border: 2px solid var(--sj-ink);
  border-radius: var(--sj-radius-md);
  background: var(--sj-bg);
  transition: box-shadow var(--sj-dur-base) var(--sj-ease-spring);
  &:focus-within {
    box-shadow: var(--sj-shadow-sticker);
  }
}
.amount-row {
  display: flex;
  align-items: baseline;
  gap: var(--sj-space-2);
}
.currency {
  font-size: 24px;
  font-weight: var(--sj-fw-bold);
}
.preview {
  min-height: 1.4em;
  font-size: var(--sj-fs-sm);
  font-weight: var(--sj-fw-medium);
  color: var(--sj-muted);
  text-align: right;
}
.amount input {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  font-size: var(--sj-fs-amount);
  font-weight: var(--sj-fw-bold);
  line-height: 1.1;
  text-align: right;
}
.amount.expense .currency,
.amount.expense input {
  color: var(--sj-expense);
}
.amount.income .currency,
.amount.income input {
  color: var(--sj-income);
}
.field {
  display: flex;
  flex-direction: column;
  gap: var(--sj-space-2);
  margin: 0;
  padding: 0;
  border: none;
  min-width: 0;
}
.small {
  margin: 0;
  font-size: var(--sj-fs-sm);
}
.cats {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(76px, 1fr));
  gap: var(--sj-space-2);
  max-height: 260px;
  overflow-y: auto;
  padding: 2px;
}
.cat {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  padding: var(--sj-space-2) 4px;
  border: 2px solid transparent;
  border-radius: 14px;
  background: color-mix(in srgb, var(--c) 12%, var(--sj-card));
  cursor: pointer;
  .icon {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    font-size: 24px;
    line-height: 1.2;
    transition: transform var(--sj-dur-base) var(--sj-ease-spring);
  }
  &:hover .icon {
    transform: scale(1.12) rotate(-6deg);
  }
}
/* 打开弹窗、切换收支时，分类格子依次浮现；选中的那个图标「啵」一下 */
.cats > .cat {
  animation: sj-rise-in var(--sj-dur-base) var(--sj-ease-out) backwards;
  animation-delay: calc(var(--i, 0) * var(--sj-stagger));
}
.cat[aria-pressed='true'] .icon {
  animation: sj-pop var(--sj-dur-base) var(--sj-ease-spring);
}
.cat-name {
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--sj-fs-xs);
}
.sub-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
.cat[aria-pressed='true'] {
  border-color: var(--sj-ink);
  background: color-mix(in srgb, var(--c) 28%, var(--sj-card));
  font-weight: var(--sj-fw-medium);
}
.subs {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sj-space-2);
}
/* 二级分类：Naive 的可选标签，未选中时加一圈细边 */
.subs > :deep(.n-tag) {
  animation: sj-rise-in var(--sj-dur-base) var(--sj-ease-out) backwards;
  .tag-delays(12);
}
.tag-delays(@n, @i: 1) when (@i =< @n) {
  &:nth-child(@{i}) {
    animation-delay: calc(@i * var(--sj-stagger));
  }
  .tag-delays(@n, @i + 1);
}
.subs :deep(.n-tag) {
  height: 32px;
  padding: 0 var(--sj-space-3);
  box-shadow: inset 0 0 0 1.5px var(--sj-divider);
  font-size: var(--sj-fs-sm);
  &.n-tag--checked {
    box-shadow: inset 0 0 0 1.5px var(--sj-primary);
    font-weight: var(--sj-fw-medium);
  }
}
.cats-loading {
  align-self: flex-start;
}
.row {
  display: grid;
  grid-template-columns: 180px 1fr;
  gap: var(--sj-space-3);
}
@media @screen-xs {
  .row {
    grid-template-columns: 1fr;
  }
}
.foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sj-space-2);
}
.spacer {
  flex: 1;
}
</style>
