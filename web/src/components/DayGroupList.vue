<script setup>
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useFormat } from '@/composables/useFormat'
import CategoryIcon from './CategoryIcon.vue'

/**
 * 按天分组的流水列表（首页、账单明细共用）：日期 + 当日小计，下面是当天的账目，点一笔可以修改。
 * 动效：第一次出现时一条条依次浮现；之后新增 / 删除一笔有进出场，其余条目平滑补位（motion.less 的 sj-list）。
 * 整个列表换掉（翻月、换筛选）时，由父组件改 key 让它重新挂载，从头再依次浮现一遍。
 */
const props = defineProps({
  /** @type {import('vue').PropType<import('@/api/types').DayGroup[]>} */
  days: { type: Array, required: true },
  readonly: { type: Boolean, default: false },
})
const emit = defineEmits(['edit'])
const { t } = useI18n()
const { money, dayLabel, catName, parentName } = useFormat()
const time = (tx) => tx.occurredAt.slice(11, 16)

/** 依次浮现的序号：跨天累计，封顶 12（后面的一起出来，不让人等） */
const MAX_STAGGER = 12
const offsets = computed(() => {
  let n = 0
  return props.days.map((d) => {
    const start = n
    n += d.items.length + 1
    return start
  })
})
const order = (dayIndex, itemIndex = -1) => Math.min(offsets.value[dayIndex] + itemIndex + 1, MAX_STAGGER)
</script>

<template>
  <TransitionGroup tag="div" name="sj-day" class="days" appear>
    <div v-for="(day, di) in days" :key="day.date" class="day" :style="{ '--i': order(di) }">
      <div class="day-head">
        <span>{{ dayLabel(day.date) }}</span>
        <span class="sj-muted num small">
          <template v-if="day.expense">{{ t('home.dayExpense', { v: money(day.expense) }) }}</template>
          <template v-if="day.income && day.expense"> · </template>
          <template v-if="day.income">{{ t('home.dayIncome', { v: money(day.income) }) }}</template>
        </span>
      </div>
      <TransitionGroup tag="ul" name="sj-list" appear>
        <li v-for="(tx, ti) in day.items" :key="tx.id" :style="{ '--i': order(di, ti) }">
          <button
            type="button"
            class="tx sj-press-row"
            :title="t('home.edit')"
            :disabled="readonly"
            :data-txn-id="tx.id"
            @click="emit('edit', tx)"
          >
            <span class="tx-icon" :style="{ '--c': tx.categoryColor }" aria-hidden="true">
              <CategoryIcon :icon="tx.categoryIcon" />
            </span>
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
      </TransitionGroup>
    </div>
  </TransitionGroup>
</template>

<style lang="less" scoped>
/* 整天的块只淡入淡出（里面的条目自己会升起，避免叠加两层位移）；离场时脱离文档流，后面的天平滑补位 */
.sj-day-enter-active {
  transition: opacity var(--sj-dur-base) var(--sj-ease-out);
  transition-delay: calc(var(--i, 0) * var(--sj-stagger));
}
.sj-day-leave-active {
  position: absolute;
  left: 0;
  right: 0;
  transition: opacity var(--sj-dur-fast) var(--sj-ease-in);
}
.sj-day-enter-from,
.sj-day-leave-to {
  opacity: 0;
}
.sj-day-move {
  transition: transform var(--sj-dur-base) var(--sj-ease-out);
}
.days,
ul {
  position: relative; /* 离场的条目脱离文档流后，相对这里定位 */
}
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
    .tx-icon {
      transform: scale(1.08) rotate(-4deg);
    }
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
  transition: transform var(--sj-dur-base) var(--sj-ease-spring);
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
