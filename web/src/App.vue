<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { NConfigProvider, NMessageProvider, dateEnUS, dateZhCN, enUS, zhCN } from 'naive-ui'
import { usePrefsStore } from '@/stores/prefs'
import { buildNaiveTheme } from '@/theme/naive'
import { flushPageScroll } from '@/router'
import AppHeader from '@/components/AppHeader.vue'
import TabBar from '@/components/TabBar.vue'

const route = useRoute()
const prefs = usePrefsStore()
/** 登录页等公开页面不显示导航；路由还没解析完时也先不显示，避免登录页闪一下导航 */
const withNav = computed(() => route.matched.length > 0 && !route.meta.public)

/** Naive UI 的主题跟着皮肤和深浅色走（颜色取自 tokens.less） */
const naive = computed(() => buildNaiveTheme(prefs.theme, prefs.resolvedMode))
const locale = computed(() => (prefs.language === 'en-US' ? [enUS, dateEnUS] : [zhCN, dateZhCN]))
</script>

<template>
  <NConfigProvider
    :theme="naive.theme"
    :theme-overrides="naive.overrides"
    :locale="locale[0]"
    :date-locale="locale[1]"
    abstract
  >
    <NMessageProvider placement="bottom" :duration="2200" :max="3" container-class="sj-messages">
      <AppHeader v-if="withNav" />
      <div :class="{ 'with-tabbar': withNav }">
        <!-- 页面切换：旧页面快速淡出，新页面淡入并轻轻升起（motion.less 的 sj-page）。
             key 用路由名而不是完整地址：账单、统计页只改查询参数时不重新挂载页面 -->
        <RouterView v-slot="{ Component, route: r }">
          <Transition name="sj-page" mode="out-in" @after-leave="flushPageScroll">
            <component :is="Component" :key="r.name" />
          </Transition>
        </RouterView>
      </div>
      <TabBar v-if="withNav" />
    </NMessageProvider>
  </NConfigProvider>
</template>

<style lang="less">
@media @screen-md {
  .with-tabbar {
    padding-bottom: calc(72px + env(safe-area-inset-bottom));
  }
}
</style>
