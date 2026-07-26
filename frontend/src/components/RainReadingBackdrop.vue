<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'

type RainPaneSide = 'left' | 'right'

interface RainStreak {
  side: RainPaneSide
  x: number
  y: number
  length: number
  speed: number
  drift: number
  slant: number
  width: number
  opacity: number
}

interface GlassDrop {
  side: RainPaneSide
  x: number
  y: number
  radius: number
  speed: number
  stretch: number
  trailLength: number
  wobble: number
  phase: number
  opacity: number
}

interface CondensationBead {
  side: RainPaneSide
  x: number
  y: number
  radius: number
  stretch: number
  opacity: number
}

interface ImpactSatellite {
  angle: number
  distance: number
  radius: number
}

interface RainImpact {
  side: RainPaneSide
  x: number
  y: number
  age: number
  lifetime: number
  radius: number
  opacity: number
  trickle: boolean
  satellites: ImpactSatellite[]
}

const RAIN_PANES: readonly RainPaneSide[] = ['left', 'right']

const rootRef = ref<HTMLDivElement | null>(null)
const canvasRef = ref<HTMLCanvasElement | null>(null)

let context: CanvasRenderingContext2D | null = null
let motionPreference: MediaQueryList | null = null
let animationFrame: number | undefined
let resizeFrame: number | undefined
let viewportWidth = 0
let viewportHeight = 0
let paneWidth = 0
let pixelRatio = 1
let previousTime = 0
let nextImpactIn = 0
let lastImpactSide: RainPaneSide = 'right'
let streaks: RainStreak[] = []
let glassDrops: GlassDrop[] = []
let condensationBeads: CondensationBead[] = []
let impacts: RainImpact[] = []

function clamp(value: number, minimum: number, maximum: number) {
  return Math.min(Math.max(value, minimum), maximum)
}

function calculatePaneWidth(width: number) {
  if (width <= 760) {
    return clamp(width * 0.14, 42, 64)
  }
  if (width <= 980) {
    return clamp(width * 0.09, 68, 92)
  }
  return clamp((width - 1240) / 2, 108, 520)
}

function paneStart(side: RainPaneSide) {
  return side === 'left' ? 0 : viewportWidth - paneWidth
}

function randomPaneX(side: RainPaneSide, inset = 0) {
  const usableWidth = Math.max(paneWidth - inset * 2, 1)
  return paneStart(side) + inset + Math.random() * usableWidth
}

function createStreak(side: RainPaneSide, initial = true): RainStreak {
  const length = 18 + Math.random() * 52
  return {
    side,
    x: randomPaneX(side, 2),
    y: initial ? Math.random() * viewportHeight : -length - Math.random() * 160,
    length,
    speed: 3.8 + Math.random() * 6.2,
    drift: -0.08 + Math.random() * 0.16,
    slant: -1.8 + Math.random() * 3.6,
    width: 0.45 + Math.random() * 0.55,
    opacity: 0.07 + Math.random() * 0.15,
  }
}

function createGlassDrop(side: RainPaneSide, initial = true): GlassDrop {
  const radius = 1.4 + Math.random() * 4.1
  const slider = Math.random() > 0.66
  return {
    side,
    x: randomPaneX(side, radius + 2),
    y: initial ? Math.random() * viewportHeight : -radius * 6 - Math.random() * 80,
    radius,
    speed: slider ? 0.12 + Math.random() * 0.34 : 0.018 + Math.random() * 0.07,
    stretch: slider ? 1.24 + Math.random() * 1.42 : 0.82 + Math.random() * 0.58,
    trailLength: slider ? 14 + Math.random() * 58 : 0,
    wobble: 0.1 + Math.random() * 0.34,
    phase: Math.random() * Math.PI * 2,
    opacity: 0.34 + Math.random() * 0.3,
  }
}

function createCondensationBead(side: RainPaneSide): CondensationBead {
  const radius = 0.8 + Math.random() * 2.4
  return {
    side,
    x: randomPaneX(side, radius + 1),
    y: 8 + Math.random() * Math.max(viewportHeight - 16, 1),
    radius,
    stretch: 0.76 + Math.random() * 0.62,
    opacity: 0.18 + Math.random() * 0.3,
  }
}

