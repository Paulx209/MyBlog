import { fileURLToPath, URL } from 'node:url'

import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5173,
    proxy: {
      '/desk-status.json': {
        target: 'http://127.0.0.1:5268',
        rewrite: () => '/status.json',
      },
      '/api': 'http://localhost:8080',
      '/uploads': 'http://localhost:8080',
      '/rss.xml': 'http://localhost:8080',
      '/sitemap.xml': 'http://localhost:8080',
      '/robots.txt': 'http://localhost:8080',
    },
  },
})
