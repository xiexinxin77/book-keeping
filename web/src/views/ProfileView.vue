<script setup>
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { SUPPORTED_LANGUAGES, THEMES } from '@sugarjar/shared'
import { api } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { usePrefsStore } from '@/stores/prefs'
import { useErrorText } from '@/composables/useErrorText'
import { useToast } from '@/composables/useToast'
import PageHeader from '@/components/PageHeader.vue'

const { t } = useI18n()
const auth = useAuthStore()
const prefs = usePrefsStore()
const errorText = useErrorText()
const toast = useToast()

const modes = ['light', 'dark', 'system']
const nickname = ref('')
const savingName = ref(false)
const error = ref('')

const initial = computed(() => (auth.user?.nickname ?? '').trim().slice(0, 1) || '🍇')
const nameValid = computed(() => {
  const n = nickname.value.trim()
  return n.length >= 1 && n.length <= 20
})
const nameChanged = computed(() => nickname.value.trim() !== (auth.user?.nickname ?? ''))

async function load() {
  error.value = ''
  try {
    const me = await auth.fetchMe()
    nickname.value = me.nickname
    // 以服务器上保存的偏好为准（换浏览器登录后也能恢复）
    prefs.setAll({ language: me.language, colorMode: me.colorMode, theme: me.theme })
  } catch (e) {
    error.value = errorText(e)
  }
}

async function saveNickname() {
  error.value = ''
  if (!nameValid.value) {
    error.value = t('profile.nicknameInvalid')
    return
  }
  savingName.value = true
  try {
    auth.user = await api.user.update({ nickname: nickname.value.trim() })
    nickname.value = auth.user.nickname
    toast.show(t('profile.saved'))
  } catch (e) {
    error.value = errorText(e)
  } finally {
    savingName.value = false
  }
}

