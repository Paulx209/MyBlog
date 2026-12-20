import { api, type ActivityDay } from './api'
export interface Slot { start: number, minutes: number, counts: Record<string, number> }
export interface Trail { slots: Slot[], end: number, total: number }

// Public activity spans are expressed in Beijing minutes, with an exclusive end.
export const labels: Record<string, string> = {code:'编程', browse:'浏览', chat:'沟通', other:'其他'}
const day = 1440
const pad = (n: number) => String(n).padStart(2, '0')
export function clock(minute: number) {
  const at = (minute + day) % day
  return pad(Math.floor(at / 60)) + ':' + pad(at % 60)
}
export function duration(minutes: number) {
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  return [hours && hours + ' 小时', (rest || !hours) && rest + ' 分钟'].filter(Boolean).join(' ')
}

export function buildTrail(yesterday: ActivityDay['spans'], today: ActivityDay['spans'], end: number): Trail {
  const slots: Slot[] = Array.from({length:48}, (_, i) => ({
    start:end - day + i * 30, minutes:0, counts:{}
  }))
  // Only count recorded minutes. Gaps between reports must stay empty.
  for (const [spans, offset] of [[yesterday,-day], [today,0]] as const) {
    let previous = 0
    for (const {start, end:until, category} of spans) {
      if (!Number.isInteger(start) || !Number.isInteger(until) || start < previous ||
          until <= start || until > day) throw Error('无效的活动时段')
      previous = until
      const type = Object.hasOwn(labels,category) ? category : 'other'
      const from = Math.max(0, start + offset - end + day)
      const to = Math.min(day, until + offset - end + day)
      for (let minute=from; minute<to; minute++) {
        const slot = slots[Math.floor(minute / 30)]
        slot.minutes++
        slot.counts[type] = (slot.counts[type] || 0) + 1
      }
    }
  }
  return {slots, end, total:slots.reduce((sum, slot) => sum + slot.minutes, 0)}
}

async function readDay(offset: number, date: string) {
  const result = await api.activityDay(offset)
  if (result?.date !== date || !Array.isArray(result.spans)) throw Error('活动日期暂不可用')
  return result
}

// Yesterday never changes during a Beijing day. Keep only that response in memory.
export function trailReader() {
  let previous: ActivityDay | undefined
  return async () => {
    const now = new Date(Date.now() + 8 * 3600000)
    const date = now.toISOString().slice(0, 10)
    const yesterday = new Date(+now - 86400000).toISOString().slice(0, 10)
    const end = now.getUTCHours() * 60 + now.getUTCMinutes()
    const current = await readDay(0, date)
    if (previous?.date !== yesterday) previous = await readDay(1, yesterday)
    return buildTrail(previous.spans, current.spans, end)
  }
}
