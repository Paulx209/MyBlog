import type { RouteLocationNormalizedLoaded, Router } from 'vue-router'
import { api, type VisitReport } from './api'

const visitorKey = 'etge:visitor'
const disabledKey = 'etge:analytics-disabled'
const settingsChange = 'etge:analytics-change'
const allowed = new Set(['home', 'archive', 'about', 'notes', 'books', 'explore', 'series', 'series-detail', 'post-detail'])

export function publicPath(route: Pick<RouteLocationNormalizedLoaded, 'name' | 'path'>) {
  if (!allowed.has(String(route.name))) return ''
  try {
    const path = decodeURIComponent(route.path.replace(/\/$/, '') || '/')
    return path.length <= 300 && /^\/(?:archive|books|about|explore|notes|series|(?:posts|series)\/[\p{L}\p{N}._~-]+)?$/u.test(path) ? path : ''
  } catch {
    return ''
  }
}

export function externalHost(url: string, host: string) {
  try {
    const parsed = new URL(url)
    if (!['http:', 'https:'].includes(parsed.protocol) || parsed.hostname === host) return ''
    return /^[a-zA-Z0-9.-]{1,253}$/.test(parsed.hostname) ? parsed.hostname : ''
  } catch {
    return ''
  }
}

export function browserOptOut() {
  return navigator.doNotTrack === '1' || ('globalPrivacyControl' in navigator && navigator.globalPrivacyControl === true)
}

export function analyticsEnabled() {
  try {
    return !browserOptOut() && !localStorage.getItem(disabledKey)
  } catch {
    return false
  }
}

export function setAnalytics(enabled: boolean) {
  try {
    if (enabled) localStorage.removeItem(disabledKey)
    else {
      localStorage.setItem(disabledKey, '1')
      localStorage.removeItem(visitorKey)
    }
    window.dispatchEvent(new Event(settingsChange))
  } catch { /* Storage may be disabled. */ }
}

function browserId() {
  if (!analyticsEnabled() || !crypto.randomUUID) return ''
  try {
    const existing = localStorage.getItem(visitorKey)
    if (existing && /^[0-9a-f-]{36}$/.test(existing)) return existing
    const id = crypto.randomUUID()
    localStorage.setItem(visitorKey, id)
    return id
  } catch {
    return ''
  }
}

export function pageProgress() {
  const article = document.querySelector('.post-content')
  if (!article) return 0
  const { top, height } = article.getBoundingClientRect()
  return height ? Math.min(100, Math.max(0, Math.floor((window.innerHeight - top) * 100 / height))) : 0
}

export function trackVisits(router: Router) {
  let current: VisitReport | undefined
  let elapsed = 0
  let last = 0
  let hiddenAt = 0
  let first = true
  let timer: number | undefined

  function send(visible: boolean) {
    if (!current) return
    const now = performance.now()
    if (current.visible) elapsed += Math.min(now - last, 30_000)
    last = now
    current.seconds = Math.min(86_400, Math.floor(elapsed / 1000))
    // The first report can run before Vue replaces the previous article's DOM.
    if (current.revision && current.visible && current.path.startsWith('/posts/')) {
      current.progress = Math.max(current.progress, pageProgress())
    }
    current.visible = visible
    void api.reportPage({ ...current }).catch(() => { /* Analytics never block reading. */ })
    current.revision++
  }

  function stop() {
    window.clearInterval(timer)
    if (current?.visible) send(false)
    current = undefined
  }

  function begin() {
    const path = publicPath(router.currentRoute.value)
    if (!path || document.hidden) return
    const visitor = browserId()
    if (!visitor) return
    elapsed = 0
    last = performance.now()
    current = {
      path, visitor, view: crypto.randomUUID(), revision: 0, visible: true,
      seconds: 0, progress: 0, screen: screen.width + 'x' + screen.height,
      referrer: first ? externalHost(document.referrer, location.hostname) : '', outbound: '',
    }
    first = false
    send(true)
    timer = window.setInterval(() => send(true), 20_000)
  }

  function hide() {
    if (!current?.visible) return
    hiddenAt = Date.now()
    window.clearInterval(timer)
    send(false)
  }

  function resume() {
    if (document.hidden || current?.visible) return
    if (!current || Date.now() - hiddenAt >= 30 * 60_000) {
      stop()
      begin()
    } else {
      send(true)
      timer = window.setInterval(() => send(true), 20_000)
    }
  }

  function click(event: MouseEvent) {
    if (!current || !(event.target instanceof Element)) return
    const link = event.target.closest('a')
    if (!(link instanceof HTMLAnchorElement)) return
    const host = externalHost(link.href, location.hostname)
    if (!host) return
    current.outbound = host
    send(current.visible)
  }

  function scroll() {
    if (current?.visible && current.path.startsWith('/posts/')) {
      current.progress = Math.max(current.progress, pageProgress())
    }
  }

  function visibility() { if (document.hidden) hide(); else resume() }
  function reset() {
    if (!analyticsEnabled()) current = undefined
    stop()
    begin()
  }
  function storage(event: StorageEvent) { if (event.key === disabledKey || event.key === null) reset() }
  const off = router.afterEach((to, from, failure) => {
    if (failure || (from.matched.length && to.path === from.path && to.query.view === from.query.view)) return
    reset()
  })
  window.addEventListener('storage', storage)
  window.addEventListener(settingsChange, reset)
  window.addEventListener('pagehide', hide)
  window.addEventListener('pageshow', resume)
  window.addEventListener('scroll', scroll, { passive: true })
  document.addEventListener('visibilitychange', visibility)
  document.addEventListener('click', click, true)
  return () => {
    off()
    stop()
    window.removeEventListener('storage', storage)
    window.removeEventListener(settingsChange, reset)
    window.removeEventListener('pagehide', hide)
    window.removeEventListener('pageshow', resume)
    window.removeEventListener('scroll', scroll)
    document.removeEventListener('visibilitychange', visibility)
    document.removeEventListener('click', click, true)
  }
}
