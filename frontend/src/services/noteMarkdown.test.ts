import { expect, it } from 'vitest'
import { renderNoteMarkdown } from './noteMarkdown'

it('groups short Chinese phrases only in cover text and keeps HTML escaped', () => {
  const note = '用得好，**开销**更小。\n[小记](/notes) `中文` <b>'
  const cover = renderNoteMarkdown(note, true)
  expect(cover).toContain('<span>用得好</span>，<strong><span>开销</span></strong>')
  expect(cover).toContain('<code>中文</code> &lt;b&gt;')
  expect(cover.replace(/<\/?span>/g, '')).toBe(renderNoteMarkdown(note))
})

it('renders inline emphasis with Chinese punctuation and keeps code literal', () => {
  expect(renderNoteMarkdown('今天**“读书”**也要 *慢一点*，`**原文** <b>`'))
    .toBe('<p>今天<strong>“读书”</strong>也要 <em>慢一点</em>，<code>**原文** &lt;b&gt;</code></p>')
})

it('keeps unmarked lines out of quotes and preserves whitespace', () => {
  expect(renderNoteMarkdown('第一行  留白\r\n\r\n> **引用**\n> 第二行\n正文\n  缩进'))
    .toBe('<p>第一行  留白<br><br></p><blockquote><strong>引用</strong><br>第二行</blockquote><p>正文<br>  缩进</p>')
  expect(renderNoteMarkdown('a > b\n# 不创建标题\n- 不创建列表'))
    .toBe('<p>a &gt; b<br># 不创建标题<br>- 不创建列表</p>')
})

it('renders external and local links without giving the new tab access to the opener', () => {
  const html = renderNoteMarkdown('[来源](https://example.org/?a=1&b=2) [站内](/notes)')
  expect(html).toContain('href="https://example.org/?a=1&amp;b=2"')
  expect(html).toContain('href="/notes"')
  expect(html.match(/target="_blank" rel="noopener noreferrer"/g)).toHaveLength(2)
})

it('escapes raw markup and excludes embedded media and unsafe schemes', () => {
  const html = renderNoteMarkdown('> <img src=x onerror=alert(1)>\n<script>alert(1)</script>\n![图片](https://example.org/a.png)')
  expect(html).not.toMatch(/<(?:img|script)\b/)
  expect(html).toContain('&lt;img')
  for (const url of ['javascript:alert(1)', 'data:text/html,x', 'file:///etc/hosts', '//example.org']) {
    expect(renderNoteMarkdown(`[链接](${url})`)).not.toContain('<a ')
  }
})
