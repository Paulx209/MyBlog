import type { DeskSnapshot, PresenceActivityResponse } from './api'

const editors = new Set([
  'WINDOWS_TERMINAL', 'TERMINAL', 'POWERSHELL', 'CMD', 'IDEA', 'WEBSTORM',
  'PYCHARM', 'VSCODE', 'CURSOR', 'CODEX',
])
const browsers = new Set(['CHROME', 'EDGE', 'BROWSER'])

export function deskLayers(activities: PresenceActivityResponse[]) {
  return {
    coding: activities.some(item => editors.has(item.type)),
    browsing: activities.some(item => browsers.has(item.type)),
    music: activities.some(item => item.music),
  }
}

const clock = new Intl.DateTimeFormat('zh-CN', {
  timeZone: 'Asia/Shanghai', hour: '2-digit', minute: '2-digit', hourCycle: 'h23',
})

export function recentDesk(data: DeskSnapshot, now: number) {
  const online = data.checkedAt > 0 && now - data.checkedAt < 180
  const items = online ? data.activities.flatMap(activity => {
    const at = Date.parse(activity.lastActiveAt)
    if (!Number.isFinite(at) || now - at / 1000 >= 300) return []
    return [{ ...activity, time: clock.format(at) }]
  }).slice(0, 10) : []
  return { online, items, layers: deskLayers(items) }
}
