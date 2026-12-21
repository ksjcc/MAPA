import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import react from '@vitejs/plugin-react'
import vueDevTools from 'vite-plugin-vue-devtools'

// https://vite.dev/config/
export default defineConfig({
  server: {
    // 编辑器原子写入会短暂产生 .xxx.tmpdir 目录，忽略它们避免 watcher 报 EBUSY
    watch: {
      ignored: ['**/.*.tmpdir/**', '**/.*.tmpdir', '**/.dev/**'],
    },
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, ''),
      },
      '/ws': {
        target: 'ws://localhost:8080',
        ws: true,
        changeOrigin: true,
      },
    },
  },
  plugins: [vue(), react(), vueDevTools()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  build: {
    // 页面已按路由懒加载，这里再把体积大的第三方库拆成独立 vendor chunk，利于长期缓存
    // ant-design-vue 目前是全量引入，单独打包后仍有 ~1.4MB，这里放宽告警阈值
    chunkSizeWarningLimit: 1600,
    rollupOptions: {
      output: {
        manualChunks: {
          'vendor-vue': ['vue', 'vue-router', 'pinia'],
          'vendor-antd': ['ant-design-vue', '@ant-design/icons-vue'],
          'vendor-charts': ['echarts', 'vue-echarts'],
        },
      },
    },
  },
})