function createImpact(side: RainPaneSide, initial = false): RainImpact {
  const radius = 2.4 + Math.random() * 3.8
  const satelliteCount = 3 + Math.floor(Math.random() * 4)
  return {
    side,
    x: randomPaneX(side, Math.max(10, radius * 3.4)),
    y: 44 + Math.random() * Math.max(viewportHeight - 88, 1),
    age: initial ? 120 + Math.random() * 180 : 0,
    lifetime: 980 + Math.random() * 520,
    radius,
    opacity: 0.5 + Math.random() * 0.22,
    trickle: Math.random() > 0.56,
    satellites: Array.from({ length: satelliteCount }, () => ({
      angle: Math.random() * Math.PI * 2,
      distance: 1.2 + Math.random() * 2.6,
      radius: 0.32 + Math.random() * 0.68,
    })),
  }
}

function nextImpactDelay() {
  return viewportWidth <= 760
    ? 2200 + Math.random() * 2600
    : 1250 + Math.random() * 2300
}

function chooseImpactSide(): RainPaneSide {
  const randomSide: RainPaneSide = Math.random() > 0.5 ? 'left' : 'right'
  const nextSide = Math.random() > 0.32
    ? (lastImpactSide === 'left' ? 'right' : 'left')
    : randomSide
  lastImpactSide = nextSide
  return nextSide
}

function resetParticles() {
  const mobile = viewportWidth <= 760
  const streakCountPerPane = mobile ? 8 : clamp(Math.round(paneWidth / 12), 10, 28)
  const dropCountPerPane = mobile ? 8 : clamp(Math.round(paneWidth / 18), 8, 22)
  const beadCountPerPane = mobile ? 20 : clamp(Math.round(paneWidth / 8), 24, 54)

  streaks = RAIN_PANES.flatMap((side) => (
    Array.from({ length: streakCountPerPane }, () => createStreak(side))
  ))
  glassDrops = RAIN_PANES.flatMap((side) => (
    Array.from({ length: dropCountPerPane }, () => createGlassDrop(side))
  ))
  condensationBeads = RAIN_PANES.flatMap((side) => (
    Array.from({ length: beadCountPerPane }, () => createCondensationBead(side))
  ))
  impacts = motionPreference?.matches ? [] : [createImpact(chooseImpactSide(), true)]
  nextImpactIn = mobile ? 1500 + Math.random() * 900 : 720 + Math.random() * 780
}

function configureCanvas() {
  const canvas = canvasRef.value
  if (!canvas) {
    return
  }

  viewportWidth = Math.max(rootRef.value?.clientWidth ?? document.documentElement.clientWidth, 1)
  viewportHeight = Math.max(rootRef.value?.clientHeight ?? window.innerHeight, 1)
  paneWidth = calculatePaneWidth(viewportWidth)
  pixelRatio = Math.min(window.devicePixelRatio || 1, 1.5)
  rootRef.value?.style.setProperty('--rain-pane-width', `${paneWidth}px`)
  canvas.width = Math.round(viewportWidth * pixelRatio)
  canvas.height = Math.round(viewportHeight * pixelRatio)
  context = canvas.getContext('2d')
  resetParticles()
  drawFrame(0, 0, false)
}

function smoothStep(edgeStart: number, edgeEnd: number, value: number) {
  const normalized = clamp((value - edgeStart) / Math.max(edgeEnd - edgeStart, 0.001), 0, 1)
  return normalized * normalized * (3 - 2 * normalized)
}

function paneEdgeOpacity(side: RainPaneSide, x: number) {
  const localX = clamp((x - paneStart(side)) / Math.max(paneWidth, 1), 0, 1)
  return side === 'left'
    ? 1 - smoothStep(0.72, 1, localX)
    : smoothStep(0, 0.28, localX)
}

