<script setup>
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { api, saveTokens } from '../../api/http'

const me = ref(null)
const ping = ref(null)
const ledgers = ref([])
const error = ref('')

onShow(async () => {
  try {
    ;[me.value, ping.value, ledgers.value] = await Promise.all([api.user.me(), api.system.ping(), api.ledger.mine()])
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  }
})

function logout() {
  saveTokens(null, null)
  uni.reLaunch({ url: '/pages/login/login' })
}
</script>

<template>
  <view class="page">
    <view class="card">
      <text class="hello">你好，{{ me?.nickname ?? '…' }}</text>
      <text class="muted">iOS 端骨架（uni-app）已连上后端。页面开发排在 V1.0。</text>
    </view>
    <view v-if="ping" class="card">
      <text class="h2">环境状态</text>
      <text class="line">MySQL：{{ ping.mysql }}</text>
      <text class="line">Redis：{{ ping.redis }}</text>
    </view>
    <view class="card">
      <text class="h2">我的账本</text>
      <text v-for="l in ledgers" :key="l.id" class="line">{{ l.name }}（{{ l.type === 'PERSONAL' ? '个人' : '情侣' }}）</text>
    </view>
    <text v-if="error" class="error">{{ error }}</text>
    <button class="ghost" @click="logout">退出登录</button>
  </view>
</template>

<style>
.page {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 16px;
}
.card {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 18px;
  border-radius: var(--sj-radius-lg);
  background: var(--sj-card);
  box-shadow: var(--sj-shadow-card);
}
.hello {
  font-size: var(--sj-fs-lg);
  font-weight: 700;
}
.h2 {
  font-weight: 600;
}
.muted,
.line {
  color: var(--sj-muted);
  font-size: var(--sj-fs-sm);
}
.error {
  color: var(--sj-danger);
}
.ghost {
  background: transparent;
  border: 1.5px solid var(--sj-divider);
  border-radius: var(--sj-radius-pill);
  font-size: var(--sj-fs-sm);
}
</style>
