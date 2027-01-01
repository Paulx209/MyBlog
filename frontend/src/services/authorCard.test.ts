import { describe, expect, it } from 'vitest'
import { activityName, blogDays, cardFestival, cardSky, durationText, weatherLabel } from './authorCard'

describe('author card', () => {
  it('only displays duration from measured heartbeats', () => {
    expect(durationText()).toBe('')
    expect(durationText(0)).toBe('')
    expect(durationText(60)).toBe('已持续 1 小时')
    expect(durationText(125)).toBe('已持续 2 小时 5 分钟')
  })
  it('counts calendar days in Beijing', () => {
    const now = new Date('2026-06-01T16:00:00Z')
    expect(blogDays('2026-06-01', now)).toBe(2)
    expect(blogDays('2026-06-03', now)).toBe(0)
    expect(blogDays(undefined, now)).toBe(0)
  })
  it('uses only the published app name or song', () => {
    expect(activityName({ type: 'CHROME', label: '作者正在使用: Chrome', music: false })).toBe('Chrome')
    expect(activityName({ type: 'IDEA', label: '作者正在使用 IDEA', music: false })).toBe('IntelliJ IDEA')
    expect(activityName({ type: 'MUSIC', label: '作者正在听音乐', music: true, detail: '晴天' })).toBe('晴天')
  })
  it('uses Beijing daylight and follows the weather when available', () => {
    const noon = new Date('2026-12-16T04:00:00Z')
    expect(cardSky(noon)).toEqual({ day: true, rain: false, snow: false })
    expect(cardSky(new Date('2026-12-16T15:00:00Z')).day).toBe(false)
    expect(cardSky(noon, { day: false, code: 85 })).toEqual({ day: false, rain: false, snow: true })
    expect(cardSky(noon, { day: true, code: 63 }).rain).toBe(true)
  })
  it('uses local Christmas and the first seven lunar days in Beijing', () => {
    expect(cardFestival(new Date('2026-12-24T16:00Z'))).toBe('christmas')
    expect(cardFestival(new Date('2026-02-17T00:00Z'))).toBe('spring')
    expect(cardFestival(new Date('2026-02-24T00:00Z'))).toBe('')
  })
  it('handles winter weather without inventing unknown conditions', () => {
    expect(weatherLabel(0)).toBe('晴')
    expect(weatherLabel(86)).toBe('阵雪')
    expect(weatherLabel(-1)).toBe('')
  })
})
