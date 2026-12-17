import { scenes, type Scene } from './keepsakes'

const pigments = {
  dawn: ['#a695b1', '#ffdeae', '#fff6cc', '#85687c', '#383652', '#c07459'],
  day: ['#579ebe', '#e2efd9', '#ffefb2', '#618677', '#193e49', '#b74f34'],
  dusk: ['#9a5662', '#ffb568', '#ffea9c', '#97515a', '#43283c', '#c9553c'],
  night: ['#132042', '#547797', '#ffe5a6', '#33496a', '#111d36', '#673b42'],
}
const wishes = {
  dawn: '早安，今天也给好奇心留一点时间。',
  day: '很高兴在互联网的这个角落遇见你。',
  dusk: '今天的晚霞，分给远方的你一半。',
  night: '夜深了，愿今天的难题明早有解。',
}

// Draw and download the same print, without loading cross-origin artwork or personal data.
export function paintPostcard(canvas: HTMLCanvasElement, scene: Scene, date: string, address: string) {
  const context = canvas.getContext('2d')
  if (!context) return
  const c = context
  canvas.width = 1680
  canvas.height = 1080
  c.scale(2, 2)
  const [sky, haze, sun, ridge, ink, red] = pigments[scene]
  let seed = 51
  const random = () => ((seed = seed * 16807 % 2147483647) / 2147483647)
  function rect(color: string, x: number, y: number, w: number, h: number) {
    c.fillStyle = color
    c.fillRect(x, y, w, h)
  }
  function disk(color: string, x: number, y: number, r: number) {
    c.fillStyle = color
    c.beginPath()
    c.arc(x, y, r, 0, Math.PI * 2)
    c.fill()
  }
  rect('#fff8e8', 0, 0, 840, 540)
  c.save()
  c.translate(20, 20)
  c.beginPath()
  c.rect(0, 0, 800, 334)
  c.clip()
  const gradient = c.createLinearGradient(0, 0, 0, 270)
  gradient.addColorStop(0, sky)
  gradient.addColorStop(1, haze)
  c.fillStyle = gradient
  c.fillRect(0, 0, 800, 334)
  const night = scene === 'night'
  const x = scene === 'dawn' ? 612 : 200
  const y = scene === 'day' || night ? 96 : 169
  disk(sun + '21', x, y, 78)
  disk(sun + '35', x, y, 60)
  disk(sun, x, y, 47)
  if (night) {
    for (let i = 0; i < 145; i++) disk('#fffbe2be', random() * 800, random() * 205, random() * 1.4)
  } else {
    for (let i = 0; i < 22; i++) rect('#fffbe455', random() * 800 - 50, random() * 178 + 32, random() * 157, random() * 3 + .5)
    c.strokeStyle = ink
    c.lineWidth = 1.8
    for (let i = 0; i < 6; i++) {
      c.save()
      c.translate(530 + random() * 145, 58 + random() * 75)
      c.rotate(random() * .6 - .3)
      c.stroke(new Path2D('M-9 0Q-4 -2 0 4Q4 -2 9 0'))
      c.restore()
    }
  }
  for (let j = 0; j < 4; j++) {
    c.globalAlpha = .26 + j * .16
    c.fillStyle = ridge
    c.beginPath()
    c.moveTo(-5, 340)
    for (let i = -5; i <= 806; i += 4) {
      c.lineTo(i, 198 + j * 22 + 26 * Math.sin(i / 127 + j) + 18 * Math.cos(i / 60 - j) + random() * 4)
    }
    c.lineTo(810, 340)
    c.fill()
  }
  c.globalAlpha = 1
  // Three receding rings of eaves with a gilded finial.
  c.save()
  c.translate(400, 0)
  rect(ink, -2, 37, 4, 34)
  disk('#f9c675', 0, 49, 6)
  for (let tier = 0; tier < 3; tier++) {
    const top = 61 + tier * 57
    const width = 90 + tier * 27
    const wall = width * .77
    rect(red, -wall, top + 44, wall * 2, 61)
    for (let i = -5; i <= 5; i++) {
      const column = i * wall / 5
      rect(ink, column - 3, top + 44, 6, 61)
      rect(sun, column - 2, top + 63, 4, 4)
      if (tier === 2 && i < 5) rect(night ? '#ffce75' : '#f9d698', column + 6, top + 76, wall / 5 - 12, 18)
    }
    c.beginPath()
    c.moveTo(-width, top + 44)
    c.quadraticCurveTo(-width * .33, top + 32, 0, top - 4)
    c.quadraticCurveTo(width * .33, top + 32, width, top + 44)
    c.quadraticCurveTo(0, top + 63, -width, top + 44)
    c.fillStyle = ink
    c.fill()
    c.strokeStyle = '#f5cd87'
    c.lineWidth = 2
    c.stroke()
    rect(ink, -wall - 4, top + 51, 2 * wall + 8, 8)
    rect('#e6b256', -18, top + 52, 36, 9)
  }
  for (let i = 0; i < 4; i++) {
    const w = 143 + i * 35
    rect(haze, -w, 271 + i * 17, w * 2, 18)
    rect(ink, -w, 277 + i * 17, w * 2, 5)
    for (let p = -w; p < w; p += 15) rect(ink, p, 268 + i * 17, 3, 11)
    rect(ridge, -30 - 5 * i, 271 + i * 17, 60 + 10 * i, 15)
  }
  c.restore()
  for (const side of [0, 800]) {
    for (let i = 0; i < 110; i++) {
      const u = random() * 245
      disk(ink, Math.abs(side - u), 201 + u * .55 + random() * 110, random() * 34 + 15)
    }
  }
  for (let i = 0; i < 23000; i++) rect(i % 2 ? '#ffefcf22' : '#160e2120', random() * 800, random() * 334, 1, 1)
  c.restore()
  c.fillStyle = '#293936'
  c.font = 'bold 14px Consolas, monospace'
  c.fillText('B E I J I N G    /    北京 · ' + scenes[scene], 43, 398)
  c.font = '24px KaiTi, STKaiti, serif'
  c.fillText(wishes[scene], 42, 448, 540)
  c.font = '15px Consolas, monospace'
  c.fillText(address, 43, 502, 365)
  c.font = 'italic 36px Caveat, Georgia, serif'
  c.fillText('etge', 465, 503)
  c.save()
  c.translate(697, 428)
  c.rotate(-.19)
  c.strokeStyle = c.fillStyle = '#ab4535'
  c.lineWidth = 2.3
  for (const r of [67, 59]) {
    c.beginPath()
    c.arc(0, 0, r, 0, Math.PI * 2)
    c.stroke()
  }
  c.textAlign = 'center'
  c.font = 'bold 17px Georgia, serif'
  c.fillText('北  京', 0, -25)
  c.fillText('✦', 0, 41)
  c.font = 'bold 15px Consolas, monospace'
  c.fillText(date.replaceAll('-', '.'), 0, 6)
  for (let i = -1; i <= 1; i += 2) rect('#ab4535', -55, 15 * i, 110, 1.5)
  c.restore()
}
