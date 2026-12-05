<script setup>
import { computed, onBeforeUnmount, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { api } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { useErrorText } from '@/composables/useErrorText'
import PrefsBar from '@/components/PrefsBar.vue'
import BunnyMascot from '@/components/BunnyMascot.vue'
import { usePrefsStore } from '@/stores/prefs'
import { findTheme } from '@sugarjar/shared'

const { t } = useI18n()
const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const errorText = useErrorText()

const phone = ref('')
const code = ref('')
const countdown = ref(0)
const sending = ref(false)
const submitting = ref(false)
const error = ref('')
const info = ref('')
let timer

const phoneValid = computed(() => /^1\d{10}$/.test(phone.value))
const codeValid = computed(() => /^\d{6}$/.test(code.value))

function startCountdown(seconds) {
  countdown.value = seconds
  clearInterval(timer)
  timer = window.setInterval(() => {
    countdown.value -= 1
    if (countdown.value <= 0) clearInterval(timer)
  }, 1000)
}

async function sendCode() {
  error.value = ''
  if (!phoneValid.value) {
    error.value = t('login.phoneInvalid')
    return
  }
  sending.value = true
  try {
    const res = await api.auth.sendSmsCode(phone.value)
    info.value = t('login.codeSent')
    startCountdown(res.resendAfter)
  } catch (e) {
    error.value = errorText(e)
  } finally {
    sending.value = false
  }
}

async function submit() {
  error.value = ''
  if (!phoneValid.value) return (error.value = t('login.phoneInvalid'))
  if (!codeValid.value) return (error.value = t('login.codeInvalid'))
  submitting.value = true
  try {
    await auth.login(phone.value, code.value)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    router.replace(redirect)
  } catch (e) {
    error.value = errorText(e)
  } finally {
    submitting.value = false
  }
}

onBeforeUnmount(() => clearInterval(timer))

const prefs = usePrefsStore()
const hasBunny = computed(() => findTheme(prefs.theme).mascot === 'bunny')
</script>

<template>
  <main class="login">
    <header class="top">
      <PrefsBar />
    </header>

    <section class="hero">
      <BunnyMascot v-if="hasBunny" class="logo bunny" :size="96" />
      <img v-else class="logo" src="/favicon.svg" alt="" />
      <h1>{{ t('app.name') }}</h1>
      <p class="sj-muted">{{ t('app.slogan') }}</p>
    </section>

    <form class="sj-card form" @submit.prevent="submit">
      <h2>{{ t('login.title') }}</h2>
      <p class="sj-muted sub">{{ t('login.subtitle') }}</p>

      <label class="field">
        <span>{{ t('login.phone') }}</span>
        <input
          v-model.trim="phone"
          class="sj-input num"
          type="tel"
          inputmode="numeric"
          maxlength="11"
          autocomplete="tel"
          :placeholder="t('login.phonePlaceholder')"
        />
      </label>

      <label class="field">
        <span>{{ t('login.code') }}</span>
        <div class="code-row">
          <input
            v-model.trim="code"
            class="sj-input num"
            type="text"
            inputmode="numeric"
            maxlength="6"
            autocomplete="one-time-code"
            :placeholder="t('login.codePlaceholder')"
          />
          <button type="button" class="sj-btn-ghost code-btn" :disabled="sending || countdown > 0" @click="sendCode">
            {{ countdown > 0 ? t('login.resendIn', { s: countdown }) : t('login.getCode') }}
          </button>
        </div>
      </label>

      <p v-if="error" class="sj-error" role="alert">{{ error }}</p>
      <p v-else-if="info" class="ok">{{ info }}</p>

      <button type="submit" class="sj-btn-sticker submit" :disabled="submitting">{{ t('login.submit') }}</button>
      <p class="dev-hint">{{ t('login.devHint') }}</p>
    </form>
  </main>
</template>

<style scoped>
.login {
  min-height: 100vh;
  max-width: 420px;
  margin: 0 auto;
  padding: var(--sj-space-4);
  display: flex;
  flex-direction: column;
  gap: var(--sj-space-6);
}
.top {
  display: flex;
  justify-content: flex-end;
}
.hero {
  text-align: center;
  margin-top: var(--sj-space-6);
}
.logo {
  width: 72px;
  height: 72px;
}
.logo.bunny {
  width: 96px;
  height: 96px;
  margin: 0 auto;
}
.hero h1 {
  margin: var(--sj-space-2) 0 0;
  font-size: var(--sj-fs-xl);
  font-weight: var(--sj-fw-bold);
}
.hero p {
  margin: var(--sj-space-1) 0 0;
}
.form {
  display: flex;
  flex-direction: column;
  gap: var(--sj-space-4);
}
.form h2 {
  margin: 0;
  font-size: var(--sj-fs-lg);
}
.sub {
  margin: calc(-1 * var(--sj-space-3)) 0 0;
  font-size: var(--sj-fs-sm);
}
.field {
  display: flex;
  flex-direction: column;
  gap: var(--sj-space-2);
  font-size: var(--sj-fs-sm);
  font-weight: var(--sj-fw-medium);
}
.code-row {
  display: flex;
  gap: var(--sj-space-2);
}
.code-btn {
  flex-shrink: 0;
  min-width: 112px;
  height: 48px;
  color: var(--sj-primary-text);
  font-weight: var(--sj-fw-medium);
}
.code-btn:disabled {
  color: var(--sj-muted);
  cursor: not-allowed;
}
.submit {
  width: 100%;
  margin-top: var(--sj-space-2);
  font-size: var(--sj-fs-md);
}
.ok {
  margin: 0;
  color: var(--sj-income);
  font-size: var(--sj-fs-sm);
}
.dev-hint {
  margin: 0;
  padding: var(--sj-space-2) var(--sj-space-3);
  border-radius: var(--sj-radius-sm);
  background: var(--sj-soft);
  color: var(--sj-soft-text);
  font-size: var(--sj-fs-xs);
}
</style>
