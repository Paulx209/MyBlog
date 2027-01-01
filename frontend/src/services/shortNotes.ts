import type { ShortNoteResponse } from './api'

export const NOTE_LIMIT = 500

export function noteLength(content: string) {
  return Array.from(content.trim()).length
}

export function notePreviewLines(length: number, lines: number, mobile: boolean) {
  const preview = mobile ? 6 : 5
  const threshold = length > 200 ? preview : (mobile ? 8 : 6)
  return length > 100 && lines > threshold ? preview : 0
}

// The API supplies Beijing civil time. Keep the author's day even in a different time zone.
export function notesByDay(notes: ShortNoteResponse[]) {
  const days = new Map<string, ShortNoteResponse[]>()
  for (const note of notes) {
    const date = note.publishedAt.slice(0, 10)
    const entries = days.get(date) ?? []
    entries.push(note)
    days.set(date, entries)
  }
  return days
}

export function noteYears(notes: ShortNoteResponse[]) {
  const years = new Map<string, ShortNoteResponse[]>()
  for (const note of notes) {
    const year = note.publishedAt.slice(0, 4)
    const group = years.get(year) ?? []
    group.push(note)
    years.set(year, group)
  }
  return Array.from(years, ([year, entries]) => ({
    year, count: entries.length, days: notesByDay(entries),
  }))
}

// Keep the current note near the middle of a short row of progress dots.
export function notePositions(index: number, total: number) {
  const size = Math.min(9, total)
  const start = Math.max(0, Math.min(index - 4, total - size))
  return Array.from({ length: size }, (_, offset) => start + offset)
}
