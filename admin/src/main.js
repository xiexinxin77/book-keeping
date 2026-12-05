import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { createI18n } from 'vue-i18n'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import { messages } from '@sugarjar/shared'
import App from './App.vue'
import router from './router'

// 管理后台先只用中文；文案和用户端共用 packages/shared 里的 admin.* 部分
const i18n = createI18n({ legacy: false, locale: 'zh-CN', fallbackLocale: 'zh-CN', messages })

createApp(App).use(createPinia()).use(i18n).use(router).use(ElementPlus).mount('#app')
