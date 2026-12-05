<script setup>
import { useI18n } from 'vue-i18n'
import { NTab, NTabs } from 'naive-ui'
import { SUPPORTED_LANGUAGES } from '@/i18n'
import { THEMES } from '@/theme'
import { api } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { usePrefsStore } from '@/stores/prefs'

/** 外观与语言：皮肤（手写的色块卡片）、深浅色和语言（Naive 分段选择）。放在头像菜单和登录页的小菜单里，本地立即生效，登录了就同步到账号 */
const { t } = useI18n()
const prefs = usePrefsStore()
const auth = useAuthStore()
const modes = ['light', 'dark', 'system']

function set(patch) {
  prefs.setAll(patch)
  if (!auth.isLoggedIn) return
  api.user
    .update(patch)
    .then((u) => (auth.user = u))
    .catch(() => {}) // 同步失败不影响本地使用
}
</script>

<template>
  <div class="appearance">
    <div class="row">
      <span class="label">{{ t('prefs.theme') }}</span>
      <div class="themes" role="group" :aria-label="t('prefs.theme')">
        <button
          v-for="th in THEMES"
          :key="th.name"
          type="button"
          class="theme sj-pressable"
          :aria-pressed="prefs.theme === th.name"
          @click="set({ theme: th.name })"
        >
          <span class="dot" :style="{ background: th.swatch[prefs.resolvedMode].bg }" aria-hidden="true">
            <span :style="{ background: th.swatch[prefs.resolvedMode].accent }" />
            <span :style="{ background: th.swatch[prefs.resolvedMode].primary }" />
          </span>
          <span class="theme-name">
            {{ t(th.labelKey) }}
            <small v-if="th.darkLabelKey && prefs.resolvedMode === 'dark'">· {{ t(th.darkLabelKey) }}</small>
          </span>
        </button>
      </div>
    </div>
    <div class="row">
      <span class="label">{{ t('prefs.colorMode') }}</span>
      <NTabs
        type="segment"
        size="small"
        :value="prefs.colorMode"
        :aria-label="t('prefs.colorMode')"
        @update:value="(m) => set({ colorMode: m })"
      >
        <NTab v-for="m in modes" :key="m" :name="m">{{ t(`prefs.${m}`) }}</NTab>
      </NTabs>
    </div>
    <div class="row">
      <span class="label">{{ t('prefs.language') }}</span>
      <NTabs
        type="segment"
        size="small"
        :value="prefs.language"
        :aria-label="t('prefs.language')"
        @update:value="(l) => set({ language: l })"
      >
        <NTab v-for="l in SUPPORTED_LANGUAGES" :key="l.value" :name="l.value">{{ l.label }}</NTab>
      </NTabs>
    </div>
  </div>
</template>

<style lang="less" scoped>
.appearance {
  display: flex;
  flex-direction: column;
  gap: var(--sj-space-3);
}
.row {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.label {
  font-size: var(--sj-fs-xs);
  font-weight: var(--sj-fw-medium);
  color: var(--sj-muted);
}
.themes {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--sj-space-2);
}
.theme {
  display: flex;
  align-items: center;
  gap: var(--sj-space-2);
  min-height: 44px;
  padding: 6px 10px 6px 6px;
  border: 1.5px solid var(--sj-divider);
  border-radius: var(--sj-radius-md);
  background: transparent;
  font-size: var(--sj-fs-sm);
  text-align: left;
  cursor: pointer;
  &[aria-pressed='true'] {
    border-color: var(--sj-focus);
    background: var(--sj-soft);
    color: var(--sj-ink);
    font-weight: var(--sj-fw-bold);
  }
}
.dot {
  position: relative;
  width: 30px;
  height: 30px;
  flex: none;
  border-radius: 10px;
  box-shadow: inset 0 0 0 1.5px var(--sj-divider);
  overflow: hidden;
  span {
    position: absolute;
    left: 5px;
    width: 14px;
    height: 7px;
    border-radius: 3px;
    &:first-child {
      top: 6px;
    }
    &:last-child {
      bottom: 6px;
      width: 20px;
    }
  }
}
.theme-name {
  line-height: 1.2;
  small {
    font-weight: var(--sj-fw-regular);
    color: var(--sj-muted);
  }
}
</style>
