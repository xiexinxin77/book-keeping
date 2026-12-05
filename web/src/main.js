import { createApp } from 'vue'
import { createPinia } from 'pinia'
import '@fontsource/outfit/400.css'
import '@fontsource/outfit/500.css'
import '@fontsource/outfit/700.css'
// 草莓牛奶皮肤的字体：按 unicode-range 分片，只有切到这个皮肤、页面用到时浏览器才会下载
import '@fontsource/nunito/400.css'
import '@fontsource/nunito/600.css'
import '@fontsource/nunito/700.css'
import '@fontsource/nunito/800.css'
import '@fontsource/zcool-kuaile/400.css'
import './styles/tokens.less'
import './styles/base.less'
import './styles/motion.less'
import App from './App.vue'
import router from './router'
import { i18n } from './i18n'
import { usePrefsStore } from './stores/prefs'

const app = createApp(App)
app.use(createPinia())
app.use(i18n)
usePrefsStore() // 尽早应用主题和语言，避免闪烁
app.use(router)
app.mount('#app')