function drawStreak(streak: RainStreak) {
  if (!context) {
    return
  }
  const alpha = streak.opacity * paneEdgeOpacity(streak.side, streak.x)
  const middleX = streak.x + streak.slant * 0.36
  const middleY = streak.y + streak.length * 0.36

  context.beginPath()
  context.moveTo(streak.x, streak.y)
  context.lineTo(middleX, middleY)
  context.strokeStyle = `rgba(202, 222, 232, ${alpha * 0.24})`
  context.lineWidth = streak.width
  context.stroke()

  context.beginPath()
  context.moveTo(middleX, middleY)
  context.lineTo(streak.x + streak.slant, streak.y + streak.length)
  context.strokeStyle = `rgba(222, 238, 241, ${alpha})`
  context.stroke()
}

function drawGlassDrop(drop: GlassDrop) {
  if (!context) {
    return
  }
  const alpha = drop.opacity * paneEdgeOpacity(drop.side, drop.x)
  const radiusY = drop.radius * drop.stretch
  const wobble = Math.sin(drop.phase) * drop.wobble

  if (drop.trailLength > 0) {
    const trailTop = drop.y - drop.trailLength
    context.beginPath()
    context.moveTo(drop.x - wobble, trailTop)
    context.bezierCurveTo(
      drop.x + wobble * 1.8,
      trailTop + drop.trailLength * 0.34,
      drop.x - wobble * 1.2,
      drop.y - drop.trailLength * 0.22,
      drop.x,
      drop.y - radiusY * 0.7,
    )
    context.strokeStyle = `rgba(190, 216, 217, ${alpha * 0.26})`
    context.lineWidth = Math.max(0.65, drop.radius * 0.34)
    context.stroke()
  }

  context.beginPath()
  context.ellipse(drop.x, drop.y, drop.radius, radiusY, wobble * 0.02, 0, Math.PI * 2)
  context.fillStyle = `rgba(5, 17, 21, ${alpha * 0.68})`
  context.fill()
  context.strokeStyle = `rgba(220, 237, 235, ${alpha * 0.46})`
  context.lineWidth = 0.72
  context.stroke()

  context.beginPath()
  context.arc(
    drop.x - drop.radius * 0.28,
    drop.y - radiusY * 0.3,
    Math.max(0.45, drop.radius * 0.18),
    0,
    Math.PI * 2,
  )
  context.fillStyle = `rgba(246, 252, 250, ${alpha * 0.72})`
  context.fill()
}

function drawCondensationBead(bead: CondensationBead) {
  if (!context) {
    return
  }
  const alpha = bead.opacity * paneEdgeOpacity(bead.side, bead.x)
  const radiusY = bead.radius * bead.stretch

  context.beginPath()
  context.ellipse(bead.x, bead.y, bead.radius, radiusY, 0, 0, Math.PI * 2)
  context.fillStyle = `rgba(3, 12, 16, ${alpha * 0.72})`
  context.fill()
  context.strokeStyle = `rgba(215, 232, 235, ${alpha * 0.48})`
  context.lineWidth = 0.52
  context.stroke()

  context.beginPath()
  context.arc(
    bead.x - bead.radius * 0.24,
    bead.y - radiusY * 0.28,
    Math.max(0.28, bead.radius * 0.16),
    0,
    Math.PI * 2,
  )
  context.fillStyle = `rgba(241, 248, 247, ${alpha * 0.64})`
  context.fill()
}

