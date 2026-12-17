import type { PostSummaryResponse } from '@/services/api'

export function formatDate(value?: string | null) {
  if (!value) {
    return '未发布'
  }

  return new Intl.DateTimeFormat('zh-CN', {
    month: '2-digit',
    day: '2-digit',
  }).format(new Date(value))
}

export function formatFullDate(value?: string | null) {
  if (!value) {
    return '未发布'
  }

  return new Intl.DateTimeFormat('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(new Date(value))
}

export function readingMinutes(content?: string | null) {
  const length = content?.replace(/\s+/g, '').length || 0
  return Math.max(1, Math.ceil(length / 500))
}

export function postDate(post: PostSummaryResponse) {
  return post.publishedAt || post.createdAt
}

// v1 图库在上传时已打乱顺序。固定容量和编号，避免刷新或调整文章排序时换图。
const COVER_LIBRARY_URL = 'https://etge209.bj.bcebos.com/blog-images/blog-covers/v1'
const COVER_COUNT = 50

type PostCover = Pick<PostSummaryResponse, 'id' | 'coverUrl'>

export function articleCoverUrl(post: PostCover) {
  const custom = post.coverUrl?.trim()
  if (custom) {
    return custom
  }
  const number = (post.id % COVER_COUNT) + 1
  return `${COVER_LIBRARY_URL}/${String(number).padStart(3, '0')}.webp`
}

export function coverFor(post: PostCover) {
  const source = articleCoverUrl(post)
  try {
    const url = new URL(source)
    if (url.hostname === 'images.unsplash.com') {
      url.searchParams.set('auto', 'format')
      url.searchParams.set('fit', 'crop')
      url.searchParams.set('w', '480')
      url.searchParams.set('q', '76')
    }
    return url.toString()
  } catch {
    return source
  }
}
