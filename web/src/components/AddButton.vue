<script setup>
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { findTheme } from '@/theme'
import { usePrefsStore } from '@/stores/prefs'
import { Plus } from 'lucide-vue-next'

/** 「记一笔」贴纸大按钮。草莓牛奶皮肤下头顶长出一对兔耳朵。 */
defineProps({
  disabled: { type: Boolean, default: false },
  iconSize: { type: Number, default: 22 },
})
defineEmits(['click'])

const { t } = useI18n()
const prefs = usePrefsStore()
const bunny = computed(() => findTheme(prefs.theme).mascot === 'bunny')
</script>

<template>
  <button
    class="sj-btn-sticker sj-add"
    :class="{ eared: bunny }"
    type="button"
    :disabled="disabled"
    @click="$emit('click')"
  >
    <svg v-if="bunny" class="ears" width="64" height="26" viewBox="0 0 64 26" aria-hidden="true">
      <g transform="rotate(-16 20 26)">
        <ellipse cx="20" cy="20" rx="8" ry="17" class="ear" />
        <ellipse cx="20" cy="21" rx="3.2" ry="10" class="inner" />
      </g>
      <g transform="rotate(16 44 26)">
        <ellipse cx="44" cy="20" rx="8" ry="17" class="ear" />
        <ellipse cx="44" cy="21" rx="3.2" ry="10" class="inner" />
      </g>
    </svg>
    <Plus :size="iconSize" />{{ t('txn.add') }}
  </button>
</template>

<style lang="less" scoped>
.sj-add {
  position: relative;
  &.eared {
    margin-top: 22px;
  }
}
.ears {
  position: absolute;
  left: 50%;
  bottom: calc(100% + 2.5px);
  /* 落在描边外沿，看起来像耳朵插在按钮后面 */
  transform: translateX(-50%);
  overflow: hidden;
  pointer-events: none;
}
.ear {
  fill: var(--sj-accent);
  stroke: var(--sj-sticker-ink);
  stroke-width: 2.5;
}
.inner {
  fill: #ffe1e9;
}
.sj-add:hover:not(:disabled) .ears {
  animation: wiggle calc(var(--sj-dur-slow) + var(--sj-dur-base)) var(--sj-ease-standard);
}
@keyframes wiggle {
  30% {
    transform: translateX(-50%) rotate(-6deg);
  }
  70% {
    transform: translateX(-50%) rotate(5deg);
  }
}
@media @reduced-motion {
  .sj-add:hover:not(:disabled) .ears {
    animation: none;
  }
}
</style>
