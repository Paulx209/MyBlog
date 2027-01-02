import type { ShortNoteResponse } from './api'

export const NOTE_LIMIT = 500
export const NOTE_WINDOW_SIZE = 9

export function noteLength(content: string) {
  return Array.from(content.trim()).length
}

export function isBriefNote(content: string) {
  return noteLength(content) <= 36 && !/^>|\n/.test(content)
}

export function noteArrowStep(event: KeyboardEvent) {
  if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return 0
  if (event.defaultPrevented || event.altKey || event.ctrlKey || event.metaKey || event.shiftKey || event.isComposing) return 0
  if (document.querySelector('dialog[open], [role="dialog"][aria-modal="true"]')) return 0
  if (event.target instanceof Element && event.target.closest('input, textarea, select, [contenteditable]')) return 0
  if (window.getSelection()?.type === 'Range') return 0
  return event.key === 'ArrowLeft' ? -1 : 1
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
  const size = Math.min(NOTE_WINDOW_SIZE, total)
  const start = Math.max(0, Math.min(index - Math.floor(size / 2), total - size))
  return Array.from({ length: size }, (_, offset) => start + offset)
}
