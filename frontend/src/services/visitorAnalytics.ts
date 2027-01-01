import type { VisitorClient, VisitorOverview } from './api'

export function dateInChina(now = Date.now()) {
  return new Date(now + 8 * 3600_000).toISOString().slice(0, 10)
}

export function shiftDate(day: string, by: number) {
  return new Date(Date.parse(day) + by * 86400_000).toISOString().slice(0, 10)
}

export function trendDays(data: Pick<VisitorOverview, 'from' | 'to' | 'hours' | 'trend'>, now = Date.now()) {
  if (data.from === data.to) {
    const hours = new Map(data.hours.map(point => [point.hour, point]))
    const length = data.to === dateInChina(now) ? new Date(now + 8 * 3600_000).getUTCHours() + 1 : 24
    return Array.from({ length }, (_, hour) => ({
      date: String(hour).padStart(2, '0') + ':00',
      views: hours.get(hour)?.views ?? 0,
      visitors: hours.get(hour)?.visitors ?? 0,
    }))
  }
  const points = new Map(data.trend.map(day => [day.date, day]))
  const result: VisitorOverview['trend'] = []
  for (let date = data.from; date <= data.to; date = shiftDate(date, 1)) {
    result.push(points.get(date) ?? { date, views: 0, visitors: 0 })
  }
  return result
}

export function duration(seconds: number) {
  const value = Math.round(seconds)
  if (value < 60) return value + ' 秒'
  if (value < 3600) return Math.floor(value / 60) + ' 分 ' + value % 60 + ' 秒'
  return Math.floor(value / 3600) + ' 小时 ' + Math.floor(value % 3600 / 60) + ' 分'
}

const names: Record<string, string> = {
  '/': '首页', '/notes': '小记', '/books': '书架', '/series': '专栏',
  '/archive': '归档', '/about': '关于', '/explore': '探索',
}

export function pageLabel(path: string, title?: string | null) {
  return title || names[path] || path
}

export function area(client: VisitorClient) {
  return [...new Set([client.country === '中国' && client.province ? '' : client.country,
    client.province, client.city].filter(Boolean))].join(' · ') || '未知'
}

export function stamp(time: string) {
  return time.slice(0, 19).replace('T', ' ')
}

export function percent(n: number, total: number) {
  return total ? Math.round(n * 100 / total) + '%' : '—'
}