/** 偏好本地立即生效，同时保存到账号 */
async function savePref(patch) {
  prefs.setAll(patch)
  try {
    auth.user = await api.user.update(patch)
    toast.show(t('profile.saved'))
  } catch (e) {
    toast.show(errorText(e))
  }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <PageHeader :title="t('profile.title')" />

    <section class="sj-card me">
      <span class="avatar" aria-hidden="true">{{ initial }}</span>
      <form class="name-form" @submit.prevent="saveNickname">
        <label class="field">
          <span class="label">{{ t('profile.nickname') }}</span>
          <div class="name-row">
            <input
              v-model="nickname"
              class="sj-input"
              maxlength="20"
              autocomplete="nickname"
              :placeholder="t('profile.nicknamePlaceholder')"
            />
            <button type="submit" class="sj-btn-primary" :disabled="savingName || !nameChanged">
              {{ savingName ? t('common.saving') : t('common.save') }}
            </button>
          </div>
        </label>
        <p class="sj-muted small">
          {{ t('profile.phone') }} <span class="num">{{ auth.user?.phone }}</span> · {{ t('profile.avatarLater') }}
        </p>
        <p v-if="error" class="sj-error" role="alert">{{ error }}</p>
      </form>
    </section>

    <section class="sj-card prefs">
      <h2>{{ t('profile.preferences') }}</h2>
      <p class="sj-muted small">{{ t('profile.preferencesHint') }}</p>

      <div class="pref">
        <span class="pref-label">{{ t('prefs.language') }}</span>
        <div class="sj-segmented" role="group" :aria-label="t('prefs.language')">
          <button
            v-for="l in SUPPORTED_LANGUAGES"
            :key="l.value"
            type="button"
            :aria-pressed="prefs.language === l.value"
            @click="savePref({ language: l.value })"
          >
            {{ l.label }}
          </button>
        </div>
      </div>

      <div class="pref">
        <span class="pref-label">{{ t('prefs.colorMode') }}</span>
        <div class="sj-segmented" role="group" :aria-label="t('prefs.colorMode')">
          <button
            v-for="m in modes"
            :key="m"
            type="button"
            :aria-pressed="prefs.colorMode === m"
            @click="savePref({ colorMode: m })"
          >
            {{ t(`prefs.${m}`) }}
          </button>
        </div>
      </div>

      <div class="pref">
        <span class="pref-label">{{ t('prefs.theme') }}</span>
        <div class="themes" role="group" :aria-label="t('prefs.theme')">
          <button
            v-for="th in THEMES"
            :key="th.name"
            type="button"
            class="theme"
            :aria-pressed="prefs.theme === th.name"
            @click="savePref({ theme: th.name })"
          >
            <span class="swatch" :style="{ background: th.swatch[prefs.resolvedMode].bg }" aria-hidden="true">
              <span :style="{ background: th.swatch[prefs.resolvedMode].accent }" class="lemon" />
              <span :style="{ background: th.swatch[prefs.resolvedMode].primary }" class="bar" />
            </span>
            <span class="theme-name">{{ t(th.labelKey) }}</span>
            <span v-if="th.darkLabelKey" class="theme-sub">{{ t('profile.darkName', { name: t(th.darkLabelKey) }) }}</span>
          </button>
        </div>
      </div>
    </section>

    <div v-if="toast.message.value" class="sj-toast" role="status">{{ toast.message.value }}</div>
  </div>
</template>

<style scoped>
.page {
  max-width: 720px;
  margin: 0 auto;
  padding: var(--sj-space-4) var(--sj-space-4) 96px;
  display: flex;
  flex-direction: column;
  gap: var(--sj-space-4);
}
.me {
  display: flex;
  align-items: flex-start;
  gap: var(--sj-space-4);
}
.avatar {
  width: 64px;
  height: 64px;
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: var(--sj-sticker-border);
  border-radius: 22px;
  background: var(--sj-avatar-bg);
  color: var(--sj-on-avatar);
  font-size: 26px;
  font-weight: 800;
  box-shadow: var(--sj-shadow-sticker);
}
.name-form {
  flex: 1;
  min-width: 0;
}
.field {
  display: flex;
  flex-direction: column;
  gap: var(--sj-space-2);
}
.label,
.pref-label {
  font-size: var(--sj-fs-sm);
  font-weight: var(--sj-fw-medium);
  color: var(--sj-muted);
}
.name-row {
  display: flex;
  gap: var(--sj-space-2);
}
.name-row .sj-btn-primary {
  flex: none;
  min-height: 48px;
}
.small {
  margin: var(--sj-space-2) 0 0;
  font-size: var(--sj-fs-xs);
}
h2 {
  margin: 0;
  font-size: var(--sj-fs-md);
}
.pref {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--sj-space-2);
  padding: var(--sj-space-3) 0;
  border-top: var(--sj-line);
}
.prefs .small {
  margin-bottom: var(--sj-space-3);
}
.themes {
  display: flex;
  gap: var(--sj-space-3);
}
.theme {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  border: none;
  background: transparent;
  font-size: var(--sj-fs-xs);
  font-weight: var(--sj-fw-bold);
  cursor: pointer;
}
.swatch {
  position: relative;
  width: 76px;
  height: 56px;
  border: 2.5px solid var(--sj-divider);
  border-radius: 16px;
  overflow: hidden;
}
.theme[aria-pressed='true'] .swatch {
  border-color: var(--sj-ink);
  box-shadow: 0 0 0 2px var(--sj-card), 0 0 0 4px var(--sj-focus);
}
.theme-name {
  line-height: 1.2;
}
.theme-sub {
  margin-top: -4px;
  color: var(--sj-muted);
  font-size: 11px;
  font-weight: var(--sj-fw-medium);
}
.swatch .lemon {
  position: absolute;
  left: 7px;
  top: 7px;
  width: 28px;
  height: 18px;
  border-radius: 6px;
}
.swatch .bar {
  position: absolute;
  left: 7px;
  right: 7px;
  bottom: 7px;
  height: 12px;
  border-radius: 5px;
}
</style>
