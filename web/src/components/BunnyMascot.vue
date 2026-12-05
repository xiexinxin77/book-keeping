<script setup>
import { computed } from 'vue'
import { usePrefsStore } from '@/stores/prefs'

/**
 * 草莓牛奶皮肤的吉祥物：小兔子（原型 project/sweet/Home）。
 * mood：happy 本月有结余在笑 / worried 超支了有点担心。夜樱（深色）下眯眼笑。
 */
const props = defineProps({
  mood: { type: String, default: 'happy' },
  size: { type: Number, default: 96 },
  /** 读屏文字；不传则当作装饰图片 */
  label: { type: String, default: '' },
})
const prefs = usePrefsStore()
const sleepy = computed(() => props.mood === 'happy' && prefs.resolvedMode === 'dark')
</script>

<template>
  <svg
    class="bunny"
    :width="size"
    :height="size"
    viewBox="0 0 100 100"
    :role="label ? 'img' : undefined"
    :aria-label="label || undefined"
    :aria-hidden="label ? undefined : 'true'"
  >
    <g class="ear left" transform="rotate(-12 36 34)">
      <ellipse cx="36" cy="26" rx="9" ry="22" fill="#FFFFFF" stroke="#3B2230" stroke-width="3" />
      <ellipse cx="36" cy="28" rx="4" ry="14" fill="#FF8FAB" />
    </g>
    <g class="ear right" :transform="mood === 'worried' ? 'rotate(34 64 44)' : 'rotate(12 64 34)'">
      <ellipse cx="64" cy="26" rx="9" ry="22" fill="#FFFFFF" stroke="#3B2230" stroke-width="3" />
      <ellipse cx="64" cy="28" rx="4" ry="14" fill="#FF8FAB" />
    </g>
    <ellipse cx="50" cy="66" rx="32" ry="25" fill="#FFFFFF" stroke="#3B2230" stroke-width="3" />
    <template v-if="sleepy">
      <path
        d="M36 64c2-3 6-3 8 0M56 64c2-3 6-3 8 0"
        fill="none"
        stroke="#3B2230"
        stroke-width="2.6"
        stroke-linecap="round"
      />
    </template>
    <template v-else>
      <circle cx="40" cy="63" r="3.4" fill="#3B2230" />
      <circle cx="60" cy="63" r="3.4" fill="#3B2230" />
    </template>
    <template v-if="mood === 'worried'">
      <path d="M35 56l8 2M65 56l-8 2" stroke="#3B2230" stroke-width="2.2" stroke-linecap="round" />
      <path d="M47 69h6l-3 3z" fill="#C93463" />
      <path d="M45 78c3-3 7-3 10 0" fill="none" stroke="#3B2230" stroke-width="2.4" stroke-linecap="round" />
      <path d="M71 56c2 3 2 5 0 6-2-1-2-3 0-6z" fill="#8EC5FF" stroke="#3B2230" stroke-width="1.2" />
    </template>
    <template v-else>
      <path d="M47 69h6l-3 3z" fill="#C93463" />
      <path d="M44 75c2 3 4 3 6 0 2 3 4 3 6 0" fill="none" stroke="#3B2230" stroke-width="2.4" stroke-linecap="round" />
    </template>
    <ellipse cx="31" cy="72" rx="5" ry="3" fill="#FFB3C6" />
    <ellipse cx="69" cy="72" rx="5" ry="3" fill="#FFB3C6" />
  </svg>
</template>

<style lang="less" scoped>
.bunny {
  flex: none;
  display: block;
}
.ear.right {
  transition: transform var(--sj-dur-slow) var(--sj-ease-spring);
}
</style>
