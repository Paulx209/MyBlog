import type { PostSummaryResponse } from './api'
import { journalSummaries } from '@/config/journalSummaries'
import { HOME_PINNED_POST_SLUG } from '@/config/site'

export function summaryVersions(post: Pick<PostSummaryResponse, 'slug' | 'summary'>): readonly string[] {
  const summary = post.summary?.trim()
  if (!summary) return []
  const captions = journalSummaries[post.slug]
  return captions?.original === summary ? captions.versions : [summary]
}

export function journalDate(value?: string | null, year = false) {
  const parts = /^(\d{4})-(\d{2})-(\d{2})/.exec(value || '')
  if (!parts) return '未发布'
  return (year ? parts[1] + '年' : '') + Number(parts[2]) + '月' + Number(parts[3]) + '日'
}

export function minutesFor(markdown: string) {
  return Math.max(1, Math.round((markdown.match(/[\u4e00-\u9fff]|[a-zA-Z0-9]+/g) || []).length / 350))
}

export function newestFirst(posts: PostSummaryResponse[]) {
  return [...posts].sort((a,b) => (b.publishedAt || '').localeCompare(a.publishedAt || '') || b.id - a.id)
}

export function journalIndex(posts: PostSummaryResponse[], category: unknown, ascending: boolean, journal: boolean) {
  const choices = new Map<string,{name:string,slug:string,count:number}>()
  const slug = (p:PostSummaryResponse) => p.category?.slug || 'uncategorized'
  for (const post of posts) {
    const key = slug(post)
    const option = choices.get(key) || {slug:key, name:post.category?.name || '未分类', count:0}
    option.count++
    choices.set(key,option)
  }
  const categories = [{name:'全部分类',slug:'',count:posts.length}, ...choices.values()]
  const filter = categories.find(c => c.slug === category) || categories[0]
  const lead = journal && !filter.slug ? posts.find(p => p.slug === HOME_PINNED_POST_SLUG) : undefined
  const rows = posts.filter(p => p !== lead && (!filter.slug || filter.slug === slug(p)))
  if (ascending) rows.reverse()
  const years = new Map<string,PostSummaryResponse[]>()
  for (const post of rows) {
    const year = post.publishedAt?.slice(0,4) || '未注明'
    if (!years.has(year)) years.set(year,[])
    years.get(year)!.push(post)
  }
  return {categories, filter, lead, rows, years}
}
