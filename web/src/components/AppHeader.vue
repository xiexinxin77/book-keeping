<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { findTheme } from '@/theme'
import { useAuthStore } from '@/stores/auth'
import { usePrefsStore } from '@/stores/prefs'
import AppearancePanel from './AppearancePanel.vue'
import BunnyMascot from './BunnyMascot.vue'
import { ChartPie, ChevronDown, ChevronRight, House, LayoutGrid, List, LogOut } from 'lucide-vue-next'
import { NAvatar, NButton, NDivider, NPopover } from 'naive-ui'

/**
 * 登录后所有页面共用的顶部导航：品牌 + 页面标签 + 头像菜单。
 * 语言、深浅色、皮肤收在头像菜单（Naive UI 的 NPopover）里；手机宽度下页面标签换成底部标签栏（TabBar.vue）。
 */
const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const prefs = usePrefsStore()

const tabs = [
  { name: 'home', icon: House, label: 'nav.home' },
  { name: 'bills', icon: List, label: 'nav.bills' },
  { name: 'stats', icon: ChartPie, label: 'nav.stats' },
  { name: 'categories', icon: LayoutGrid, label: 'nav.categories' },
]

const bunny = computed(() => findTheme(prefs.theme).mascot === 'bunny')
const initial = computed(() => (auth.user?.nickname ?? '').trim().slice(0, 1) || '🍬')

const open = ref(false)
watch(
  () => route.fullPath,
  () => (open.value = false),
)

async function logout() {
  open.value = false
  await auth.logout()
  router.replace({ name: 'login' })
}

onMounted(() => {
  if (!auth.user) auth.fetchMe().catch(() => {})
})
</script>

<template>
  <header class="app-header">
    <div class="inner">
      <RouterLink class="brand" :to="{ name: 'home' }">
        <BunnyMascot v-if="bunny" class="logo" :size="40" />
        <img v-else class="logo" src="/favicon.svg" alt="" />
        <span class="name">{{ t('app.name') }}</span>
      </RouterLink>

      <nav class="tabs" :aria-label="t('nav.main')">
        <RouterLink
          v-for="tab in tabs"
          :key="tab.name"
          class="tab"
          :to="{ name: tab.name }"
          :aria-current="route.name === tab.name ? 'page' : undefined"
        >
          <component :is="tab.icon" :size="18" />{{ t(tab.label) }}
        </RouterLink>
      </nav>

      <div class="account">
        <NPopover
          v-model:show="open"
          trigger="click"
          placement="bottom-end"
          :show-arrow="false"
          class="account-menu"
          style="width: min(320px, calc(100vw - 24px))"
        >
          <template #trigger>
            <button
              type="button"
              class="avatar-btn"
              :aria-label="t('nav.account')"
              aria-haspopup="true"
              :aria-expanded="open"
            >
              <NAvatar round :size="36" class="avatar" aria-hidden="true">{{ initial }}</NAvatar>
              <ChevronDown class="caret" :size="16" />
            </button>
          </template>

          <div class="menu" role="dialog" :aria-label="t('nav.account')">
            <RouterLink class="me" :to="{ name: 'profile' }">
              <NAvatar round :size="44" class="avatar big" aria-hidden="true">{{ initial }}</NAvatar>
              <span class="me-text">
                <strong>{{ auth.user?.nickname ?? '…' }}</strong>
                <span class="sj-muted num">{{ auth.user?.phone }}</span>
              </span>
              <ChevronRight :size="18" />
            </RouterLink>
            <NDivider class="sep" />
            <p class="section">{{ t('nav.appearance') }}</p>
            <AppearancePanel />
            <NDivider class="sep" />
            <NButton quaternary block type="error" class="logout" @click="logout">
              <template #icon><LogOut :size="18" /></template>
              {{ t('common.logout') }}
            </NButton>
          </div>
        </NPopover>
      </div>
    </div>
  </header>
</template>

<style lang="less" scoped>
.app-header {
  position: sticky;
  top: 0;
  z-index: 30;
  background: color-mix(in srgb, var(--sj-bg) 82%, transparent);
  backdrop-filter: saturate(1.4) blur(12px);
  -webkit-backdrop-filter: saturate(1.4) blur(12px);
}
.inner {
  max-width: 1080px;
  margin: 0 auto;
  padding: var(--sj-space-3) var(--sj-space-4);
  display: flex;
  align-items: center;
  gap: var(--sj-space-4);
}
.brand {
  display: inline-flex;
  align-items: center;
  gap: var(--sj-space-2);
  color: var(--sj-ink);
  text-decoration: none;
}
.logo {
  width: 36px;
  height: 36px;
}
.name {
  font-family: var(--sj-font-heading);
  font-size: var(--sj-fs-lg);
  font-weight: var(--sj-fw-bold);
  white-space: nowrap;
}
[data-theme='strawberry'] .name {
  font-weight: 400;
  font-synthesis: none;
}
/* 页面标签：卡片色胶囊里放几个标签，当前页用主色填充 */
.tabs {
  display: flex;
  gap: 2px;
  margin: 0 auto;
  padding: 4px;
  border-radius: var(--sj-radius-pill);
  background: var(--sj-card);
  box-shadow: var(--sj-shadow-card);
}
.tab {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 38px;
  padding: 0 var(--sj-space-4);
  border-radius: var(--sj-radius-pill);
  color: var(--sj-muted);
  font-size: var(--sj-fs-sm);
  font-weight: var(--sj-fw-medium);
  text-decoration: none;
  white-space: nowrap;
  transition:
    background-color 0.15s ease,
    color 0.15s ease;
  &:hover {
    color: var(--sj-ink);
    background: var(--sj-soft);
  }
  &[aria-current='page'] {
    background: var(--sj-primary);
    color: var(--sj-on-primary);
    font-weight: var(--sj-fw-bold);
  }
}
.account {
  position: relative;
  margin-left: auto;
}
.tabs + .account {
  margin-left: 0;
}
.avatar-btn {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  padding: 3px 6px 3px 3px;
  border: none;
  border-radius: var(--sj-radius-pill);
  background: var(--sj-card);
  color: var(--sj-muted);
  box-shadow: var(--sj-shadow-card);
  cursor: pointer;
  &[aria-expanded='true'] .caret {
    transform: rotate(180deg);
  }
}
.caret {
  transition: transform 0.15s ease;
}
.avatar {
  flex: none;
  background: var(--sj-avatar-bg);
  color: var(--sj-on-avatar);
  font-weight: 800;
  &.big {
    font-size: var(--sj-fs-lg);
  }
}
.sep.n-divider {
  margin: var(--sj-space-3) 0;
}
.me {
  display: flex;
  align-items: center;
  gap: var(--sj-space-3);
  margin: -6px;
  padding: 6px;
  border-radius: var(--sj-radius-md);
  color: var(--sj-ink);
  text-decoration: none;
  &:hover {
    background: var(--sj-soft);
  }
}
.me-text {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  font-size: var(--sj-fs-sm);
}
.section {
  margin: 0 0 var(--sj-space-2);
  font-size: var(--sj-fs-sm);
  font-weight: var(--sj-fw-bold);
}
.logout {
  justify-content: flex-start;
  :deep(.n-button__content) {
    flex: 1;
  }
}
/* 手机：页面标签移到底部标签栏 */
@media @screen-md {
  .tabs {
    display: none;
    + .account {
      margin-left: auto;
    }
  }
  .inner {
    padding: var(--sj-space-2) var(--sj-space-4);
  }
}
</style>
