import { fileURLToPath, URL } from 'node:url'

import vue from '@vitejs/plugin-vue'
import { defineConfig, loadEnv, type Plugin } from 'vite'

// Standalone previews can read the public feeds without a second collector.
// Convert viewer heartbeats to GET requests without forwarding IDs, cookies or bodies.
function previewActivity(): Plugin {
  const paths = new Map([
    ['GET /desk-status.json', '/desk-status.json'],
    ['GET /api/presence', '/api/presence'],
    ['POST /api/presence/viewers', '/api/presence'],
  ])
  return {
    name: 'preview-activity',
    apply: 'serve',
    enforce: 'pre',
    configureServer(server) {
      const { envDir, mode } = server.config
      const origin = loadEnv(mode, envDir, 'BLOG_PREVIEW_').BLOG_PREVIEW_ACTIVITY_ORIGIN
      if (!origin) return
      server.middlewares.use(async (req, res, next) => {
        const path = paths.get(req.method + ' ' + req.url)
        if (!path) return next()
        res.setHeader('Cache-Control', 'no-store')
        try {
          const upstream = await fetch(new URL(path, origin), {
            redirect: 'error', signal: AbortSignal.timeout(5000),
          })
          if (!upstream.ok) throw new Error('Activity unavailable')
          const snapshot = await upstream.json()
          if (!Array.isArray(snapshot.activities)) throw new Error('Invalid activity response')
          const date = upstream.headers.get('date')
          if (date) res.setHeader('Date', date)
          res.setHeader('Content-Type', 'application/json; charset=utf-8')
          res.end(JSON.stringify(snapshot))
        } catch {
          res.writeHead(502).end()
        }
      })
    },
  }
}

export default defineConfig({
  plugins: [vue(), previewActivity()],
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
        changeOrigin: true,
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
