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
import { findTheme } from '@/theme'
import { NAlert, NButton, NInput } from 'naive-ui'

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

/** 手机号、验证码只能输入数字 */
const onlyDigits = (v) => /^\d*$/.test(v)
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
        <NInput
          v-model:value="phone"
          class="num"
          size="large"
          :maxlength="11"
          :allow-input="onlyDigits"
          :input-props="{ type: 'tel', inputmode: 'numeric', autocomplete: 'tel' }"
          :placeholder="t('login.phonePlaceholder')"
        />
      </label>

      <label class="field">
        <span>{{ t('login.code') }}</span>
        <div class="code-row">
          <NInput
            v-model:value="code"
            class="num"
            size="large"
            :maxlength="6"
            :allow-input="onlyDigits"
            :input-props="{ inputmode: 'numeric', autocomplete: 'one-time-code' }"
            :placeholder="t('login.codePlaceholder')"
          />
          <NButton
            size="large"
            secondary
            class="code-btn"
            :loading="sending"
            :disabled="sending || countdown > 0"
            @click="sendCode"
          >
            {{ countdown > 0 ? t('login.resendIn', { s: countdown }) : t('login.getCode') }}
          </NButton>
        </div>
      </label>

      <NAlert v-if="error" type="error" :show-icon="false" role="alert">{{ error }}</NAlert>
      <NAlert v-else-if="info" type="success" :show-icon="false">{{ info }}</NAlert>

      <button type="submit" class="sj-btn-sticker submit" :disabled="submitting">{{ t('login.submit') }}</button>
      <NAlert type="info" :show-icon="false" class="dev-hint">{{ t('login.devHint') }}</NAlert>
    </form>
  </main>
</template>

<style lang="less" scoped>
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
  &.bunny {
    width: 96px;
    height: 96px;
    margin: 0 auto;
  }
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
  h2 {
    margin: 0;
    font-size: var(--sj-fs-lg);
  }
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
}
.submit {
  width: 100%;
  margin-top: var(--sj-space-2);
  font-size: var(--sj-fs-md);
}
.dev-hint {
  font-size: var(--sj-fs-xs);
}
</style>
