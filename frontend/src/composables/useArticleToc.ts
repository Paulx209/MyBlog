import { nextTick, ref, watch, type Ref } from 'vue'

export function useArticleToc() {
  const tocOpen = ref(false)
  const tocControlRef = ref<HTMLElement | null>(null)
  const tocTriggerRef = ref<HTMLButtonElement | null>(null)

  function toggleToc() {
    tocOpen.value = !tocOpen.value
  }

  function closeToc(restoreFocus = false) {
    if (!tocOpen.value) {
      return
    }
    tocOpen.value = false
    if (restoreFocus) {
      void nextTick(() => tocTriggerRef.value?.focus())
    }
  }

  function closeTocFromOutside(target: EventTarget | null) {
    if (!tocOpen.value || !target || tocControlRef.value?.contains(target as Node)) {
      return
    }
    closeToc()
  }

  function closeTocFromEscape() {
    if (!tocOpen.value) {
      return false
    }
    closeToc(true)
    return true
  }

  function resetToc() {
    tocOpen.value = false
  }

  return {
    tocOpen,
    tocControlRef,
    tocTriggerRef,
    toggleToc,
    closeToc,
    closeTocFromOutside,
    closeTocFromEscape,
    resetToc,
  }
}

export function articleScrollBehavior(reducedMotion: boolean): ScrollBehavior {
  return reducedMotion ? 'auto' : 'smooth'
}

export function useReadingProgress(content: Ref<HTMLElement | null>, tocOpen: Ref<boolean>) {
  const activeHeadingId = ref('')
  const readingProgress = ref(0)
  const tocPanelRef = ref<HTMLElement | null>(null)

  function revealSection() {
    const panel = tocPanelRef.value
    const link = panel?.querySelector<HTMLElement>('[aria-current]')
    if (!panel || !link || !panel.clientHeight) return
    if (link.offsetTop < panel.scrollTop || link.offsetTop + link.offsetHeight > panel.scrollTop + panel.clientHeight) {
      panel.scrollTop = link.offsetTop - panel.clientHeight / 2
    }
  }

  watch([activeHeadingId, tocOpen], revealSection, { flush: 'post' })
  watch(content, (body, _, onCleanup) => {
    if (!body) return
    const headings = Array.from(body.querySelectorAll<HTMLElement>('h2[id], h3[id]'))
    if (!headings.length) return
    let frame = 0
    let offset = 0

    const update = () => {
      frame = 0
      // 进度止于正文末尾，评论区和作者卡片不计入阅读长度。
      const end = body.getBoundingClientRect().bottom + window.scrollY - window.innerHeight
      const ratio = end <= 0 ? 1 : Math.max(0, Math.min(1, window.scrollY / end))
      readingProgress.value = Math.round(ratio * 100)
      let index = headings.length - 1
      while (ratio < 1 && index > 0 && headings[index].getBoundingClientRect().top > offset) {
        index--
      }
      activeHeadingId.value = headings[index].id
    }

    function scheduleUpdate() {
      if (!frame) frame = requestAnimationFrame(update)
    }

    function measure() {
      offset = parseFloat(getComputedStyle(headings[0]).scrollMarginTop) + 8
      scheduleUpdate()
      revealSection()
    }

    const observer = new ResizeObserver(measure)
    observer.observe(body)
    window.addEventListener('resize', measure)
    window.addEventListener('scroll', scheduleUpdate, { passive: true })
    measure()
    onCleanup(() => {
      observer.disconnect()
      cancelAnimationFrame(frame)
      window.removeEventListener('resize', measure)
      window.removeEventListener('scroll', scheduleUpdate)
    })
  }, { flush: 'post' })

  return { activeHeadingId, readingProgress, tocPanelRef }
}
