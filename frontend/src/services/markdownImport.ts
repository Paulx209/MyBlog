import { parseDocument } from 'yaml'

import type { CategoryResponse, TagResponse } from '@/services/api'
import { slugify } from '@/services/slug'

export const MARKDOWN_IMPORT_MAX_BYTES = 2 * 1024 * 1024

const FRONT_MATTER_DELIMITER = '---'
const SUPPORTED_EXTENSIONS = /\.(?:md|markdown)$/i
const MARKDOWN_IMAGE_PATTERN = /!\[[^\]]*]\((?:<([^>]+)>|([^\s)]+))(?:\s+["'][^"']*["'])?\)/g
const KNOWN_FRONT_MATTER_FIELDS = new Set([
  'title',
  'slug',
  'summary',
  'description',
  'excerpt',
  'coverurl',
  'cover',
  'image',
  'category',
  'categories',
  'tag',
  'tags',
  'status',
  'draft',
  'date',
  'publishdate',
  'publishedat',
])

type MarkdownImportErrorCode =
  | 'EMPTY_FILE'
  | 'FILE_TOO_LARGE'
  | 'INVALID_ENCODING'
  | 'INVALID_FILE_TYPE'
  | 'INVALID_FRONT_MATTER'
  | 'INVALID_METADATA'
  | 'MISSING_FRONT_MATTER_DELIMITER'
  | 'MISSING_MARKDOWN_BODY'

export interface MarkdownImportFile {
  name: string
  size: number
  type: string
  arrayBuffer(): Promise<ArrayBuffer>
}

export interface MarkdownImportDraft {
  title: string
  slug: string
  summary: string
  contentMarkdown: string
  coverUrl: string
  categoryId: number | null
  tagIds: number[]
}

export interface MarkdownImportWarning {
  code: 'IGNORED_PUBLISHING_FIELDS' | 'LOCAL_IMAGES' | 'MULTIPLE_CATEGORIES' | 'UNKNOWN_CATEGORY' | 'UNKNOWN_FIELDS' | 'UNKNOWN_TAGS'
  message: string
}

export interface MarkdownImportResult {
  draft: MarkdownImportDraft
  warnings: MarkdownImportWarning[]
}

export interface MarkdownImportContext {
  categories: CategoryResponse[]
  tags: TagResponse[]
}

export class MarkdownImportError extends Error {
  code: MarkdownImportErrorCode

  constructor(code: MarkdownImportErrorCode, message: string) {
    super(message)
    this.name = 'MarkdownImportError'
    this.code = code
  }
}

export function validateMarkdownImportFile(file: Pick<MarkdownImportFile, 'name' | 'size' | 'type'>) {
  const hasSupportedExtension = SUPPORTED_EXTENSIONS.test(file.name)
  const hasSupportedMimeType = file.type.toLowerCase() === 'text/markdown'
  if (!hasSupportedExtension && !hasSupportedMimeType) {
    throw new MarkdownImportError('INVALID_FILE_TYPE', '请选择 .md 或 .markdown 文件。')
  }
  if (file.size === 0) {
    throw new MarkdownImportError('EMPTY_FILE', 'Markdown 文件为空，请选择包含正文的文件。')
  }
  if (file.size > MARKDOWN_IMPORT_MAX_BYTES) {
    throw new MarkdownImportError('FILE_TOO_LARGE', 'Markdown 文件不能超过 2 MB。')
  }
}

export async function importMarkdownFile(file: MarkdownImportFile, context: MarkdownImportContext) {
  validateMarkdownImportFile(file)

  let source = ''
  try {
    const bytes = await file.arrayBuffer()
    source = new TextDecoder('utf-8', { fatal: true }).decode(bytes)
  } catch {
    throw new MarkdownImportError('INVALID_ENCODING', '无法按 UTF-8 读取该文件，请转换编码后重试。')
  }

  return parseMarkdownArticle(source, file.name, context)
}

