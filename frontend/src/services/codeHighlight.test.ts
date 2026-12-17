import { describe, expect, it } from 'vitest'

import { highlightJson, highlightYaml } from '@/services/codeHighlight'

describe('highlightJson', () => {
  it('escapes script tags inside string values while keeping the tok-string class', () => {
    const html = highlightJson('{"msg": "<script>alert(1)</script>"}')

    expect(html).not.toContain('<script>')
    expect(html).toContain('&lt;script&gt;alert(1)&lt;/script&gt;')
    expect(html).toContain('<span class="tok-string">&lt;script&gt;alert(1)&lt;/script&gt;</span>')
  })

  it('assigns different classes to object keys and string values', () => {
    const html = highlightJson('{"name": "值"}')

    expect(html).toContain('<span class="tok-key">name</span>')
    expect(html).toContain('<span class="tok-string">值</span>')
    expect(html).not.toContain('<span class="tok-string">name</span>')
  })

  it('classifies numbers, booleans, and null with their own classes', () => {
    const html = highlightJson('{"a": -1.5, "b": true, "c": false, "d": null}')

    expect(html).toContain('<span class="tok-number">-1.5</span>')
    expect(html).toContain('<span class="tok-bool">true</span>')
    expect(html).toContain('<span class="tok-bool">false</span>')
    expect(html).toContain('<span class="tok-bool">null</span>')
  })

  it('preserves line count and indentation of nested JSON', () => {
    const source = '{\n  "outer": {\n    "inner": [1, 2],\n    "flag": true\n  }\n}'
    const html = highlightJson(source)

    expect(html.split('\n').length).toBe(source.split('\n').length)
    expect(unescapeHtml(stripTags(html))).toBe(source)
  })

  it('returns an empty string for empty JSON input without throwing', () => {
    expect(highlightJson('')).toBe('')
  })
})

describe('highlightYaml', () => {
  it('wraps a full comment line in tok-comment and keeps its indentation', () => {
    const html = highlightYaml('  # 配置说明')

    expect(html).toBe('  <span class="tok-comment"># 配置说明</span>')
  })

  it('recognizes Chinese key names as tok-key', () => {
    const html = highlightYaml('标题: 你好世界')

    expect(html).toContain('<span class="tok-key">标题</span>')
    expect(html).toContain('<span class="tok-punct">:</span>')
    expect(html).toContain('<span class="tok-string">你好世界</span>')
  })

  it('highlights list items and number scalars while keeping indentation', () => {
    const source = 'items:\n  - 42\n  - hello'
    const html = highlightYaml(source)
    const lines = html.split('\n')

    expect(lines.length).toBe(3)
    expect(lines[0]).toContain('<span class="tok-key">items</span>')
    expect(lines[1].startsWith('  <span class="tok-punct">-</span>')).toBe(true)
    expect(lines[1]).toContain('<span class="tok-number">42</span>')
    expect(lines[2]).toContain('<span class="tok-punct">-</span>')
    expect(lines[2]).toContain('<span class="tok-string">hello</span>')
  })

  it('escapes script tags inside quoted YAML values while keeping the tok-string class', () => {
    const html = highlightYaml('payload: "<script>alert(1)</script>"')

    expect(html).not.toContain('<script>')
    expect(html).toContain('<span class="tok-string">&lt;script&gt;alert(1)&lt;/script&gt;</span>')
  })

  it('classifies YAML boolean scalars as tok-bool', () => {
    const html = highlightYaml('enabled: true')

    expect(html).toContain('<span class="tok-bool">true</span>')
  })

  it('returns an empty string for empty YAML input without throwing', () => {
    expect(highlightYaml('')).toBe('')
  })
})

function stripTags(html: string): string {
  return html.replace(/<[^>]+>/g, '')
}

function unescapeHtml(text: string): string {
  return text
    .replace(/&quot;/g, '"')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&amp;/g, '&')
}
