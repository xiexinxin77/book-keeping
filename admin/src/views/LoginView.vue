<script setup>
import { onBeforeUnmount, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { ApiError, api, tokenStore } from '@/api/http'

const { t } = useI18n()
const router = useRouter()
const mode = ref('password')
const form = reactive({ phone: '', password: '', code: '' })
const countdown = ref(0)
const loading = ref(false)
let timer

const msg = (e) => (e instanceof ApiError && e.code !== -1 ? e.message : t('errors.network'))

async function sendCode() {
  if (!/^1\d{10}$/.test(form.phone)) return ElMessage.warning(t('login.phoneInvalid'))
  try {
    const res = await api.auth.sendSmsCode(form.phone)
    ElMessage.success(t('login.codeSent'))
    countdown.value = res.resendAfter
    timer = window.setInterval(() => {
      if (--countdown.value <= 0) clearInterval(timer)
    }, 1000)
  } catch (e) {
    ElMessage.error(msg(e))
  }
}

async function login() {
  if (!/^1\d{10}$/.test(form.phone)) return ElMessage.warning(t('login.phoneInvalid'))
  if (mode.value === 'password') {
    if (form.password.length < 6 || form.password.length > 32) return ElMessage.warning(t('login.passwordInvalid'))
  } else if (!/^\d{6}$/.test(form.code)) {
    return ElMessage.warning(t('login.codeInvalid'))
  }

  loading.value = true
  try {
    const res =
      mode.value === 'password'
        ? await api.auth.loginByPassword(form.phone, form.password)
        : await api.auth.login(form.phone, form.code)
    tokenStore.set(res.accessToken)
    router.replace('/')
  } catch (e) {
    ElMessage.error(msg(e))
  } finally {
    loading.value = false
  }
}

onBeforeUnmount(() => clearInterval(timer))
</script>

<template>
  <div class="wrap">
    <el-card class="card">
      <template #header>{{ t('admin.title') }}</template>
      <el-form label-position="top" @submit.prevent="login">
        <el-form-item :label="t('login.phone')">
          <el-input v-model.trim="form.phone" maxlength="11" :placeholder="t('login.phonePlaceholder')" />
        </el-form-item>

        <el-form-item v-if="mode === 'password'" :label="t('login.password')">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            maxlength="32"
            :placeholder="t('login.passwordPlaceholder')"
          />
        </el-form-item>

        <el-form-item v-else :label="t('login.code')">
          <div class="row">
            <el-input v-model.trim="form.code" maxlength="6" :placeholder="t('login.codePlaceholder')" />
            <el-button :disabled="countdown > 0" @click="sendCode">
              {{ countdown > 0 ? t('login.resendIn', { s: countdown }) : t('login.getCode') }}
            </el-button>
          </div>
        </el-form-item>

        <el-button type="primary" native-type="submit" :loading="loading" class="submit">{{ t('login.submit') }}</el-button>
        <el-alert v-if="mode === 'sms'" :title="t('login.devHint')" type="info" :closable="false" class="hint" />
        <div class="switch">
          <el-button link type="info" @click="mode = mode === 'password' ? 'sms' : 'password'">
            {{ mode === 'password' ? t('login.useSms') : t('login.usePassword') }}
          </el-button>
        </div>
      </el-form>
    </el-card>
  </div>
</template>

<style lang="less" scoped>
.wrap {
  min-height: 100vh;
  display: grid;
  place-items: center;
}
.card {
  width: 380px;
}
.row {
  display: flex;
  gap: 8px;
  width: 100%;
}
.submit {
  width: 100%;
}
.hint {
  margin-top: 16px;
}
.switch {
  margin-top: 12px;
  text-align: center;
}
</style>
