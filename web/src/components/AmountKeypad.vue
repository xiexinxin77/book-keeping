<script setup>
import { useI18n } from 'vue-i18n'
import { Delete } from 'lucide-vue-next'

/**
 * 记账数字键盘（排期 C5）：数字、小数点、加减、退格、清空、等号。
 * 只负责发出按键，算式规则在 @/utils/amountExpr 的 pressAmountKey / evalAmountExpr。
 * 按键用 mousedown.prevent，点键盘时焦点留在金额输入框里，电脑键盘可以接着打字。
 */
const emit = defineEmits(['key', 'equals'])
const { t } = useI18n()

const KEYS = [
  ['7', '8', '9', 'back'],
  ['4', '5', '6', '+'],
  ['1', '2', '3', '-'],
  ['clear', '0', '.', '='],
]

const label = (k) => ({ '-': '−', clear: 'C', '=': '=' })[k] ?? k
const aria = (k) =>
  ({
    back: t('keypad.back'),
    clear: t('keypad.clear'),
    '+': t('keypad.plus'),
    '-': t('keypad.minus'),
    '=': t('keypad.equals'),
    '.': t('keypad.dot'),
  })[k]
const kind = (k) => {
  if (k === '+' || k === '-') return 'op'
  if (k === '=') return 'eq'
  if (k === 'back' || k === 'clear') return 'fn'
  return 'digit'
}

function press(k) {
  if (k === '=') emit('equals')
  else emit('key', k)
}
</script>

<template>
  <div class="keypad" role="group" :aria-label="t('keypad.title')">
    <template v-for="row in KEYS" :key="row.join()">
      <button
        v-for="k in row"
        :key="k"
        type="button"
        class="key num"
        :class="kind(k)"
        :aria-label="aria(k)"
        :data-key="k"
        @mousedown.prevent
        @click="press(k)"
      >
        <Delete v-if="k === 'back'" :size="22" />
        <template v-else>{{ label(k) }}</template>
      </button>
    </template>
  </div>
</template>

<style lang="less" scoped>
.keypad {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: var(--sj-space-2);
}
.key {
  min-height: 48px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 1.5px solid var(--sj-divider);
  border-radius: 14px;
  background: var(--sj-card);
  color: var(--sj-ink);
  font-size: 20px;
  font-weight: var(--sj-fw-bold);
  cursor: pointer;
  user-select: none;
  -webkit-tap-highlight-color: transparent;
  /* 松开带回弹，按下用极短时长（手感更脆） */
  transition:
    transform var(--sj-dur-base) var(--sj-ease-spring),
    background-color var(--sj-dur-fast) var(--sj-ease-standard),
    box-shadow var(--sj-dur-base) var(--sj-ease-spring);
  &:hover {
    background: var(--sj-bg);
  }
  &:active {
    transform: translateY(1px) scale(0.94);
    transition-duration: var(--sj-dur-instant);
  }
  &.op {
    background: var(--sj-soft);
    border-color: transparent;
    color: var(--sj-soft-text);
    font-size: 24px;
  }
  &.fn {
    color: var(--sj-muted);
  }
  /* 等号：强调色贴纸小按钮，和「记一笔」同一套视觉 */
  &.eq {
    border: var(--sj-sticker-border);
    background: var(--sj-accent);
    color: var(--sj-on-accent);
    box-shadow: 2px 2px 0 var(--sj-ink);
    font-size: 24px;
    &:active {
      transform: translate(2px, 2px);
      box-shadow: none;
    }
    &:hover {
      background: var(--sj-accent);
    }
  }
}
</style>
