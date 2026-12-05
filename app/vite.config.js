import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import uni from '@dcloudio/vite-plugin-uni'

// H5 预览：http://localhost:5175，/api 转发到后端 8080
// iOS 真机 / 模拟器不走代理，需在 .env.development 里把 VITE_API_BASE 设成 http://电脑局域网IP:8080
export default defineConfig({
  plugins: [uni()],
  resolve: {
    alias: {
      '@sugarjar/shared': fileURLToPath(new URL('../packages/shared/src/index.js', import.meta.url)),
    },
  },
  server: {
    port: 5175,
    proxy: {
      '/api': { target: 'http://localhost:8080', changeOrigin: true },
    },
  },
})
