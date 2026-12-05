<script setup>
import { ref } from 'vue'
import { ApiError } from '@sugarjar/shared'
import { api, saveTokens } from '../../api/http'

const phone = ref('')
const code = ref('')
const countdown = ref(0)
const error = ref('')

const msg = (e) => (e instanceof ApiError && e.code !== -1 ? e.message : '网络连接失败，请检查后端是否已启动')

async function sendCode() {
  error.value = ''
  if (!/^1\d{10}$/.test(phone.value)) return (error.value = '手机号格式不正确')
  try {
    const res = await api.auth.sendSmsCode(phone.value)
    uni.showToast({ title: '验证码已发送', icon: 'none' })
    countdown.value = res.resendAfter
    const timer = setInterval(() => {
      if (--countdown.value <= 0) clearInterval(timer)
    }, 1000)
  } catch (e) {
    error.value = msg(e)
  }
}

async function login() {
  error.value = ''
  try {
    const res = await api.auth.login(phone.value, code.value)
    saveTokens(res.accessToken, res.refreshToken)
    uni.reLaunch({ url: '/pages/index/index' })
  } catch (e) {
    error.value = msg(e)
  }
}
</script>

<template>
  <view class="page">
    <view class="hero">
      <image class="logo" src="/static/logo.svg" />
      <text class="title">糖罐记账</text>
      <text class="muted">两个人的小账本</text>
    </view>
    <view class="card">
      <text class="label">手机号</text>
      <input v-model="phone" class="input" type="number" maxlength="11" placeholder="请输入 11 位手机号" />
      <text class="label">验证码</text>
      <view class="row">
        <input v-model="code" class="input" type="number" maxlength="6" placeholder="6 位验证码" />
        <button class="code-btn" :disabled="countdown > 0" @click="sendCode">
          {{ countdown > 0 ? `${countdown} 秒` : '获取验证码' }}
        </button>
      </view>
      <text v-if="error" class="error">{{ error }}</text>
      <button class="sticker" @click="login">登录</button>
      <text class="hint">本机开发模式：验证码打印在后端控制台日志里</text>
    </view>
  </view>
</template>

<style>
.page {
  padding: 48px 20px;
}
.hero {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  margin-bottom: 28px;
}
.logo {
  width: 72px;
  height: 72px;
}
.title {
  font-size: var(--sj-fs-xl);
  font-weight: 700;
}
.muted {
  color: var(--sj-muted);
}
.card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 20px;
  border-radius: var(--sj-radius-lg);
  background: var(--sj-card);
  box-shadow: var(--sj-shadow-card);
}
.label {
  font-size: var(--sj-fs-sm);
  font-weight: 500;
}
.row {
  display: flex;
  gap: 8px;
}
.input {
  flex: 1;
  height: 48px;
  padding: 0 14px;
  border: 1.5px solid var(--sj-divider);
  border-radius: var(--sj-radius-md);
}
.code-btn {
  margin: 0;
  height: 48px;
  line-height: 48px;
  font-size: var(--sj-fs-sm);
  color: var(--sj-primary-text);
  background: transparent;
  border: 1.5px solid var(--sj-divider);
  border-radius: var(--sj-radius-pill);
}
.sticker {
  margin-top: 10px;
  height: 50px;
  line-height: 46px;
  border: var(--sj-sticker-border);
  border-radius: var(--sj-radius-pill);
  background: var(--sj-lemon);
  color: var(--sj-on-lemon);
  font-weight: 700;
  box-shadow: var(--sj-shadow-sticker);
}
.error {
  color: var(--sj-danger);
  font-size: var(--sj-fs-sm);
}
.hint {
  padding: 8px 12px;
  border-radius: var(--sj-radius-sm);
  background: var(--sj-soft);
  color: var(--sj-soft-text);
  font-size: var(--sj-fs-xs);
}
</style>
