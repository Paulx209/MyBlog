<script setup lang="ts">
import { Fullscreen, ListTree } from '@lucide/vue'
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import NoteBody from '@/components/NoteBody.vue'
import NoteEditor from '@/components/NoteEditor.vue'
import NoteFocus from '@/components/NoteFocus.vue'
import { usePublicTheme } from '@/composables/usePublicTheme'
import { api, ApiError, type ShortNoteResponse } from '@/services/api'
import { noteLength, noteYears } from '@/services/shortNotes'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const { themeMode, toggleThemeMode } = usePublicTheme()
const writing = computed(() => route.name === 'write-note' && auth.isAuthenticated)
const entries = ref<ShortNoteResponse[]>([])
const timeline = computed(() => writing.value || route.query.view === 'timeline')
const switchLabel = computed(() => timeline.value ? '切换到专注阅读' : '切换到时间线')
const years = computed(() => noteYears(entries.value))
const selected = ref(0)
const loading = ref(false)
const failed = ref(false)
const hasMore = ref(false)
const editing = ref<number>()
const deleting = ref<number>()
const deleteError = ref<{ id: number, message: string }>()
const notice = ref('')

async function load() {
  if (loading.value) return
  loading.value = true
  failed.value = false
  try {
    const page = await api.publicNotes(entries.value.at(-1)?.id)
    // The author can publish while the first page is still loading.
    const visibleIds = new Set(entries.value.map(note => note.id))
    entries.value.push(...page.items.filter(note => !visibleIds.has(note.id)))
    if (!visibleIds.size && !timeline.value && typeof route.query.note === 'string') {
      const index = entries.value.findIndex(note => String(note.id) === route.query.note)
      if (index >= 0) selected.value = index
      void router.replace('/notes')
    }
    hasMore.value = page.hasMore
  } catch {
    failed.value = true
  } finally {
    loading.value = false
  }
}

async function select(index: number) {
  if (loading.value) return
  if (index === entries.value.length && hasMore.value) await load()
  if (timeline.value || !entries.value[index]) return
  selected.value = index
  failed.value = false
  window.scrollTo(0, 0)
}

function read(note: ShortNoteResponse) {
  selected.value = entries.value.indexOf(note)
  void router.replace('/notes')
}

function published(note: ShortNoteResponse) {
  entries.value.unshift(note)
  notice.value = '发布成功'
}

function updated(note: ShortNoteResponse) {
  entries.value = entries.value.map(item => item.id === note.id ? note : item)
  editing.value = undefined
  notice.value = '修改已保存'
}

async function remove(note: ShortNoteResponse) {
  if (deleting.value || !window.confirm('确定删除这条小记？删除后无法恢复。')) return
  deleting.value = note.id
  deleteError.value = undefined
  notice.value = ''
  try {
    await api.deleteNote(note.id)
    entries.value = entries.value.filter(item => item.id !== note.id)
    notice.value = '已删除小记'
    if (!entries.value.length && hasMore.value) void load()
  } catch (cause) {
    deleteError.value = { id: note.id, message: cause instanceof ApiError ? cause.message : '删除失败，请稍后重试。' }
  } finally {
    deleting.value = undefined
  }
}

watch(writing, () => {
  selected.value = 0
  editing.value = undefined
  deleteError.value = undefined
  notice.value = ''
})
watch(timeline, () => {
  window.scrollTo(0, 0)
  if (entries.value.length) failed.value = false
})
onMounted(load)
</script>

<template>
  <section class="notes">
    <header class="notes-heading" :class="{ writing }">
      <RouterLink class="back" :to="writing ? '/notes' : '/'"
        :aria-label="writing ? '查看小记' : '返回首页'" :title="writing ? '查看小记' : '返回首页'">
        <svg aria-hidden="true"><use href="#back"/></svg>
      </RouterLink>
      <h1>{{ writing ? '写小记' : '小记' }}</h1>
      <RouterLink v-if="writing" to="/admin">管理后台</RouterLink>
      <RouterLink v-else class="view-toggle" :to="timeline ? '/notes' : '/notes?view=timeline'" replace
        :aria-label="switchLabel" :title="switchLabel" :aria-current="false">
        <Fullscreen v-if="timeline" :size="17" aria-hidden="true"/>
        <ListTree v-else :size="18" aria-hidden="true"/>
      </RouterLink>
      <button type="button" class="mode" :aria-label="themeMode === 'dark' ? '切换到浅色' : '切换到深色'"
        @click="toggleThemeMode">
        <svg aria-hidden="true"><use :href="themeMode === 'dark' ? '#sun' : '#moon'"/></svg>
      </button>
    </header>

    <template v-if="writing">
      <NoteEditor @saved="published"/>
      <p role="status" class="notice">{{ notice }}</p>
    </template>

    <NoteFocus v-if="!timeline && entries.length" :entries="entries" :index="selected"
      :has-more="hasMore" :loading="loading" :failed="failed" @select="select"/>
    <div v-else class="timeline">
      <section v-for="(group, i) in years" :key="group.year" class="note-year">
        <h2>
          <time :datetime="group.year">{{ group.year }}</time>
          <span>{{ hasMore && i === years.length - 1 ? '已加载 ' : '' }}{{ group.count }} 则</span>
        </h2>
        <section v-for="[date, notes] in group.days" :key="date" class="note-day">
          <h3><time :datetime="date">{{ date.slice(5) }}</time></h3>
          <article v-for="note in notes" :key="note.id">
            <NoteEditor v-if="writing && editing === note.id" :note="note"
              @saved="updated" @cancel="editing = undefined"/>
            <NoteBody v-else :note="note"/>
            <footer class="note-meta">
              <time :datetime="note.publishedAt">{{ note.publishedAt.slice(11, 16) }}</time>
              <span v-if="editing !== note.id" class="note-count">{{ noteLength(note.content) }} 字</span>
              <button v-if="!writing" type="button" class="open-note"
                :aria-label="'专注阅读 ' + date + ' ' + note.publishedAt.slice(11, 16) + ' 的小记'"
                title="专注阅读" @click="read(note)">
                <Fullscreen :size="15" aria-hidden="true"/>
              </button>
              <template v-else-if="editing !== note.id">
                <button type="button" :disabled="!!editing || !!deleting" @click="editing = note.id">编辑</button>
                <button type="button" :disabled="!!deleting" @click="remove(note)">
                  {{ deleting === note.id ? '删除中…' : '删除' }}
                </button>
              </template>
            </footer>
            <p v-if="writing && deleteError?.id === note.id" role="alert">{{ deleteError.message }}</p>
          </article>
        </section>
      </section>

      <p v-if="loading" role="status" class="note-state">正在读取小记…</p>
      <p v-else-if="failed" role="alert" class="note-state">
        小记暂时无法加载。<button type="button" @click="load">重试</button>
      </p>
      <button v-else-if="hasMore" type="button" class="more-notes" @click="load">更早的小记</button>
      <p v-else-if="!entries.length && !writing" class="note-state notes-empty">还没有发布小记。</p>
    </div>
  </section>
