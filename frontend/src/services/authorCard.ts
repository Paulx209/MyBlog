import type { PresenceActivityResponse } from './api'

export function weatherLabel(code: number) {
  if (code === 0) return '晴'
  if (code === 1 || code === 2) return '多云'
  if (code === 3) return '阴'
  if ([45, 48].includes(code)) return '雾'
  if (code >= 51 && code <= 57) return '毛毛雨'
  if (code >= 61 && code <= 67) return '雨'
  if (code >= 71 && code <= 77) return '雪'
  if (code >= 80 && code <= 82) return '阵雨'
  if (code === 85 || code === 86) return '阵雪'
  if (code >= 95 && code <= 99) return '雷雨'
  return ''
}

export function cardSky(now: Date, weather: { day: boolean, code: number } | null = null) {
  const hour = (now.getUTCHours() + 8) % 24
  const label = weather ? weatherLabel(weather.code) : ''
  return {
    day: weather?.day ?? (hour >= 6 && hour < 18),
    rain: label.includes('雨'),
    snow: label.includes('雪'),
  }
}

export function durationText(minutes?: number) {
  if (!minutes || minutes < 1 || !Number.isFinite(minutes)) return ''
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  return '已持续 ' + (hours ? hours + ' 小时' : '') + (rest ? (hours ? ' ' : '') + rest + ' 分钟' : '')
}

export function activityName(activity: PresenceActivityResponse) {
  if (activity.music) return activity.detail || '音乐'
  const name = activity.label.replace(/^(?:作者)?正在使用[\s：:]*/, '').trim()
  return name === 'IDEA' ? 'IntelliJ IDEA' : name
}

export function blogDays(since: string | null | undefined, now: Date) {
  if (!since) return 0
  const start = Date.parse(since.slice(0, 10) + 'T00:00:00+08:00')
  if (!Number.isFinite(start) || start > now.getTime()) return 0
  return Math.floor((now.getTime() - start) / 86400000) + 1
}

export function cardFestival(date: Date) {
  const beijing = new Date(date.getTime() + 8 * 3600000)
  if (beijing.getUTCMonth() === 11 && beijing.getUTCDate() === 25) return 'christmas'
  const lunar = new Intl.DateTimeFormat('en-u-ca-chinese', {
    timeZone: 'Asia/Shanghai', month: 'numeric', day: 'numeric',
  })
  if (lunar.resolvedOptions().calendar !== 'chinese') return ''
  const parts = lunar.formatToParts(date)
  const month = parts.find(p => p.type === 'month')?.value
  const day = Number(parts.find(p => p.type === 'day')?.value)
  return month === '1' && day > 0 && day <= 7 ? 'spring' : ''
}