export function parseMarkdownArticle(source: string, fileName: string, context: MarkdownImportContext): MarkdownImportResult {
  const normalizedSource = source.replace(/^\uFEFF/, '')
  if (!normalizedSource.trim()) {
    throw new MarkdownImportError('EMPTY_FILE', 'Markdown 文件为空，请选择包含正文的文件。')
  }

  const separated = separateFrontMatter(normalizedSource)
  const contentMarkdown = separated.content.trimStart()
  if (!contentMarkdown.trim()) {
    throw new MarkdownImportError('MISSING_MARKDOWN_BODY', 'Front Matter 后没有 Markdown 正文。')
  }

  const metadata = separated.metadata
  const normalizedMetadata = normalizeMetadata(metadata)
  const warnings: MarkdownImportWarning[] = []
  const fallbackTitle = extractFirstHeading(contentMarkdown) || fileBaseName(fileName) || '未命名文章'
  const title = firstScalar(normalizedMetadata, ['title']) || fallbackTitle
  const slug = slugify(firstScalar(normalizedMetadata, ['slug']) || title) || slugify(fileBaseName(fileName)) || 'untitled'
  const summary = firstScalar(normalizedMetadata, ['summary', 'description', 'excerpt'])
  const coverUrl = firstScalar(normalizedMetadata, ['coverurl', 'cover', 'image'])
  assertMetadataLength(title, '标题', 180)
  assertMetadataLength(slug, 'Slug', 220)
  assertMetadataLength(summary, '摘要', 500)
  assertMetadataLength(coverUrl, '封面图 URL', 500)

  const categoryNames = uniqueNames(firstList(normalizedMetadata, ['category', 'categories']))
  const categoryMatch = firstTaxonomyMatch(categoryNames, context.categories)
  if (categoryNames.length > 1) {
    warnings.push({
      code: 'MULTIPLE_CATEGORIES',
      message: categoryMatch
        ? `导入文件包含多个分类，本站仅使用第一个匹配项：${categoryMatch.name}。`
        : '导入文件包含多个分类，但本站仅支持单分类，请在发布前手动选择。',
    })
  }
  const unmatchedCategories = unmatchedTaxonomies(categoryNames, context.categories)
  if (unmatchedCategories.length > 0) {
    warnings.push({
      code: 'UNKNOWN_CATEGORY',
      message: `未匹配分类：${unmatchedCategories.join('、')}，请在发布前手动选择。`,
    })
  }

  const tagNames = uniqueNames(firstList(normalizedMetadata, ['tags', 'tag']))
  const matchedTags = tagNames
    .map((name) => taxonomyMatch(name, context.tags))
    .filter((tag): tag is TagResponse => Boolean(tag))
  const tagIds = [...new Set(matchedTags.map((tag) => tag.id))]
  const unmatchedTags = unmatchedTaxonomies(tagNames, context.tags)
  if (unmatchedTags.length > 0) {
    warnings.push({
      code: 'UNKNOWN_TAGS',
      message: `未匹配标签：${unmatchedTags.join('、')}，导入不会自动创建标签。`,
    })
  }

  const localImages = findLocalImageReferences(contentMarkdown)
  if (localImages.length > 0) {
    warnings.push({
      code: 'LOCAL_IMAGES',
      message: `发现 ${localImages.length} 个本地图片引用，请上传图片后替换路径：${localImages.join('、')}`,
    })
  }

  const publishingFields = ['status', 'draft', 'date', 'publishdate', 'publishedat']
    .filter((field) => normalizedMetadata.has(field))
  if (publishingFields.length > 0) {
    warnings.push({
      code: 'IGNORED_PUBLISHING_FIELDS',
      message: `已忽略发布字段：${publishingFields.join('、')}，导入内容保持为草稿。`,
    })
  }

  const unknownFields = Object.keys(metadata).filter((field) => !KNOWN_FRONT_MATTER_FIELDS.has(field.toLowerCase()))
  if (unknownFields.length > 0) {
    warnings.push({
      code: 'UNKNOWN_FIELDS',
      message: `已忽略未识别字段：${unknownFields.join('、')}。`,
    })
  }

  return {
    draft: {
      title,
      slug,
      summary,
      contentMarkdown,
      coverUrl,
      categoryId: categoryMatch?.id ?? null,
      tagIds,
    },
    warnings,
  }
}

