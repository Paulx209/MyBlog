import { expect, it } from 'vitest'
import { deskLayers, recentDesk } from './desk'

const activity = (type: string) => ({ type, label: type, music: type.endsWith('MUSIC') })

it('combines the three layers in any order, including background music', () => {
  const rows = ['CHROME', 'QQ_MUSIC', 'WINDOWS_TERMINAL'].map(activity)
  const all = { coding: true, browsing: true, music: true }
  expect(deskLayers(rows)).toEqual(all)
  expect(deskLayers(rows.reverse())).toEqual(all)
})

it('clears missing layers on each snapshot', () => {
  expect(deskLayers(['EDGE', 'CODEX'].map(activity))).toEqual({ coding: true, browsing: true, music: false })
  expect(deskLayers([activity('MUSIC')])).toEqual({ coding: false, browsing: false, music: true })
  expect(deskLayers([activity('WECHAT')])).toEqual({ coding: false, browsing: false, music: false })
})

it('drops stale activities and clears all layers after a missed heartbeat', () => {
  const now = 1800000000
  const activities = ['CHROME', 'CODEX'].map((type, i) => ({
    ...activity(type), lastActiveAt: new Date((now - i * 300) * 1000).toISOString(),
  }))
  const snapshot = { checkedAt: now, activities }
  expect(recentDesk(snapshot, now).layers).toEqual({ browsing: true, coding: false, music: false })
  expect(recentDesk(snapshot, now + 180)).toMatchObject({ online: false, items: [] })
})
