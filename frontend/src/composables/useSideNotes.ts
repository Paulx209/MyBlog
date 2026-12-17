import { watch, type Ref } from 'vue'

// Keep the Markdown footnotes intact as a fallback. Each definition is shared by all its references.
export function useSideNotes(root: Ref<HTMLElement | null>, html: Ref<string>) {
  watch([root, html], ([body], _, cleanup) => {
    if (!body) return
    const list = body.querySelector<HTMLElement>('.footnotes')
    if (!list) return
    const wide = matchMedia('(min-width: 1240px)')
    const abort = new AbortController()
    const options = { signal: abort.signal }
    const groups = Array.from(list.querySelectorAll<HTMLElement>('li.footnote-item')).map(note => {
      const refs = Array.from(body.querySelectorAll<HTMLAnchorElement>(`.footnote-ref a[href="#${note.id}"]`))
      return { note, refs }
    }).filter(({ refs }) => refs.length && refs.every(ref => !list.contains(ref)))
    if (!groups.length || groups.length !== list.querySelectorAll('li.footnote-item').length) return

    list.hidden = true
    const divider = body.querySelector<HTMLElement>('.footnotes-sep')
    if (divider) divider.hidden = true
    let frame = 0
    function layout() {
      if (!wide.matches || !body) return
      const origin = body.getBoundingClientRect().top
      const positions = groups.map(({ refs, note }) => ({
        y: refs[0].getBoundingClientRect().top - origin, height: note.offsetHeight,
      }))
      let bottom = 0
      groups.forEach(({ note }, i) => {
        const y = Math.max(bottom, positions[i].y - 5)
        note.style.top = y + 'px'
        bottom = y + positions[i].height + 16
      })
    }
    const observer = new ResizeObserver(() => {
      cancelAnimationFrame(frame)
      frame = requestAnimationFrame(layout)
    })
    observer.observe(body)
    for (const { note, refs } of groups) {
      let lastRef = refs[0]
      note.classList.add('margin-note')
      note.tabIndex = -1
      note.setAttribute('role', 'note')
      note.dataset.number = note.id.substring(2)
      note.setAttribute('aria-label', '旁注 ' + note.dataset.number)
      observer.observe(note)
      const highlight = () => {
        const active = [note, ...refs].some(el => el.matches(':hover, :focus-within'))
        for (const el of [note, ...refs]) el.classList.toggle('paired', active)
      }
      for (const el of [note, ...refs]) {
        for (const name of ['mouseenter', 'mouseleave', 'focusin', 'focusout']) el.addEventListener(name, highlight, options)
      }
      function close() {
        if (!wide.matches) {
          note.hidden = true
          refs.forEach(ref => ref.setAttribute('aria-expanded', 'false'))
        }
        lastRef.focus()
      }
      for (const ref of refs) {
        ref.setAttribute('aria-label', '旁注 ' + note.dataset.number)
        ref.setAttribute('aria-controls', note.id)
        ref.addEventListener('click', event => {
          event.preventDefault()
          if (!wide.matches) {
            if (lastRef === ref && !note.hidden) return close()
            const block = ref.closest('table, pre, blockquote, p, li, h1, h2, h3, h4') || ref.parentElement
            const anchor = ref.closest('table') || block
            anchor?.after(note)
            note.hidden = false
            refs.forEach(item => item.setAttribute('aria-expanded', String(item === ref)))
          }
          lastRef = ref
          note.focus({ preventScroll: true })
          note.scrollIntoView({ block: 'nearest' })
        }, options)
      }
      note.addEventListener('keydown', e => {
        if (e.key === 'Escape') { e.preventDefault(); close() }
      }, options)
      note.querySelectorAll('.footnote-backref').forEach(link => {
        if (link !== note.querySelector('.footnote-backref')) {
          link.remove()
          return
        }
        link.setAttribute('aria-label', '返回正文')
        link.addEventListener('click', e => { e.preventDefault(); close() }, options)
      })
    }

    function place() {
      for (const { note, refs } of groups) {
        if (wide.matches) body?.firstElementChild?.append(note)
        else list?.querySelector('ol')?.append(note)
        note.hidden = !wide.matches
        refs.forEach(ref => {
          if (wide.matches) ref.removeAttribute('aria-expanded')
          else ref.setAttribute('aria-expanded', 'false')
        })
      }
      layout()
    }
    place()
    wide.addEventListener('change', place, options)
    cleanup(() => {
      abort.abort()
      observer.disconnect()
      cancelAnimationFrame(frame)
    })
  }, { flush: 'post' })
}
