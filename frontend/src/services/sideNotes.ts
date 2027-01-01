import MarkdownIt from 'markdown-it'
import footnote from 'markdown-it-footnote'

// In Chinese, closing punctuation often touches the next character directly.
// Adjust emphasis tokens only. Code, literal asterisks and source text stay intact.
export function chineseEmphasis(parser: MarkdownIt) {
  parser.inline.ruler2.before('balance_pairs', 'cjk_strong', state => {
    const {delimiters, tokens} = state
    for (let i=0; i<delimiters.length-1; i++) {
      const a=delimiters[i], b=delimiters[i+1]
      if (a.marker!==42 || a.length!==2 || b.token!==a.token+1) continue
      const left=tokens[a.token-1], right=tokens[b.token+1]
      const before=left?.content || '', after=right?.content || ''
      if (/\p{Script=Han}$/u.test(before) && (right?.type==='code_inline' || /^[“（，。]/u.test(after))) {
        a.open=b.open=true
      }
      if ((/[。？！：，、；”）]$/u.test(before) || left?.type==='code_inline') && /^[\p{Script=Han}a-zA-Z0-9]/u.test(after)) {
        a.close=b.close=true
      }
      i++
    }
    return true
  })
}

export function articleMarkdown() {
  const md = new MarkdownIt({ html: false, linkify: true, breaks: true }).use(footnote)
  chineseEmphasis(md)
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