function drawRainImpact(impact: RainImpact) {
  if (!context) {
    return
  }

  const phase = clamp(impact.age / impact.lifetime, 0, 1)
  const arrival = smoothStep(0, 0.07, phase)
  const fade = 1 - smoothStep(0.5, 1, phase)
  const alpha = impact.opacity
    * paneEdgeOpacity(impact.side, impact.x)
    * arrival
    * fade
  const spread = impact.radius * (0.82 + phase * 2.8)

  if (alpha <= 0.002) {
    return
  }

  context.save()
  context.beginPath()
  context.ellipse(
    impact.x,
    impact.y,
    spread,
    spread * 0.72,
    -0.08,
    0,
    Math.PI * 2,
  )
  context.strokeStyle = `rgba(226, 241, 239, ${alpha * 0.62})`
  context.lineWidth = Math.max(0.5, 1.15 - phase * 0.56)
  context.stroke()

  if (phase > 0.14) {
    const secondPhase = clamp((phase - 0.14) / 0.86, 0, 1)
    const secondSpread = impact.radius * (0.48 + secondPhase * 1.95)
    context.beginPath()
    context.ellipse(
      impact.x,
      impact.y,
      secondSpread,
      secondSpread * 0.68,
      0.08,
      0,
      Math.PI * 2,
    )
    context.strokeStyle = `rgba(167, 202, 204, ${alpha * (1 - secondPhase) * 0.42})`
    context.lineWidth = 0.55
    context.stroke()
  }

  for (const satellite of impact.satellites) {
    const satelliteDistance = impact.radius * satellite.distance * (0.58 + phase * 0.62)
    const x = impact.x + Math.cos(satellite.angle) * satelliteDistance
    const y = impact.y + Math.sin(satellite.angle) * satelliteDistance * 0.74
    const radius = satellite.radius * (0.84 + phase * 0.48)
    context.beginPath()
    context.ellipse(x, y, radius, radius * 0.7, satellite.angle, 0, Math.PI * 2)
    context.fillStyle = `rgba(211, 232, 231, ${alpha * 0.52})`
    context.fill()
  }

  const coreFade = 1 - smoothStep(0.72, 1, phase)
  context.beginPath()
  context.ellipse(
    impact.x,
    impact.y,
    impact.radius * 0.66,
    impact.radius * 0.46,
    -0.1,
    0,
    Math.PI * 2,
  )
  context.fillStyle = `rgba(5, 17, 20, ${alpha * coreFade * 0.72})`
  context.fill()
  context.strokeStyle = `rgba(235, 246, 243, ${alpha * coreFade * 0.72})`
  context.lineWidth = 0.58
  context.stroke()

  if (impact.trickle && phase > 0.46) {
    const tricklePhase = smoothStep(0.46, 1, phase)
    const trickleLength = impact.radius * (0.9 + tricklePhase * 5.2)
    const endX = impact.x + Math.sin(phase * Math.PI * 2) * impact.radius * 0.28
    const endY = impact.y + trickleLength
    context.beginPath()
    context.moveTo(impact.x, impact.y + impact.radius * 0.34)
    context.bezierCurveTo(
      impact.x - impact.radius * 0.32,
      impact.y + trickleLength * 0.32,
      endX + impact.radius * 0.24,
      impact.y + trickleLength * 0.72,
      endX,
      endY,
    )
    context.strokeStyle = `rgba(184, 215, 214, ${alpha * 0.38})`
    context.lineWidth = Math.max(0.58, impact.radius * 0.18)
    context.stroke()

    context.beginPath()
    context.ellipse(
      endX,
      endY,
      Math.max(0.7, impact.radius * 0.24),
      Math.max(1.1, impact.radius * 0.42),
      0,
      0,
      Math.PI * 2,
    )
    context.fillStyle = `rgba(210, 231, 229, ${alpha * 0.46})`
    context.fill()
  }
  context.restore()
}

function particleOutsidePane(side: RainPaneSide, x: number) {
  const start = paneStart(side)
  return x < start - 20 || x > start + paneWidth + 20
}

function advanceImpacts(elapsedMs: number) {
  impacts.forEach((impact) => {
    impact.age += elapsedMs
  })
  impacts = impacts.filter((impact) => impact.age < impact.lifetime)
  nextImpactIn -= elapsedMs

  if (nextImpactIn <= 0) {
    const maximumImpacts = viewportWidth <= 760 ? 1 : 3
    if (impacts.length < maximumImpacts) {
      impacts.push(createImpact(chooseImpactSide()))
    }
    nextImpactIn = nextImpactDelay()
  }
}

