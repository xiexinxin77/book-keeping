import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { createI18n } from 'vue-i18n'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import zhCN from './locales/zh-CN'
import App from './App.vue'
import router from './router'

// 管理后台先只用中文，文案在 src/locales/zh-CN.js
const i18n = createI18n({ legacy: false, locale: 'zh-CN', fallbackLocale: 'zh-CN', messages: { 'zh-CN': zhCN } })

createApp(App).use(createPinia()).use(i18n).use(router).use(ElementPlus).mount('#app')
