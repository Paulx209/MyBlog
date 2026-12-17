import { ref } from 'vue'

export interface IdeTab {
  id: string
  name: string
}

const openTabs = ref<IdeTab[]>([])
const activeTabId = ref<string | null>(null)

export function useIdeTabs() {
  return {
    openTabs,
    activeTabId,
    openTab,
    activateTab,
    closeTab,
    resetTabs,
  }
}

function openTab(tab: IdeTab) {
  const existing = openTabs.value.find((item) => item.id === tab.id)
  if (!existing) {
    openTabs.value = [...openTabs.value, tab]
  }
  activeTabId.value = tab.id
}

function activateTab(id: string) {
  if (!openTabs.value.some((item) => item.id === id)) {
    return
  }
  activeTabId.value = id
}

function closeTab(id: string) {
  const index = openTabs.value.findIndex((item) => item.id === id)
  if (index === -1) {
    return
  }
  const nextTabs = openTabs.value.filter((item) => item.id !== id)
  openTabs.value = nextTabs
  if (activeTabId.value !== id) {
    return
  }
  if (nextTabs.length === 0) {
    activeTabId.value = null
    return
  }
  const fallbackIndex = index > 0 ? index - 1 : 0
  activeTabId.value = nextTabs[fallbackIndex].id
}

function resetTabs() {
  openTabs.value = []
  activeTabId.value = null
}