function separateFrontMatter(source: string): { content: string; metadata: Record<string, unknown> } {
  const firstLineEnd = source.indexOf('\n')
  const firstLine = (firstLineEnd >= 0 ? source.slice(0, firstLineEnd) : source).replace(/\r$/, '')
  if (firstLine !== FRONT_MATTER_DELIMITER) {
    return { content: source, metadata: {} }
  }

  const metadataStart = firstLineEnd + 1
  let lineStart = metadataStart
  let closingStart = -1
  let contentStart = -1
  while (lineStart <= source.length) {
    const lineEnd = source.indexOf('\n', lineStart)
    const currentEnd = lineEnd >= 0 ? lineEnd : source.length
    const line = source.slice(lineStart, currentEnd).replace(/\r$/, '')
    if (line.trim() === FRONT_MATTER_DELIMITER) {
      closingStart = lineStart
      contentStart = lineEnd >= 0 ? lineEnd + 1 : source.length
      break
    }
    if (lineEnd < 0) {
      break
    }
    lineStart = lineEnd + 1
  }
  if (closingStart < 0) {
    throw new MarkdownImportError('MISSING_FRONT_MATTER_DELIMITER', 'Front Matter 缺少结束分隔符 ---。')
  }

  const yamlSource = source.slice(metadataStart, closingStart).replace(/\r?\n$/, '')
  const document = parseDocument(yamlSource)
  if (document.errors.length > 0) {
    throw new MarkdownImportError('INVALID_FRONT_MATTER', `Front Matter 解析失败：${document.errors[0].message}`)
  }

  const parsed = document.toJS({ maxAliasCount: 20 })
  if (parsed == null) {
    return { content: source.slice(contentStart), metadata: {} }
  }
  if (typeof parsed !== 'object' || Array.isArray(parsed)) {
    throw new MarkdownImportError('INVALID_FRONT_MATTER', 'Front Matter 必须是字段和值组成的 YAML 对象。')
  }

  return {
    content: source.slice(contentStart),
    metadata: parsed as Record<string, unknown>,
  }
}

function normalizeMetadata(metadata: Record<string, unknown>) {
  return new Map(Object.entries(metadata).map(([key, value]) => [key.toLowerCase(), value]))
}

function firstScalar(metadata: Map<string, unknown>, aliases: string[]) {
  for (const alias of aliases) {
    const value = scalarValue(metadata.get(alias))
    if (value) {
      return value
    }
  }
  return ''
}

function firstList(metadata: Map<string, unknown>, aliases: string[]) {
  for (const alias of aliases) {
    if (!metadata.has(alias)) {
      continue
    }
    const values = listValue(metadata.get(alias))
    if (values.length > 0) {
      return values
    }
  }
  return []
}

function assertMetadataLength(value: string, label: string, maxLength: number) {
  if (value.length > maxLength) {
    throw new MarkdownImportError('INVALID_METADATA', `${label}不能超过 ${maxLength} 个字符。`)
  }
}

function scalarValue(value: unknown) {
  return typeof value === 'string' || typeof value === 'number' || typeof value === 'boolean'
    ? String(value).trim()
    : ''
}

function listValue(value: unknown) {
  if (Array.isArray(value)) {
    return value.map(scalarValue).filter(Boolean)
  }
  const scalar = scalarValue(value)
  return scalar ? scalar.split(/[,，]/).map((item) => item.trim()).filter(Boolean) : []
}

function firstTaxonomyMatch<T extends { name: string; slug: string }>(names: string[], items: T[]) {
  for (const name of names) {
    const matched = taxonomyMatch(name, items)
    if (matched) {
      return matched
    }
  }
  return null
}

function taxonomyMatch<T extends { name: string; slug: string }>(name: string, items: T[]) {
  const normalized = name.trim().toLowerCase()
  return items.find((item) => item.name.trim().toLowerCase() === normalized || item.slug.trim().toLowerCase() === normalized) ?? null
}

function unmatchedTaxonomies<T extends { name: string; slug: string }>(names: string[], items: T[]) {
  return [...new Set(names.filter((name) => !taxonomyMatch(name, items)))]
}

function uniqueNames(names: string[]) {
  const seen = new Set<string>()
  return names.filter((name) => {
    const normalized = name.toLowerCase()
    if (seen.has(normalized)) {
      return false
    }
    seen.add(normalized)
    return true
  })
}

function fileBaseName(fileName: string) {
  return fileName.replace(SUPPORTED_EXTENSIONS, '').trim()
}

function extractFirstHeading(markdown: string) {
  let fenced = false
  for (const line of markdown.split(/\r?\n/)) {
    if (/^\s*(```|~~~)/.test(line)) {
      fenced = !fenced
      continue
    }
    if (fenced) {
      continue
    }
    const match = line.match(/^\s*#\s+(.+?)\s*#*\s*$/)
    if (match) {
      return match[1]
        .replace(/\[([^\]]+)]\([^)]+\)/g, '$1')
        .replace(/[*_`~]/g, '')
        .trim()
    }
  }
  return ''
}

function findLocalImageReferences(markdown: string) {
  const references = new Set<string>()
  for (const match of markdown.matchAll(MARKDOWN_IMAGE_PATTERN)) {
    const value = (match[1] || match[2] || '').trim()
    if (value && isLocalImageReference(value)) {
      references.add(value)
    }
  }
  return [...references]
}

function isLocalImageReference(value: string) {
  if (/^(?:https?:|data:|blob:|#|\/\/)/i.test(value)) {
    return false
  }
  return !value.startsWith('/uploads/')
}
