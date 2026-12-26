import fenix from '@/assets/books/fenix.jpg'
import ddia from '@/assets/books/ddia.jpg'

export interface Book {
  title: string
  author: string
  cover: string
  width: number
  height: number
  thickness: number
}

export const books: Book[] = [
  // 机械工业出版社，2021 年版。https://book.douban.com/subject/35492898/
  { title: '凤凰架构', author: '周志明', cover: fenix, width: 1080, height: 1434, thickness: 12 },
  // 中国电力出版社，2018 年版。https://book.douban.com/subject/30329536/
  { title: '数据密集型应用系统设计', author: 'Martin Kleppmann', cover: ddia, width: 500, height: 652, thickness: 15 },
]