function advanceParticles(delta: number, elapsedMs: number) {
  streaks.forEach((streak, index) => {
    streak.y += streak.speed * delta
    streak.x += streak.drift * delta
    if (
      streak.y > viewportHeight + streak.length
      || particleOutsidePane(streak.side, streak.x)
    ) {
      streaks[index] = createStreak(streak.side, false)
    }
  })

  glassDrops.forEach((drop, index) => {
    drop.phase += 0.012 * delta
    drop.y += drop.speed * delta
    drop.x += Math.sin(drop.phase) * 0.015 * delta
    if (
      drop.y > viewportHeight + drop.radius * drop.stretch * 2
      || particleOutsidePane(drop.side, drop.x)
    ) {
      glassDrops[index] = createGlassDrop(drop.side, false)
    }
  })

  advanceImpacts(elapsedMs)
}

function drawPane(side: RainPaneSide) {
  if (!context) {
    return
  }

  context.save()
  context.beginPath()
  context.rect(paneStart(side), 0, paneWidth, viewportHeight)
  context.clip()
  streaks.forEach((streak) => {
    if (streak.side === side) {
      drawStreak(streak)
    }
  })
  condensationBeads.forEach((bead) => {
    if (bead.side === side) {
      drawCondensationBead(bead)
    }
  })
  glassDrops.forEach((drop) => {
    if (drop.side === side) {
      drawGlassDrop(drop)
    }
  })
  impacts.forEach((impact) => {
    if (impact.side === side) {
      drawRainImpact(impact)
    }
  })
  context.restore()
}

function drawFrame(delta: number, elapsedMs: number, advance: boolean) {
  if (!context) {
    return
  }

  context.setTransform(1, 0, 0, 1, 0, 0)
  context.clearRect(0, 0, viewportWidth * pixelRatio, viewportHeight * pixelRatio)
  context.setTransform(pixelRatio, 0, 0, pixelRatio, 0, 0)

  if (advance) {
    advanceParticles(delta, elapsedMs)
  }
  RAIN_PANES.forEach(drawPane)
}

function animate(time: number) {
  const elapsedMs = clamp(time - previousTime, 0, 48)
  const delta = elapsedMs / 16.67
  previousTime = time
  drawFrame(delta, elapsedMs, true)
  animationFrame = window.requestAnimationFrame(animate)
}

function stopAnimation() {
  if (animationFrame !== undefined) {
    window.cancelAnimationFrame(animationFrame)
    animationFrame = undefined
  }
}

function syncAnimation() {
  stopAnimation()
  drawFrame(0, 0, false)
  if (motionPreference?.matches || document.hidden) {
    return
  }
  previousTime = performance.now()
  animationFrame = window.requestAnimationFrame(animate)
}

function handleResize() {
  if (resizeFrame !== undefined) {
    window.cancelAnimationFrame(resizeFrame)
  }
  resizeFrame = window.requestAnimationFrame(() => {
    resizeFrame = undefined
    configureCanvas()
    syncAnimation()
  })
}

function handleMotionChange() {
  configureCanvas()
  syncAnimation()
}

function handleVisibilityChange() {
  syncAnimation()
}

onMounted(() => {
  motionPreference = window.matchMedia('(prefers-reduced-motion: reduce)')
  motionPreference.addEventListener?.('change', handleMotionChange)
  window.addEventListener('resize', handleResize, { passive: true })
  document.addEventListener('visibilitychange', handleVisibilityChange)
  configureCanvas()
  syncAnimation()
})

onBeforeUnmount(() => {
  stopAnimation()
  if (resizeFrame !== undefined) {
    window.cancelAnimationFrame(resizeFrame)
  }
  motionPreference?.removeEventListener?.('change', handleMotionChange)
  window.removeEventListener('resize', handleResize)
  document.removeEventListener('visibilitychange', handleVisibilityChange)
})
</script>

<template>
  <div ref="rootRef" class="rain-reading-backdrop" aria-hidden="true">
    <span class="rain-reading-pane rain-reading-pane--left"></span>
    <span class="rain-reading-pane rain-reading-pane--right"></span>
    <canvas ref="canvasRef"></canvas>
  </div>
</template>
