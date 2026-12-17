import { describe, expect, it } from 'vitest'
import { articleMarkdown, insertSideNote } from './sideNotes'

describe('article side notes', () => {
  it('inserts at the cursor without colliding with existing notes', () => {
    const result = insertSideNote('CDC。[^1]\n\n[^1]: 已有注释', 3)
    expect(result.text).toBe('CDC[^2]。[^1]\n\n[^1]: 已有注释\n\n[^2]: 旁注内容')
    expect(result.text.slice(result.start)).toBe('旁注内容')
  })

  it('resolves repeated references and formats safe inline markup', () => {
    const html = articleMarkdown().render('A[^name] B[^name]\n\n[^name]: **CDC** `code` [资料](https://example.org)')
    expect(html.match(/class="footnote-item"/g)).toHaveLength(1)
    expect(html.match(/href="#fn1"/g)).toHaveLength(2)
    expect(html).toContain('<strong>CDC</strong> <code>code</code>')
    expect(html).toContain('href="https://example.org"')
  })

  it('does not execute raw HTML or interpret references inside code', () => {
    const html = articleMarkdown().render('A[^1] `B[^1]`\n\n[^1]: <script>alert(1)</script>')
    expect(html).toContain('&lt;script&gt;')
    expect(html).toContain('<code>B[^1]</code>')
    expect(html).not.toContain('<script>')
  })
})
