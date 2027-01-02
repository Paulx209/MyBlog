import { afterEach, expect, it, vi } from 'vitest'

import { api } from './api'
import { isBriefNote, noteLength, notePositions, notePreviewLines, notesByDay, noteYears } from './shortNotes'

afterEach(() => vi.unstubAllGlobals())

it('counts the trimmed text in Unicode code points, preserving internal line breaks', () => {
  expect(noteLength('  \n　')).toBe(0)
  expect(noteLength(' 灵感\n🌱 ')).toBe(4)
  expect(noteLength('🌱'.repeat(500))).toBe(500)
})

it('enlarges short single lines on the cover and in focus mode, preserving quotes and explicit breaks', () => {
  expect(isBriefNote('🌱'.repeat(36))).toBe(true)
  expect(isBriefNote('字'.repeat(37))).toBe(false)
  expect(isBriefNote('> 引用')).toBe(false)
  expect(isBriefNote('第一行\n第二行')).toBe(false)
})

it('folds by rendered height without hiding short notes or offering to expand text that fits', () => {
  expect(notePreviewLines(100, 11, false)).toBe(0)
  expect(notePreviewLines(101, 6, false)).toBe(0)
  expect(notePreviewLines(115, 11, false)).toBe(5)
  expect(notePreviewLines(182, 9, true)).toBe(6)
  expect(notePreviewLines(200, 8, true)).toBe(0)
  expect(notePreviewLines(201, 7, true)).toBe(6)
  expect(notePreviewLines(201, 5, false)).toBe(0)
  expect(notePreviewLines(296, 12, false)).toBe(5)
})

it('keeps the server order and groups entries by Beijing date across pages', () => {
  const notes = ['2026-12-28T08:20:00', '2026-12-28T00:01:00', '2026-12-27T23:59:00']
    .map((publishedAt, index) => ({ id: 3 - index, content: '想法', publishedAt }))
  const days = notesByDay(notes)
  expect([...days.keys()]).toEqual(['2026-12-28', '2026-12-27'])
  expect(days.get('2026-12-28')).toEqual(notes.slice(0, 2))
})

it('counts notes rather than days and keeps the author’s year across midnight', () => {
  const notes = ['2026-01-01T09:21:00', '2026-01-01T00:01:00', '2025-12-31T23:59:00']
    .map((publishedAt, index) => ({ id: 20 - index, content: '随笔', publishedAt }))
  const years = noteYears(notes)
  expect(years.map(group => [group.year, group.count])).toEqual([['2026', 2], ['2025', 1]])
  expect(years[0].days.get('2026-01-01')).toEqual(notes.slice(0, 2))
  expect(noteYears([])).toEqual([])
})

it('keeps focus navigation within the loaded notes at either boundary', () => {
  expect(notePositions(0, 1)).toEqual([0])
  expect(notePositions(1, 3)).toEqual([0, 1, 2])
  expect(notePositions(0, 20)).toEqual([0, 1, 2, 3, 4, 5, 6, 7, 8])
  expect(notePositions(13, 20)).toEqual([9, 10, 11, 12, 13, 14, 15, 16, 17])
  expect(notePositions(19, 20)).toEqual([11, 12, 13, 14, 15, 16, 17, 18, 19])
})

it('uses the public cursor for pagination and the session and CSRF token for note mutations', async () => {
  const fetchMock = vi.fn(async (_path: string, _init: RequestInit) => new Response('{}'))
  vi.stubGlobal('fetch', fetchMock)
  vi.stubGlobal('document', { cookie: 'XSRF-TOKEN=note-test' })
  await api.publicNotes()
  await api.publicNotes(7)
  await api.publishNote('第一行\n第二行')
  await api.updateNote(9, '修改')
  await api.deleteNote(9)
  expect(fetchMock.mock.calls.map(([path, init]) => [path, init.method ?? 'GET'])).toEqual([
    ['/api/notes', 'GET'], ['/api/notes?before=7', 'GET'],
    ['/api/admin/notes', 'POST'], ['/api/admin/notes/9', 'PUT'], ['/api/admin/notes/9', 'DELETE'],
  ])
  for (const [, init] of fetchMock.mock.calls.slice(2)) {
    expect(init.credentials).toBe('include')
    expect(new Headers(init.headers).get('X-XSRF-TOKEN')).toBe('note-test')
  }
  expect(fetchMock.mock.calls[2][1].body).toBe(JSON.stringify({ content: '第一行\n第二行' }))
})
