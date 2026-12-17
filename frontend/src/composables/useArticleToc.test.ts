import { nextTick } from 'vue'
import { describe, expect, it, vi } from 'vitest'

import { articleScrollBehavior, useArticleToc } from './useArticleToc'

describe('useArticleToc', () => {
  it('toggles and resets the popover state', () => {
    const toc = useArticleToc()

    toc.toggleToc()
    expect(toc.tocOpen.value).toBe(true)

    toc.resetToc()
    expect(toc.tocOpen.value).toBe(false)
  })

  it('closes only for pointers outside the control', () => {
    const toc = useArticleToc()
    const insideTarget = {} as Node
    const outsideTarget = {} as Node
    toc.tocControlRef.value = {
      contains: (target: Node) => target === insideTarget,
    } as HTMLElement
    toc.toggleToc()

    toc.closeTocFromOutside(insideTarget)
    expect(toc.tocOpen.value).toBe(true)

    toc.closeTocFromOutside(outsideTarget)
    expect(toc.tocOpen.value).toBe(false)
  })

  it('restores trigger focus when Escape closes the popover', async () => {
    const toc = useArticleToc()
    const focus = vi.fn()
    toc.tocTriggerRef.value = { focus } as unknown as HTMLButtonElement
    toc.toggleToc()

    expect(toc.closeTocFromEscape()).toBe(true)
    await nextTick()

    expect(toc.tocOpen.value).toBe(false)
    expect(focus).toHaveBeenCalledOnce()
  })

  it('uses instant scrolling when reduced motion is requested', () => {
    expect(articleScrollBehavior(true)).toBe('auto')
    expect(articleScrollBehavior(false)).toBe('smooth')
  })
})
