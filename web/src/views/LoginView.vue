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

/** @type {import('vue').Ref<'password' | 'register' | 'sms'>} */
const mode = ref('password')
const phone = ref('')
const password = ref('')
const confirmPassword = ref('')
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
const passwordValid = computed(() => password.value.length >= 6 && password.value.length <= 32)
const codeValid = computed(() => /^\d{6}$/.test(code.value))

const heading = computed(() => (mode.value === 'register' ? t('login.registerTitle') : t('login.title')))
const subtitle = computed(() => {
  if (mode.value === 'register') return t('login.registerSubtitle')
  if (mode.value === 'sms') return t('login.smsSubtitle')
  return t('login.subtitle')
})
const submitLabel = computed(() => (mode.value === 'register' ? t('login.registerSubmit') : t('login.submit')))

function switchMode(next) {
  mode.value = next
  error.value = ''
  info.value = ''
}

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
  if (mode.value === 'sms') {
    if (!codeValid.value) return (error.value = t('login.codeInvalid'))
  } else {
    if (!passwordValid.value) return (error.value = t('login.passwordInvalid'))
    if (mode.value === 'register' && password.value !== confirmPassword.value) {
      return (error.value = t('login.passwordMismatch'))
    }
  }

  submitting.value = true
  try {
    if (mode.value === 'sms') {
      await auth.login(phone.value, code.value)
    } else if (mode.value === 'register') {
      await auth.registerByPassword(phone.value, password.value)
    } else {
      await auth.loginByPassword(phone.value, password.value)
    }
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
  <main class="login sj-stagger">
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
      <div v-if="mode !== 'sms'" class="mode-tabs" role="tablist">
        <!-- 滑动的白色块：两格等宽，只用 transform 平移 -->
        <span class="mode-pill" :class="{ right: mode === 'register' }" aria-hidden="true" />
        <button
          type="button"
          role="tab"
          class="mode-tab"
          :class="{ active: mode === 'password' }"
          :aria-selected="mode === 'password'"
          @click="switchMode('password')"
        >
          {{ t('login.tabLogin') }}
        </button>
        <button
          type="button"
          role="tab"
          class="mode-tab"
          :class="{ active: mode === 'register' }"
          :aria-selected="mode === 'register'"
          @click="switchMode('register')"
        >
          {{ t('login.tabRegister') }}
        </button>
      </div>
      <h2 v-else>{{ heading }}</h2>
      <p class="sj-muted sub">{{ subtitle }}</p>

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

      <template v-if="mode !== 'sms'">
        <label class="field">
          <span>{{ t('login.password') }}</span>
          <NInput
            v-model:value="password"
            type="password"
            show-password-on="click"
            size="large"
            :maxlength="32"
            :input-props="{ autocomplete: mode === 'register' ? 'new-password' : 'current-password' }"
            :placeholder="t('login.passwordPlaceholder')"
          />
        </label>

        <Transition name="sj-fade-in">
          <label v-if="mode === 'register'" class="field">
            <span>{{ t('login.confirmPassword') }}</span>
            <NInput
              v-model:value="confirmPassword"
              type="password"
              show-password-on="click"
              size="large"
              :maxlength="32"
              :input-props="{ autocomplete: 'new-password' }"
              :placeholder="t('login.confirmPasswordPlaceholder')"
            />
          </label>
        </Transition>
      </template>

      <label v-else class="field">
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

      <button type="submit" class="sj-btn-sticker submit" :disabled="submitting">{{ submitLabel }}</button>

      <NAlert v-if="mode === 'sms'" type="info" :show-icon="false" class="dev-hint">{{ t('login.devHint') }}</NAlert>

      <div class="switch-row">
        <button
          type="button"
          class="link-btn"
          @click="switchMode(mode === 'sms' ? 'password' : 'sms')"
        >
          {{ mode === 'sms' ? t('login.usePassword') : t('login.useSms') }}
        </button>
      </div>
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
.mode-tabs {
  position: relative;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--sj-space-1);
  padding: var(--sj-space-1);
  border-radius: var(--sj-radius-md);
  background: var(--sj-bg);
}
.mode-pill {
  position: absolute;
  top: var(--sj-space-1);
  bottom: var(--sj-space-1);
  left: var(--sj-space-1);
  width: calc((100% - 3 * var(--sj-space-1)) / 2);
  border-radius: var(--sj-radius-sm);
  background: var(--sj-card);
  box-shadow: var(--sj-shadow-card);
  transition: transform var(--sj-dur-slow) var(--sj-ease-spring);
  &.right {
    transform: translateX(calc(100% + var(--sj-space-1)));
  }
}
.mode-tab {
  position: relative;
  border: 0;
  padding: var(--sj-space-2) var(--sj-space-3);
  border-radius: var(--sj-radius-sm);
  background: transparent;
  color: var(--sj-muted);
  font-size: var(--sj-fs-sm);
  font-weight: var(--sj-fw-medium);
  cursor: pointer;
  transition: color var(--sj-dur-base) var(--sj-ease-standard);
  /* 选中的底色由 .mode-pill 提供（会滑动） */
  &.active {
    color: var(--sj-ink);
    font-weight: var(--sj-fw-bold);
  }
}
.sub {
  margin: calc(-1 * var(--sj-space-2)) 0 0;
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
.switch-row {
  display: flex;
  justify-content: center;
}
.link-btn {
  border: 0;
  padding: var(--sj-space-1) var(--sj-space-2);
  background: transparent;
  color: var(--sj-muted);
  font-size: var(--sj-fs-xs);
  cursor: pointer;
  transition: color var(--sj-dur-fast) var(--sj-ease-standard);
  &:hover {
    color: var(--sj-primary-text);
  }
}
</style>
