<script setup>
import { useI18n } from 'vue-i18n'
import { useFormat } from '@/composables/useFormat'

/** 按天分组的流水列表（首页、账单明细共用）：日期 + 当日小计，下面是当天的账目，点一笔可以修改。 */
defineProps({
  /** @type {import('vue').PropType<import('@/api/types').DayGroup[]>} */
  days: { type: Array, required: true },
  readonly: { type: Boolean, default: false },
})
const emit = defineEmits(['edit'])
const { t } = useI18n()
const { money, dayLabel, catName, parentName } = useFormat()
const time = (tx) => tx.occurredAt.slice(11, 16)
</script>

<template>
  <div v-for="day in days" :key="day.date" class="day">
    <div class="day-head">
      <span>{{ dayLabel(day.date) }}</span>
      <span class="sj-muted num small">
        <template v-if="day.expense">{{ t('home.dayExpense', { v: money(day.expense) }) }}</template>
        <template v-if="day.income && day.expense"> · </template>
        <template v-if="day.income">{{ t('home.dayIncome', { v: money(day.income) }) }}</template>
      </span>
    </div>
    <ul>
      <li v-for="tx in day.items" :key="tx.id">
        <button
          type="button"
          class="tx"
          :title="t('home.edit')"
          :disabled="readonly"
          :data-txn-id="tx.id"
          @click="emit('edit', tx)"
        >
          <span class="tx-icon" :style="{ '--c': tx.categoryColor }" aria-hidden="true">{{ tx.categoryIcon }}</span>
          <span class="tx-main">
            <span class="tx-cat">
              <template v-if="parentName(tx)">{{ parentName(tx) }} · </template>{{ catName(tx) }}
            </span>
            <span class="tx-sub sj-muted">
              <span class="num">{{ time(tx) }}</span>
              <template v-if="tx.note"> · {{ tx.note }}</template>
            </span>
          </span>
          <span class="tx-amount num" :class="tx.type === 'INCOME' ? 'income' : 'expense'">
            {{ tx.type === 'INCOME' ? '+' : '-' }}{{ money(tx.amount) }}
          </span>
        </button>
      </li>
    </ul>
  </div>
</template>

<style lang="less" scoped>
ul {
  list-style: none;
  margin: 0;
  padding: 0;
}
.small {
  font-size: var(--sj-fs-sm);
}
.day + .day {
  margin-top: var(--sj-space-4);
}
.day-head {
  display: flex;
  justify-content: space-between;
  gap: var(--sj-space-2);
  padding: var(--sj-space-2) 0;
  border-bottom: var(--sj-line);
  font-size: var(--sj-fs-sm);
  font-weight: var(--sj-fw-medium);
}
.tx {
  width: 100%;
  display: flex;
  align-items: center;
  gap: var(--sj-space-3);
  padding: var(--sj-space-2) var(--sj-space-1);
  border: none;
  border-radius: var(--sj-radius-sm);
  background: transparent;
  text-align: left;
  cursor: pointer;
  &:hover:not(:disabled) {
    background: var(--sj-soft);
  }
  &:disabled {
    cursor: default;
  }
}
.tx-icon {
  width: 40px;
  height: 40px;
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 14px;
  font-size: 20px;
  background: color-mix(in srgb, var(--c) 18%, var(--sj-card));
}
.tx-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.tx-cat {
  font-weight: var(--sj-fw-medium);
}
.tx-sub {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--sj-fs-xs);
}
.tx-amount {
  flex: none;
  font-weight: var(--sj-fw-bold);
}
.expense {
  color: var(--sj-expense);
}
.income {
  color: var(--sj-income);
}
</style>
