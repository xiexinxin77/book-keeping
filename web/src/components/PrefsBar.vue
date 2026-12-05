<script setup>
import { useI18n } from 'vue-i18n'
import { SUPPORTED_LANGUAGES } from '@sugarjar/shared'
import { usePrefsStore } from '@/stores/prefs'
import { useAuthStore } from '@/stores/auth'
import { api } from '@/api/http'

const { t } = useI18n()
const prefs = usePrefsStore()
const auth = useAuthStore()
const modes = ['light', 'dark', 'system']

/** 本地立即生效；已登录则同步到服务器（失败不影响使用） */
function sync() {
  if (!auth.isLoggedIn) return
  api.user.update({ language: prefs.language, colorMode: prefs.colorMode, theme: prefs.theme }).catch(() => {})
}
function setLanguage(v) {
  prefs.language = v
  sync()
}
function setMode(m) {
  prefs.colorMode = m
  sync()
}
</script>

<template>
  <div class="prefs">
    <div class="sj-segmented" role="group" :aria-label="t('prefs.language')">
      <button
        v-for="l in SUPPORTED_LANGUAGES"
        :key="l.value"
        type="button"
        :aria-pressed="prefs.language === l.value"
        @click="setLanguage(l.value)"
      >
        {{ l.label }}
      </button>
    </div>
    <div class="sj-segmented" role="group" :aria-label="t('prefs.colorMode')">
      <button v-for="m in modes" :key="m" type="button" :aria-pressed="prefs.colorMode === m" @click="setMode(m)">
        {{ t(`prefs.${m}`) }}
      </button>
    </div>
  </div>
</template>

<style scoped>
.prefs {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sj-space-2);
}
</style>
