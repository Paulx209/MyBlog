import MarkdownIt from 'markdown-it'
import { chineseEmphasis } from './sideNotes'

// Keep the note grammar independent of article plugins, HTML and automatic links.
const md = new MarkdownIt('zero', { html: false })
  .enable(['emphasis', 'backticks', 'link', 'escape'])
chineseEmphasis(md)
md.validateLink = url => /^(?:https?:\/\/|\/(?![\/\\])|#)/i.test(url)
md.renderer.rules.link_open = (tokens, i, options, _env, renderer) => {
  tokens[i].attrSet('target', '_blank')
  tokens[i].attrSet('rel', 'noopener noreferrer')
  return renderer.renderToken(tokens, i, options)
}

export function renderNoteMarkdown(source: string): string {
  // Only marked lines belong to a quote. Preserve blank lines and whitespace in old notes.
  const blocks: { quote: boolean, lines: string[] }[] = []
  for (const line of source.split(/\r\n?|\n/)) {
    const quote = line.startsWith('>')
    if (blocks.at(-1)?.quote !== quote) blocks.push({ quote, lines: [] })
    blocks[blocks.length - 1].lines.push(md.renderInline(line.replace(/^> ?/, '')))
  }
  return blocks.map(({ quote, lines }) => {
    const tag = quote ? 'blockquote' : 'p'
    const html = lines.join('<br>') + (lines.at(-1) === '' ? '<br>' : '')
    return `<${tag}>${html}</${tag}>`
  }).join('')
}
