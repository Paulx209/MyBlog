export const WAVE_INTERVAL_MS = 46
const POINTER_RANGE_SQUARED = 16800
const MAX_SWELL = 9
const MAX_PIXELS = 2_600_000

// A small displacement map for the note's magnifier. Red and green encode
// horizontal and vertical shifts. Both fade to neutral at the perimeter.
export function createLensMap() {
  const map = document.createElement('canvas')
  map.width = map.height = 64
  const context = map.getContext('2d')
  if (!context) return
  const pixels = context.createImageData(64, 64)
  for (let i = 0; i < 64 * 64; i++) {
    const x = (i % 64 - 31.5) / 32
    const y = (Math.floor(i / 64) - 31.5) / 32
    const strength = 400 * Math.max(0, 1 - x * x - y * y) ** 2
    pixels.data.set([128 - x * strength, 128 - y * strength, 0, 255], i * 4)
  }
  context.putImageData(pixels, 0, 0)
  return map.toDataURL()
}

export function createDotRenderer(canvas: HTMLCanvasElement, w: number, h: number) {
  const ctx = canvas.getContext('2d')
  if (!ctx || !w || !h) return

  // A small mask is sufficient: only the center of each dot is sampled.
  const step = Math.max(3.4, Math.min(8, w / 184), Math.sqrt(w * h / 37000))
  const mask = document.createElement('canvas')
  const columns = Math.round(w / step), rows = Math.round(h / step)
  mask.width = columns * 3
  mask.height = rows * 3
  const ink = mask.getContext('2d', { willReadFrequently: true })
  if (!ink) return
  ink.font = '900 300px "Arial Black", Arial, sans-serif'
  const m = ink.measureText('etge')
  const letterHeight = m.actualBoundingBoxAscent + m.actualBoundingBoxDescent
  const scale = Math.min(w * .82 / m.width, h * (h < 500 ? .35 : .4) / letterHeight, 1050 / m.width)
  ink.scale(3 / step, 3 / step)
  ink.translate(w / 2, h * (h < 500 ? .305 : .385))
  ink.scale(scale, scale)
  ink.fillText('etge', -m.width / 2, (m.actualBoundingBoxAscent - m.actualBoundingBoxDescent) / 2)
  const data = ink.getImageData(0, 0, mask.width, mask.height).data
  const weights = new Float32Array(columns * rows)
  for (let col = 0; col < columns; col++) {
    for (let row = 0; row < rows; row++) {
      weights[col * rows + row] = data[((row * 3 + 1) * mask.width + col * 3 + 1) * 4 + 3] / 255
    }
  }

  // Bound the backing store on high-DPI monitors. Rasterize into one reusable frame
  // instead of sending thousands of overlapping arc paths to the browser each tick.
  const dpr = Math.min(devicePixelRatio, 2, Math.sqrt(MAX_PIXELS / (w * h)))
  const width = Math.round(w * dpr)
  const height = Math.round(h * dpr)
  canvas.width = width
  canvas.height = height
  const image = ctx.createImageData(width, height)
  const pixels = new Uint32Array(image.data.buffer)
  // Pack the current CSS ink at each opacity, using the native ImageData byte order.
  const shades = new Uint32Array(256)
  let previous = ''
  const setColor = (color: string) => {
    if (previous === color) return
    previous = color
    mask.width = 1
    mask.height = 1
    ink.fillStyle = color
    ink.fillRect(0, 0, 1, 1)
    const rgba = ink.getImageData(0, 0, 1, 1).data
    const pixel = new Uint32Array(rgba.buffer)
    for (let i = 0; i < 256; i++) {
      rgba[3] = i
      shades[i] = pixel[0]
    }
  }

  function dot(x: number, y: number, radius: number) {
    const r = radius + .5
    const left = Math.max(0, Math.ceil(x - r)), right = Math.min(width - 1, x + r)
    const bottom = Math.min(height - 1, y + r)
    for (let py = Math.max(0, Math.ceil(y - r)); py <= bottom; py++) {
      const dy = (py - y) ** 2
      let index = py * width + left
      for (let px = left; px <= right; px++, index++) {
        const alpha = r - Math.sqrt((px - x) ** 2 + dy)
        if (alpha > 0) pixels[index] = shades[alpha >= 1 ? 255 : (alpha * 255) | 0]
      }
    }
  }

  // Slow background waves and fast pointer feedback have different redraw budgets.
  // Between full frames, redraw only the area affected by the old and new pointer.
  let waveTime = -Infinity
  let oldX = 0, oldY = 0, oldWeight = 0
  return (now: number, color: string, pointer: { x: number, y: number, weight: number }, backgroundOnly = false) => {
    const full = now === 0 || now - waveTime >= WAVE_INTERVAL_MS || previous !== color
    let left = 0, right = width, top = 0, bottom = height
    if (full) {
      setColor(color)
      waveTime = now
      pixels.fill(0)
    } else {
      // Clear the entire displaced area, including antialiased edges and wave offset.
      const padding = Math.ceil(Math.sqrt(POINTER_RANGE_SQUARED)) + MAX_SWELL + step + 2
      const fromX = oldWeight ? oldX : pointer.x
      const fromY = oldWeight ? oldY : pointer.y
      left = Math.max(0, Math.floor((Math.min(fromX, pointer.x) - padding) * dpr))
      top = Math.max(0, Math.floor((Math.min(fromY, pointer.y) - padding) * dpr))
      right = Math.min(width, Math.ceil((Math.max(fromX, pointer.x) + padding) * dpr))
      bottom = Math.min(height, Math.ceil((Math.max(fromY, pointer.y) + padding) * dpr))
      for (let y = top; y < bottom; y++) pixels.fill(0, y * width + left, y * width + right)
    }
    oldX = pointer.x
    oldY = pointer.y
    oldWeight = pointer.weight
    const time = waveTime * .00045
    const margin = step + MAX_SWELL
    const minCol = Math.max(0, Math.floor((left / dpr - margin) / step))
    const maxCol = Math.min(columns, Math.ceil((right / dpr + margin) / step))
    const minRow = Math.max(0, Math.floor((top / dpr - margin) / step))
    const maxRow = Math.min(rows, Math.ceil((bottom / dpr + margin) / step))
    for (let col = minCol; col < maxCol; col++) {
      const x = (col + .5) * step
      const phase = x / w * 6 + time
      const swell = Math.sin(phase) * Math.min(MAX_SWELL, h * .012)
      const ridge = .4 + .22 * Math.sin(phase * .84) + .07 * Math.cos(phase * 2.1)
      // Keep the original waves at the edges, clear the reading column for the finer type.
      const edge = Math.pow(Math.abs(x / w - .5) * 2, backgroundOnly ? 4 : 1.65)
      const dx = x - pointer.x
      for (let row = minRow; row < maxRow; row++) {
        const y = (row + .5) * step
        const weight = backgroundOnly ? 0 : weights[col * rows + row]
        const v = y / h
        const band = Math.max(0, 1 - Math.abs(v - ridge) * 2.6)
        const paper = edge * (.09 + .28 * band * band) + .04 * band
        const text = weight ? weight * (.43 + .05 * Math.sin(v * 11 + phase * .8)) : 0
        const radius = step * (text + (1 - weight) * paper)
        if (radius < .46) continue
        const dy = y - pointer.y
        const distance = dx * dx + dy * dy
        const push = distance < POINTER_RANGE_SQUARED
          ? pointer.weight * .72 * (1 - distance / POINTER_RANGE_SQUARED) ** 3
          : 0
        dot((x + dx * push) * dpr - .5, (y + swell + dy * push) * dpr - .5, radius * dpr)
      }
    }
    ctx.putImageData(image, 0, 0, left, top, right - left, bottom - top)
  }
}
