import type { PresenceStatusResponse } from './api'

export const stickers = {
  hello: ['初见天坛', '第一次挥手'],
  dawn: ['北京清晨', '05:00 至 08:00 挥手'],
  dusk: ['日落时分', '17:00 至 19:00 挥手'],
  night: ['夜猫子', '23:00 至次日 05:00 挥手'],
  music: ['音乐同频', '作者在分享音乐时挥手'],
  code: ['一起写代码', '作者在使用编程工具时挥手'],
  read: ['书页之间', '读到五篇不同文章的末尾'],
  again: ['老朋友', '在三个不同的日子来访'],
} as const
export type Sticker = keyof typeof stickers
export type Scene = 'dawn' | 'day' | 'dusk' | 'night'
export const scenes: Record<Scene, string> = { dawn: '晨曦', day: '晴空', dusk: '晚霞', night: '月夜' }

interface Album {
  dates: string[]
  reads: number[]
  awards: Partial<Record<Sticker, string>>
  cards: Partial<Record<Scene, string>>
}
const key = 'etge-keepsakes-v1'
const empty = (): Album => ({ dates: [], reads: [], awards: {}, cards: {} })
let memory = empty()
let temporary = false

function isDate(value: unknown): value is string {
  return typeof value === 'string' && /^\d{4}-\d\d-\d\d$/.test(value)
}

export function album() {
  if (temporary) return memory
  const value = empty()
  try {
    const data = JSON.parse(localStorage.getItem(key) || '{}')
    if (Array.isArray(data?.dates)) value.dates = data.dates.filter(isDate).slice(0, 3)
    if (Array.isArray(data?.reads)) value.reads = data.reads.filter(Number.isSafeInteger).slice(0, 5)
    for (const name of Object.keys(stickers) as Sticker[]) {
      if (isDate(data?.awards?.[name])) value.awards[name] = data.awards[name]
    }
    for (const name of Object.keys(scenes) as Scene[]) {
      if (isDate(data?.cards?.[name])) value.cards[name] = data.cards[name]
    }
  } catch { return memory }
  return value
}

export const localOnly = () => temporary
export function clearAlbum() {
  memory = empty()
  try { localStorage.removeItem(key) } catch { temporary = true }
}
export function visit(event: 'wave' | 'read' | 'visit', now: Date, presence?: PresenceStatusResponse | null, postId?: number) {
  const beijing = new Date(now.getTime() + 8 * 3600000)
  const date = beijing.toISOString().slice(0, 10)
  const hour = beijing.getUTCHours()
  const scene: Scene = hour < 5 || hour >= 19 ? 'night' : hour < 8 ? 'dawn' : hour < 17 ? 'day' : 'dusk'
  const data = album()
  const earned: Sticker[] = []
  function award(id: Sticker) {
    if (data.awards[id]) return
    data.awards[id] = date
    earned.push(id)
  }
  if (data.dates.length < 3 && !data.dates.includes(date)) data.dates.push(date)
  if (data.dates.length === 3) award('again')
  if (event === 'read' && postId && !data.reads.includes(postId) && data.reads.length < 5) data.reads.push(postId)
  if (data.reads.length === 5) award('read')
  if (event === 'wave') {
    data.cards[scene] ??= date
    award('hello')
    if (scene === 'dawn' || scene === 'dusk') award(scene)
    if (hour >= 23 || hour < 5) award('night')
    if (presence?.online) {
      if (presence.activities.some(a => a.music)) award('music')
      if (presence.activities.some(a => ['IDEA', 'PYCHARM', 'WEBSTORM', 'VSCODE', 'CURSOR', 'CODEX'].includes(a.type))) award('code')
    }
  }
  memory = data
  try { localStorage.setItem(key, JSON.stringify(data)) } catch { temporary = true }
  return { scene, earned }
}
