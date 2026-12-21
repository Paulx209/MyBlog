import { expect, it } from 'vitest'
import { buildTrail } from './activityTrail'
import { journalDate, journalIndex, newestFirst, minutesFor, summaryVersions } from './journal'
import { journalSummaries } from '@/config/journalSummaries'
import type { PostSummaryResponse } from './api'
import { articleMarkdown } from './sideNotes'

const sample:PostSummaryResponse[] = [1,2,3].map(id => ({
  id, title:'文章'+id, slug:'post-'+id, publishedAt:'202'+id+'-08-09T23:00:00', status:'PUBLISHED',
  category:id===2 ? null : {id:1,slug:'java',name:'Java',postCount:2},
}))
it('includes the lead exactly once across home, category and chronological views', () => {
  const posts = newestFirst(sample)
  const home = journalIndex(posts,undefined,false,true)
  expect(home.lead?.id).toBe(3)
  expect(home.rows.map(p=>p.id)).toEqual([2,1])
  expect(home.categories.map(c=>c.count)).toEqual([3,2,1])
  for (const view of [true,false]) {
    const filtered = journalIndex(posts,'java',true,view)
    expect(filtered.rows.map(p=>p.id)).toEqual([1,3])
    expect(Array.from(filtered.years.keys())).toEqual(['2021','2023'])
    expect(filtered.lead).toBeUndefined()
  }
  expect(sample[0].id).toBe(1)
})
it('offers complete homepage sentences from longest to shortest for matching summaries', () => {
  for (const [slug, { original, versions }] of Object.entries(journalSummaries)) {
    expect(summaryVersions({slug, summary:original})).toEqual(versions)
    expect(versions[0].length).toBeGreaterThan(versions[1].length)
    expect(versions[1].length).toBeGreaterThan(versions[2].length)
    for (const text of versions) expect(text).toMatch(/^[^。\n]+。$/)
  }
})
it('respects edited, new and blank summaries', () => {
  const slug = 'mysql-redis-consistency'
  expect(summaryVersions({slug, summary:' 改写后的摘要。 '})).toEqual(['改写后的摘要。'])
  expect(summaryVersions({slug:'new', summary:'新文章。'})).toEqual(['新文章。'])
  expect(summaryVersions({slug, summary:'  '})).toEqual([])
  expect(summaryVersions({slug, summary:null})).toEqual([])
})
it('uses Chinese civil dates and a minimum one minute estimate', () => {
  expect(journalDate(sample[0].publishedAt,true)).toBe('2021年8月9日')
  expect(minutesFor('Redis '.repeat(700))).toBe(2)
})
it('clips the previous day and the current partial minute and preserves gaps', () => {
  const trail=buildTrail([{start:5,end:18,category:'code'},{start:1430,end:1440,category:'other'}],
    [{start:1,end:4,category:'chat'},{start:12,end:21,category:'browse'}],15)
  expect(trail.slots.length).toBe(48)
  expect(trail.total).toBe(19)
  expect(trail.slots[0].minutes).toBe(3)
  expect(trail.slots[47].counts).toEqual({other:10,chat:3,browse:3})
})
it('rejects overlapping observations', () => {
  expect(()=>buildTrail([], [{start:0,end:15,category:'code'},{start:12,end:21,category:'browse'}],30)).toThrow()
})
it('keeps Chinese emphasis, footnotes and escaped raw html in the same renderer', () => {
  const html=articleMarkdown().render('示例**原子性（局部原子性）**。[^1]\n\n[^1]: 注解\n\n<script>alert(1)</script>')
  expect(html).toContain('<strong>原子性（局部原子性）</strong>')
  expect(html).toContain('footnote-ref')
  expect(html).not.toContain('<script>')
})
