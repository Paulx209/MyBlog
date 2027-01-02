import MarkdownIt from 'markdown-it'
import { chineseEmphasis } from './sideNotes'

// Keep the note grammar independent of article plugins, HTML and automatic links.
const md = new MarkdownIt('zero', { html: false })
  .enable(['emphasis', 'backticks', 'link', 'escape'])
chineseEmphasis(md)
const words = typeof Intl.Segmenter === 'function' ? new Intl.Segmenter('zh-CN', { granularity: 'word' }) : null
// Only group visible Han text on the cover. Leave Markdown syntax, links' URLs and code alone.
md.renderer.rules.text = (tokens, i, _options, env) => {
  const text = md.utils.escapeHtml(tokens[i].content)
  if (!env?.keepWords || !words) return text
  return text.replace(/\p{Script=Han}{2,}/gu, run => {
    if (run.length <= 5) return `<span>${run}</span>`
    return Array.from(words.segment(run), ({ segment }) =>
      segment.length > 1 && segment.length <= 5 ? `<span>${segment}</span>` : segment,
    ).join('')
  })
}

md.validateLink = url => /^(?:https?:\/\/|\/(?![\/\\])|#)/i.test(url)
md.renderer.rules.link_open = (tokens, i, options, _env, renderer) => {
  tokens[i].attrSet('target', '_blank')
  tokens[i].attrSet('rel', 'noopener noreferrer')
  return renderer.renderToken(tokens, i, options)
}

export function renderNoteMarkdown(source: string, keepWords = false): string {
  // Only marked lines belong to a quote. Preserve blank lines and whitespace in old notes.
  const blocks: { quote: boolean, lines: string[] }[] = []
  for (const line of source.split(/\r\n?|\n/)) {
    const quote = line.startsWith('>')
    if (blocks.at(-1)?.quote !== quote) blocks.push({ quote, lines: [] })
    blocks[blocks.length - 1].lines.push(md.renderInline(line.replace(/^> ?/, ''), { keepWords }))
  }
  return blocks.map(({ quote, lines }) => {
    const tag = quote ? 'blockquote' : 'p'
    const html = lines.join('<br>') + (lines.at(-1) === '' ? '<br>' : '')
    return `<${tag}>${html}</${tag}>`
  }).join('')
}
