<script setup>
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { NButton, NPopover } from 'naive-ui'
import { SUPPORTED_LANGUAGES } from '@/i18n'
import { usePrefsStore } from '@/stores/prefs'
import AppearancePanel from './AppearancePanel.vue'
import { ChevronDown, Globe } from 'lucide-vue-next'

/** 没登录时（登录页）用的小按钮：地球图标 + 当前语言，点开是外观与语言面板 */
const { t } = useI18n()
const prefs = usePrefsStore()
const open = ref(false)
const langLabel = () => SUPPORTED_LANGUAGES.find((l) => l.value === prefs.language)?.label
</script>

<template>
  <NPopover
    v-model:show="open"
    trigger="click"
    placement="bottom-end"
    :show-arrow="false"
    style="width: min(320px, calc(100vw - 24px))"
  >
    <template #trigger>
      <NButton
        quaternary
        class="trigger"
        :class="{ active: open }"
        :aria-label="t('nav.appearance')"
        aria-haspopup="true"
        :aria-expanded="open"
      >
        <template #icon><Globe :size="18" /></template>
        {{ langLabel() }}
        <ChevronDown class="caret" :size="16" />
      </NButton>
    </template>
    <div role="dialog" :aria-label="t('nav.appearance')">
      <AppearancePanel />
    </div>
  </NPopover>
</template>

<style lang="less" scoped>
.trigger {
  color: var(--sj-muted);
  &.active {
    background: var(--sj-soft);
    color: var(--sj-soft-text);
  }
}
.caret {
  margin-left: 4px;
}
</style>
