import { afterEach, describe, expect, it } from 'vitest'
import { useIdeTabs } from './useIdeTabs'

const { openTabs, activeTabId, openTab, activateTab, closeTab, resetTabs } = useIdeTabs()

afterEach(() => {
  resetTabs()
})

describe('useIdeTabs', () => {
  it('appends a new tab and activates it when openTab receives an unopened id', () => {
    openTab({ id: 'a', name: 'App.vue' })
    openTab({ id: 'b', name: 'Main.ts' })

    expect(openTabs.value.map((tab) => tab.id)).toEqual(['a', 'b'])
    expect(activeTabId.value).toBe('b')
  })

  it('only activates an already opened id without duplicating, moving, or renaming it', () => {
    openTab({ id: 'a', name: 'App.vue' })
    openTab({ id: 'b', name: 'Main.ts' })
    openTab({ id: 'a', name: 'Renamed.vue' })

    expect(openTabs.value.map((tab) => tab.id)).toEqual(['a', 'b'])
    expect(openTabs.value[0].name).toBe('App.vue')
    expect(activeTabId.value).toBe('a')
  })

  it('ignores activateTab for an id that is not open', () => {
    openTab({ id: 'a', name: 'App.vue' })
    activateTab('missing')

    expect(activeTabId.value).toBe('a')
    expect(openTabs.value.map((tab) => tab.id)).toEqual(['a'])
  })

  it('activates the previous tab when closing an active middle tab', () => {
    openTab({ id: 'a', name: 'App.vue' })
    openTab({ id: 'b', name: 'Main.ts' })
    openTab({ id: 'c', name: 'Router.ts' })
    activateTab('b')
    closeTab('b')

    expect(openTabs.value.map((tab) => tab.id)).toEqual(['a', 'c'])
    expect(activeTabId.value).toBe('a')
  })

  it('activates the next tab when closing the active first tab', () => {
    openTab({ id: 'a', name: 'App.vue' })
    openTab({ id: 'b', name: 'Main.ts' })
    activateTab('a')
    closeTab('a')

    expect(openTabs.value.map((tab) => tab.id)).toEqual(['b'])
    expect(activeTabId.value).toBe('b')
  })

  it('clears the active id and leaves no tabs when closing the last remaining tab', () => {
    openTab({ id: 'a', name: 'App.vue' })
    closeTab('a')

    expect(openTabs.value).toEqual([])
    expect(activeTabId.value).toBeNull()
  })

  it('keeps the active id unchanged when closing an inactive tab', () => {
    openTab({ id: 'a', name: 'App.vue' })
    openTab({ id: 'b', name: 'Main.ts' })
    activateTab('a')
    closeTab('b')

    expect(openTabs.value.map((tab) => tab.id)).toEqual(['a'])
    expect(activeTabId.value).toBe('a')
  })

  it('ignores closeTab for an id that is not open', () => {
    openTab({ id: 'a', name: 'App.vue' })
    closeTab('missing')

    expect(openTabs.value.map((tab) => tab.id)).toEqual(['a'])
    expect(activeTabId.value).toBe('a')
  })
})
