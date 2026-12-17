export interface Book {
  title: string
  author: string
  color: string
  ink: string
  foil: string
  height: number
  width: number
  cover?: string
}

// In display order. Without an image the binding uses the generated geometric cover.
export const books: Book[] = [
  { title: '深入理解 Java 虚拟机', author: '周志明', color: '#304944', ink: '#fff7d9', foil: '#eac987', height: 93, width: 45 },
  { title: 'Java 并发编程实战', author: 'Brian Goetz 等', color: '#b14f37', ink: '#fff4da', foil: '#ffca83', height: 89, width: 40 },
  { title: 'Effective Java', author: 'Joshua Bloch', color: '#e3d8b8', ink: '#352d26', foil: '#994130', height: 84, width: 37 },
  { title: 'Spring 源码深度解析', author: '郝佳', color: '#78895e', ink: '#fffbe5', foil: '#f7e0a3', height: 96, width: 46 },
  { title: '重构', author: 'Martin Fowler', color: '#ebbc58', ink: '#332a22', foil: '#83412b', height: 86, width: 44 },
  { title: '设计模式', author: 'Erich Gamma 等', color: '#283c52', ink: '#faf3d3', foil: '#94cbcd', height: 91, width: 41 },
  { title: '数据密集型应用系统设计', author: 'Martin Kleppmann', color: '#742e3f', ink: '#fff0cb', foil: '#ecbc83', height: 98, width: 54 },
  { title: 'Redis 设计与实现', author: '黄健宏', color: '#d6c3a2', ink: '#502e28', foil: '#a73139', height: 82, width: 39 },
  { title: '高性能 MySQL', author: 'Baron Schwartz 等', color: '#255462', ink: '#ffedcb', foil: '#a1d5c5', height: 92, width: 51 },
  { title: '深入理解计算机系统', author: 'Randal E. Bryant 等', color: '#b46039', ink: '#fff4e0', foil: '#ffe199', height: 97, width: 53 },
  { title: '计算机网络', author: '谢希仁', color: '#53667c', ink: '#fff6ed', foil: '#f0cc9b', height: 90, width: 42 },
  { title: '算法', author: 'Robert Sedgewick 等', color: '#efe5ce', ink: '#272824', foil: '#aa4132', height: 93, width: 50 },
]
