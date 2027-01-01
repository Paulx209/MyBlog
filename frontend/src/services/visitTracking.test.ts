import { afterEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import { api } from './api'
import { analyticsEnabled, externalHost, publicPath, setAnalytics, trackVisits } from './visitTracking'
import { dateInChina, shiftDate, trendDays } from './visitorAnalytics'

vi.mock('./api', () => ({ api: { reportPage: vi.fn(async () => {}) } }))

afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
  vi.clearAllMocks()
})

describe('public visitor reporting', () => {
  it('accepts public routes, excludes editing, invalid and private paths', () => {
    expect(publicPath({ name: 'home', path: '/' })).toBe('/')
    expect(publicPath({ name: 'post-detail', path: '/posts/%E6%96%87/' })).toBe('/posts/文')
    for (const path of ['/admin', '/posts/a?secret=1', '/posts/%ZZ', '/notes/write', '/posts/a%2Fb']) {
      expect(publicPath({ name: 'home', path })).toBe('')
    }
    expect(publicPath({ name: 'admin-visitors', path: '/' })).toBe('')
    expect(externalHost('https://news.example.org/path?x=5#token', 'site.test')).toBe('news.example.org')
    expect(externalHost('https://site.test/a', 'site.test')).toBe('')
    expect(externalHost('mailto:hello@example.org', 'site.test')).toBe('')
  })

  it('respects browser privacy signals and disabled local storage', () => {
    vi.stubGlobal('localStorage', { getItem: () => null })
    vi.stubGlobal('navigator', { globalPrivacyControl: true })
    expect(analyticsEnabled()).toBe(false)
    vi.stubGlobal('navigator', { doNotTrack: '1' })
    expect(analyticsEnabled()).toBe(false)
    vi.stubGlobal('navigator', {})
    expect(analyticsEnabled()).toBe(true)
    vi.stubGlobal('localStorage', { getItem: () => { throw new Error('Blocked') } })
    expect(analyticsEnabled()).toBe(false)
  })

  it('uses one browser ID, pauses hidden tabs, resets after 30 minutes and stops on opt-out', async () => {
    vi.useFakeTimers()
    const browser = new EventTarget()
    const doc = Object.assign(new EventTarget(), {
      hidden: false,
      referrer: 'https://example.org/search?secret=3',
      querySelector: () => ({ getBoundingClientRect: () => ({ top: 0, height: 1200 }) }),
    })
    const store = new Map<string, string>()
    vi.stubGlobal('window', Object.assign(browser, { innerHeight: 600, setInterval, clearInterval }))
    vi.stubGlobal('document', doc)
    vi.stubGlobal('navigator', {})
    vi.stubGlobal('location', { hostname: 'site.test' })
    vi.stubGlobal('screen', { width: 390, height: 844 })
    vi.stubGlobal('localStorage', {
      getItem: store.get.bind(store), setItem: store.set.bind(store), removeItem: store.delete.bind(store),
    })
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/', name: 'home', component: {} },
        { path: '/posts/:slug', name: 'post-detail', component: {} },
        { path: '/admin', name: 'admin-dashboard', component: {} },
      ],
    })
    const stop = trackVisits(router)
    const calls = vi.mocked(api.reportPage).mock.calls
    try {
      await router.push('/?token=hidden')
      expect(calls[0][0]).toMatchObject({ path: '/', referrer: 'example.org', revision: 0, visible: true })
      await router.push('/?token=other')
      expect(calls).toHaveLength(1)
      vi.advanceTimersByTime(20000)
      expect(calls[1][0]).toMatchObject({ revision: 1, view: calls[0][0].view, seconds: 20 })
      await router.push('/posts/test')
      expect(calls[2][0].visible).toBe(false)
      expect(calls[3][0]).toMatchObject({ referrer: '', visitor: calls[0][0].visitor, progress: 0 })
      doc.hidden = true
      doc.dispatchEvent(new Event('visibilitychange'))
      vi.advanceTimersByTime(60000)
      expect(calls).toHaveLength(5)
      expect(calls[4][0]).toMatchObject({ visible: false, progress: 50 })
      doc.hidden = false
      doc.dispatchEvent(new Event('visibilitychange'))
      expect(calls[5][0]).toMatchObject({ visible: true, view: calls[3][0].view, seconds: 0 })
      browser.dispatchEvent(new Event('pagehide'))
      vi.advanceTimersByTime(30 * 60000)
      browser.dispatchEvent(new Event('pageshow'))
      expect(calls[7][0].view).not.toBe(calls[3][0].view)
      await router.push('/admin')
      const count = calls.length
      setAnalytics(false)
      await router.push('/')
      vi.advanceTimersByTime(60000)
      expect(calls).toHaveLength(count)
      expect(store.has('etge:visitor')).toBe(false)
      setAnalytics(true)
      expect(calls[count][0].visitor).not.toBe(calls[0][0].visitor)
      setAnalytics(false)
      expect(calls).toHaveLength(count + 1)
    } finally {
      stop()
    }
  })

  it('uses Beijing calendar days and fills missing hourly and daily data', () => {
    expect(dateInChina(Date.parse('2026-12-31T16:00:00Z'))).toBe('2027-01-01')
    expect(shiftDate('2027-01-01', -1)).toBe('2026-12-31')
    const data = { from: '2027-01-01', to: '2027-01-01',
      hours: [{ weekday: 4, hour: 7, views: 2, visitors: 1 }], trend: [{ date: '2027-01-01', visitors: 1, views: 2 }] }
    const nextDay = Date.parse('2027-01-02T00:00:00Z')
    expect(trendDays(data, nextDay)).toHaveLength(24)
    expect(trendDays(data, Date.parse('2027-01-01T00:00:00Z'))).toHaveLength(9)
    expect(trendDays(data, nextDay)[7]).toEqual({ date: '07:00', views: 2, visitors: 1 })
    expect(trendDays({ ...data, to: '2027-01-02' })[1]).toEqual({ date: '2027-01-02', views: 0, visitors: 0 })
  })
})