</template>

<style scoped>
.notes {
  --note-error: #a23926;
  --note-time: #000;
  --note-mark: #c62f39;
  --notes-bar: 82px;
}
[data-mode=dark] .notes {
  --note-error: #ffad99;
  --note-time: var(--fg);
  --note-mark: #ff797b;
}
.notes-heading {
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: var(--notes-bar);
  border-bottom: 1px solid var(--line);
  color: var(--text);
  font-size: 14px;
}
.notes-heading.writing {
  min-height: 44px;
  border: 0;
  margin: 0 0 32px;
}
.notes-heading h1 {
  margin-right: auto;
  color: var(--fg);
  font: 650 26px/1.35 'Noto Serif SC', 'Songti SC', serif;
}
.notes-heading a { display: inline-flex; align-items: center; min-height: 44px; }
.notes-heading .back, .notes-heading .view-toggle {
  justify-content: center;
  width: 44px;
  color: var(--soft);
}
.notes-heading .back { margin-left: -12px; }
.notes-heading .view-toggle { margin-right: -12px; }
.notes-heading .mode { color: var(--soft); margin-right: -12px; }
.notes-heading > a:not(.back, .view-toggle):hover, .more-notes:hover, .note-state button {
  text-decoration: underline;
  text-underline-offset: 5px;
}
.notes-heading :is(.back, .mode, .view-toggle):hover { color: var(--accent); }
.notice { min-height: 44px; line-height: 44px; font-size: 14px; color: var(--accent); }
.timeline {
  width: min(100%, 704px);
  margin: 0 auto;
  padding-block: clamp(38px, 7svh, 82px) 72px;
}
.writing ~ .timeline { padding: 12px 0; }
.note-year + .note-year { margin-top: 52px; }
.note-year h2 {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 28px;
  color: var(--note-time);
  font: 600 21px/1.4 var(--mono);
  letter-spacing: .04em;
}
.note-year h2::after { content: ''; flex: 1; height: 1px; background: var(--line); }
.note-year h2 span { order: 1; color: var(--soft); letter-spacing: 0; font: 13px var(--body); }
.note-day { position: relative; padding-left: 24px; }
.note-day:not(:last-child) { padding-bottom: 32px; }
.note-day::before {
  content: '';
  position: absolute;
  width: 1px;
  left: 3px;
  top: 10px;
  bottom: -10px;
  background: var(--line);
}
.note-day:last-child::before { bottom: 8px; }
.note-day h3 {
  margin-bottom: 7px;
  color: var(--note-time);
  font: 14px/20px var(--mono);
}
.note-day h3::before {
  content: '';
  position: absolute;
  left: 0;
  top: 7px;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--note-mark);
}
article + article { margin-top: 24px; }
.note-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 6px;
  font-size: 13px;
  line-height: 24px;
  color: var(--soft);
  font-variant-numeric: tabular-nums;
}
.note-meta time { margin-right: auto; color: var(--note-time); font-family: var(--mono); }
.note-meta button { min-width: 40px; min-height: 40px; margin-block: -8px; }
.open-note { display: grid; place-items: center; margin-inline: -8px -12px; }
.note-meta button:not(.open-note):last-child:hover, .notes [role=alert] { color: var(--note-error); }
.note-state { color: var(--soft); font-size: 15px; }
.note-state:only-child { padding-top: 19svh; text-align: center; }
.note-state button { min-height: 44px; }
.more-notes { display: block; margin: 32px auto 0; min-height: 44px; font-size: 14px; color: var(--accent); }
@media (hover: hover) and (pointer: fine) {
  article:not(:hover, :focus-within) .note-meta button:not(.open-note) { opacity: 0; }
}
@media (max-width: 650px) {
  .notes { --notes-bar: 64px; }
  .notes-heading { gap: 6px; }
  .notes-heading .view-toggle { margin-right: -6px; }
  .notes-heading h1 { font-size: 23px; }
  .note-year h2 { font-size: 18px; margin-bottom: 23px; }
  .note-day { padding-left: 20px; }
  .note-day:not(:last-child) { padding-bottom: 26px; }
  .note-meta { gap: 8px; }
}
</style>
