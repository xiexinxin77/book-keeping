<script setup>
import { useRoute } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ChartPie, House, LayoutGrid, List, User } from 'lucide-vue-next'

/** 手机宽度的底部标签栏（≤720px 显示），颜色、圆角都跟皮肤走 */
const { t } = useI18n()
const route = useRoute()
const tabs = [
  { name: 'home', icon: House, label: 'nav.home' },
  { name: 'bills', icon: List, label: 'nav.tabBills' },
  { name: 'stats', icon: ChartPie, label: 'nav.tabStats' },
  { name: 'categories', icon: LayoutGrid, label: 'nav.tabCategories' },
  { name: 'profile', icon: User, label: 'nav.tabMe' },
]
</script>

<template>
  <nav class="tabbar" :aria-label="t('nav.main')">
    <RouterLink
      v-for="tab in tabs"
      :key="tab.name"
      class="tab"
      :to="{ name: tab.name }"
      :aria-current="route.name === tab.name ? 'page' : undefined"
    >
      <span class="icon"><component :is="tab.icon" :size="22" /></span>
      {{ t(tab.label) }}
    </RouterLink>
  </nav>
</template>

<style lang="less" scoped>
.tabbar {
  display: none;
}
@media @screen-md {
  .tabbar {
    position: fixed;
    left: 0;
    right: 0;
    bottom: 0;
    z-index: 30;
    display: flex;
    justify-content: space-around;
    padding: 8px 8px calc(8px + env(safe-area-inset-bottom));
    border-radius: var(--sj-radius-lg) var(--sj-radius-lg) 0 0;
    background: var(--sj-card);
    box-shadow: 0 -6px 24px rgba(20, 12, 30, 0.08);
  }
  .tab {
    flex: 1;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 2px;
    color: var(--sj-muted);
    font-size: 11px;
    font-weight: var(--sj-fw-medium);
    text-decoration: none;
  }
  .icon {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 52px;
    height: 30px;
    border-radius: var(--sj-radius-pill);
  }
  .tab[aria-current='page'] {
    color: var(--sj-primary-text);
    font-weight: var(--sj-fw-bold);
    .icon {
      background: var(--sj-soft);
    }
  }
}
</style>
