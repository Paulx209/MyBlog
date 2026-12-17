import MarkdownIt from 'markdown-it'
import footnote from 'markdown-it-footnote'

export function articleMarkdown() {
  const md = new MarkdownIt({ html: false, linkify: true, breaks: true }).use(footnote)
  md.renderer.rules.footnote_caption = (tokens, i) => String(Number(tokens[i].meta.id) + 1)
  return md
}

export function insertSideNote(source: string, cursor: number) {
  const used = new Set(Array.from(source.matchAll(/\[\^(\d+)\]/g), match => match[1]))
  let n = 1
  while (used.has(String(n))) n++
  const ref = `[^${n}]`
  const prefix = source.slice(0, cursor) + ref + source.slice(cursor) + '\n\n' + ref + ': '
  return { text: prefix + '旁注内容', start: prefix.length }
}
