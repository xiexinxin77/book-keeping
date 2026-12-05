import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

const lessVars = fileURLToPath(new URL('./src/styles/vars.less', import.meta.url))

// 本机开发：前端 http://localhost:5173，/api 转发到后端 8080
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
  },
  css: {
    preprocessorOptions: {
      // 每个 Less 文件自动引入断点变量和 mixin（vars.less 只有变量和 mixin，不会输出重复 CSS）
      less: { additionalData: `@import (reference) "${lessVars.replace(/\\/g, '/')}";\n` },
    },
  },
  server: {
    port: 5173,
    // 允许同一 Wi-Fi 下的手机用 http://电脑IP:5173 访问
    host: true,
    proxy: {
      '/api': { target: 'http://localhost:8083', changeOrigin: true },
      '/ws': { target: 'ws://localhost:8083', ws: true },
    },
  },
})
