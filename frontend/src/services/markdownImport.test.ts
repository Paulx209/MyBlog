import { describe, expect, it } from 'vitest'

import {
  MARKDOWN_IMPORT_MAX_BYTES,
  MarkdownImportError,
  importMarkdownFile,
  parseMarkdownArticle,
  validateMarkdownImportFile,
} from '@/services/markdownImport'

const context = {
  categories: [
    { id: 1, name: 'Java 手记', slug: 'java-notes', postCount: 2 },
  ],
  tags: [
    { id: 2, name: 'Vue', slug: 'vue', postCount: 1 },
    { id: 3, name: 'Spring Boot', slug: 'spring-boot', postCount: 1 },
  ],
}

describe('parseMarkdownArticle', () => {
  it('maps compatible front matter fields and reports non-destructive warnings', () => {
    const result = parseMarkdownArticle(`---
title: 导入测试
description: 这是摘要
image: https://example.com/cover.png
category: java-notes
tags:
  - Vue
  - unknown-tag
draft: false
customField: kept elsewhere
---
# 导入测试

![本地图片](./images/demo.png)
`, 'fallback.md', context)

    expect(result.draft).toEqual({
      title: '导入测试',
      slug: '导入测试',
      summary: '这是摘要',
      contentMarkdown: '# 导入测试\n\n![本地图片](./images/demo.png)\n',
      coverUrl: 'https://example.com/cover.png',
      categoryId: 1,
      tagIds: [2],
    })
    expect(result.warnings.map((warning) => warning.code)).toEqual([
      'UNKNOWN_TAGS',
      'LOCAL_IMAGES',
      'IGNORED_PUBLISHING_FIELDS',
      'UNKNOWN_FIELDS',
    ])
  })

  it('falls back to the first H1 and ignores headings inside code fences', () => {
    const result = parseMarkdownArticle(`\`\`\`markdown
# 不是标题
\`\`\`

# 真正标题

正文
`, 'fallback-name.md', context)

    expect(result.draft.title).toBe('真正标题')
    expect(result.draft.slug).toBe('真正标题')
    expect(result.draft.contentMarkdown).toContain('# 真正标题')
  })

  it('uses the filename when front matter and H1 are absent', () => {
    const result = parseMarkdownArticle('只有正文', 'my-imported-post.markdown', context)

    expect(result.draft.title).toBe('my-imported-post')
    expect(result.draft.slug).toBe('my-imported-post')
  })

  it('preserves body line endings and falls through empty aliases', () => {
    const result = parseMarkdownArticle('---\r\nsummary: ""\r\ndescription: 回退摘要\r\ntags: []\r\ntag: Vue\r\n---\r\n# 标题\r\n\r\n正文\r\n', 'post.md', context)

    expect(result.draft.summary).toBe('回退摘要')
    expect(result.draft.tagIds).toEqual([2])
    expect(result.draft.contentMarkdown).toBe('# 标题\r\n\r\n正文\r\n')
  })

  it('warns when an imported article contains multiple categories', () => {
    const result = parseMarkdownArticle(`---
categories:
  - unknown-category
  - Java 手记
---
# 多分类文章
`, 'categories.md', context)

    expect(result.draft.categoryId).toBe(1)
    expect(result.warnings.map((warning) => warning.code)).toEqual([
      'MULTIPLE_CATEGORIES',
      'UNKNOWN_CATEGORY',
    ])
  })

  it('rejects malformed or body-less front matter', () => {
    expect(() => parseMarkdownArticle('---\ntitle: [broken\n---\n正文', 'broken.md', context))
      .toThrow(MarkdownImportError)
    expect(() => parseMarkdownArticle('---\ntitle: only metadata\n---\n', 'empty.md', context))
      .toThrowError('Front Matter 后没有 Markdown 正文。')
    expect(() => parseMarkdownArticle('---\ntitle: missing end', 'broken.md', context))
      .toThrowError('Front Matter 缺少结束分隔符 ---。')
    expect(() => parseMarkdownArticle(`---\ntitle: ${'a'.repeat(181)}\n---\n正文`, 'long.md', context))
      .toThrowError('标题不能超过 180 个字符。')
  })
})

describe('validateMarkdownImportFile', () => {
  it('accepts Markdown extensions and rejects invalid files', () => {
    expect(() => validateMarkdownImportFile({ name: 'post.md', size: 12, type: '' })).not.toThrow()
    expect(() => validateMarkdownImportFile({ name: 'post.txt', size: 12, type: 'text/markdown' })).not.toThrow()
    expect(() => validateMarkdownImportFile({ name: 'post.txt', size: 12, type: 'text/plain' }))
      .toThrowError('请选择 .md 或 .markdown 文件。')
    expect(() => validateMarkdownImportFile({ name: 'post.md', size: 0, type: '' }))
      .toThrowError('Markdown 文件为空，请选择包含正文的文件。')
    expect(() => validateMarkdownImportFile({ name: 'post.md', size: MARKDOWN_IMPORT_MAX_BYTES + 1, type: '' }))
      .toThrowError('Markdown 文件不能超过 2 MB。')
  })

  it('rejects bytes that are not valid UTF-8', async () => {
    const invalidBytes = new Uint8Array([0xc3, 0x28])
    await expect(importMarkdownFile({
      name: 'invalid.md',
      size: invalidBytes.byteLength,
      type: 'text/markdown',
      arrayBuffer: async () => invalidBytes.buffer,
    }, context)).rejects.toThrowError('无法按 UTF-8 读取该文件，请转换编码后重试。')
  })
})
