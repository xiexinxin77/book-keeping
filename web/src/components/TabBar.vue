<script setup>
import { computed } from 'vue'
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
/** 当前标签的下标：浅色胶囊按下标平移（每格等宽，所以只用 transform，不用量尺寸） */
const activeIndex = computed(() => tabs.findIndex((x) => x.name === route.name))
</script>

<template>
  <nav class="tabbar" :aria-label="t('nav.main')" :style="{ '--count': tabs.length }">
    <span
      class="slider"
      :class="{ show: activeIndex >= 0 }"
      :style="{ transform: `translateX(${Math.max(activeIndex, 0) * 100}%)` }"
      aria-hidden="true"
    ><span /></span>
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
    --pad: 8px;
    padding: var(--pad) var(--pad) calc(var(--pad) + env(safe-area-inset-bottom));
    border-radius: var(--sj-radius-lg) var(--sj-radius-lg) 0 0;
    background: var(--sj-card);
    box-shadow: 0 -6px 24px rgba(20, 12, 30, 0.08);
  }
  /* 滑动的浅色胶囊：一格宽，胶囊本身 52×30 居中，和 .icon 对齐 */
  .slider {
    position: absolute;
    top: var(--pad);
    left: var(--pad);
    width: calc((100% - 2 * var(--pad)) / var(--count));
    height: 30px;
    display: flex;
    justify-content: center;
    opacity: 0;
    pointer-events: none;
    transition:
      transform var(--sj-dur-slow) var(--sj-ease-spring),
      opacity var(--sj-dur-fast) var(--sj-ease-standard);
    &.show {
      opacity: 1;
    }
    > span {
      width: 52px;
      border-radius: var(--sj-radius-pill);
      background: var(--sj-soft);
    }
  }
  .tab {
    position: relative;
    flex: 1;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 2px;
    color: var(--sj-muted);
    font-size: 11px;
    font-weight: var(--sj-fw-medium);
    text-decoration: none;
    -webkit-tap-highlight-color: transparent;
    transition: color var(--sj-dur-base) var(--sj-ease-standard);
  }
  .icon {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 52px;
    height: 30px;
    border-radius: var(--sj-radius-pill);
    transition: transform var(--sj-dur-base) var(--sj-ease-spring);
  }
  .tab:active .icon {
    transform: scale(0.9);
    transition-duration: var(--sj-dur-instant);
  }
  .tab[aria-current='page'] {
    color: var(--sj-primary-text);
    font-weight: var(--sj-fw-bold);
    .icon svg {
      animation: sj-pop var(--sj-dur-slow) var(--sj-ease-spring);
    }
  }
}
</style>
