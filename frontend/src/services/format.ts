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

export function coverFor(post?: Pick<PostSummaryResponse, 'coverUrl'> | null) {
  const source = post?.coverUrl
    || 'https://images.unsplash.com/photo-1499750310107-5fef28a66643?auto=format&fit=crop'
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
