<script setup>
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { tokenStore } from '@/api/http'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()

function logout() {
  tokenStore.set(null)
  router.replace({ name: 'login' })
}
</script>

<template>
  <el-container class="layout">
    <el-aside width="200px" class="aside">
      <div class="brand"><img src="/favicon.svg" alt="" />SugarJar Admin</div>
      <el-menu :default-active="route.path" router>
        <el-menu-item index="/">{{ t('admin.overview') }}</el-menu-item>
        <el-menu-item index="/models">{{ t('admin.modelConfig') }}</el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <span>{{ t('admin.title') }}</span>
        <el-button text @click="logout">{{ t('common.logout') }}</el-button>
      </el-header>
      <el-main>
        <RouterView />
      </el-main>
    </el-container>
  </el-container>
</template>

<style lang="less" scoped>
.layout {
  min-height: 100vh;
}
.aside {
  background: #fff;
  border-right: 1px solid var(--el-border-color-light);
}
.brand {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 60px;
  padding: 0 20px;
  font-weight: 700;
  img {
    width: 28px;
  }
}
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid var(--el-border-color-light);
}
</style>
