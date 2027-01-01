<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'

import { api, ApiError, type ShortNoteResponse } from '@/services/api'
import { NOTE_LIMIT, noteLength } from '@/services/shortNotes'
import { useAuthStore } from '@/stores/auth'

const props = defineProps<{ note?: ShortNoteResponse }>()
const emit = defineEmits<{ saved: [note: ShortNoteResponse], cancel: [] }>()
const input = ref<HTMLTextAreaElement>()
const draftKey = `etge:note:${useAuthStore().user?.id}:${props.note?.id ?? 'new'}`
const content = ref(props.note?.content ?? '')
const saving = ref(false)
const error = ref('')
const draft = ref<'stored' | 'failed' | ''>('')
const shortcut = /Mac|iPhone|iPad/.test(navigator.platform) ? '⌘ + Enter' : 'Ctrl + Enter'
const count = computed(() => noteLength(content.value))
const canSave = computed(() => !saving.value && count.value > 0 && count.value <= NOTE_LIMIT
  && content.value.trim() !== props.note?.content)

// Keep unfinished text in this tab through a refresh or a session timeout.
onMounted(() => {
  try {
    content.value = sessionStorage.getItem(draftKey) ?? content.value
  } catch { /* Storage is optional. */ }
  input.value?.focus()
})

watch(content, value => {
  error.value = ''
  try {
    if (value && value !== props.note?.content) {
      sessionStorage.setItem(draftKey, value)
      draft.value = 'stored'
    } else {
      sessionStorage.removeItem(draftKey)
      draft.value = ''
    }
  } catch {
    draft.value = value && value !== props.note?.content ? 'failed' : ''
  }
}, { flush: 'sync' })

function cancel() {
  content.value = props.note?.content ?? ''
  emit('cancel')
}

async function save() {
  if (!canSave.value) return
  saving.value = true
  error.value = ''
  try {
    const text = content.value.trim()
    const result = props.note ? await api.updateNote(props.note.id, text) : await api.publishNote(text)
    content.value = ''
    emit('saved', result)
  } catch (cause) {
    error.value = cause instanceof ApiError ? cause.message : '保存失败，请检查网络后重试。'
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <form class="note-editor" :class="{ inline: note }" :aria-busy="saving" @submit.prevent="save">
    <textarea ref="input" v-model="content" :readonly="saving" :rows="note ? 3 : 4"
      :aria-label="note ? '编辑小记' : '小记正文'" placeholder="此刻想记下什么？"
      :aria-invalid="count > NOTE_LIMIT" :aria-describedby="note ? 'edit-count' : 'note-count'"
      @keydown.ctrl.enter.prevent="!$event.isComposing && save()"
      @keydown.meta.enter.prevent="!$event.isComposing && save()"/>
    <div class="actions">
      <span :id="note ? 'edit-count' : 'note-count'" class="count" :class="{ over: count > NOTE_LIMIT }">
        {{ count }} / {{ NOTE_LIMIT }}
      </span>
      <span v-if="draft === 'stored' && !note && count <= NOTE_LIMIT" class="draft"
        title="草稿仅在当前标签页保留">已暂存</span>
      <button v-if="note" class="cancel" type="button" :disabled="saving" @click="cancel">取消</button>
      <button class="save" type="submit" :disabled="!canSave" aria-keyshortcuts="Control+Enter Meta+Enter"
        :title="shortcut">
        {{ saving ? '保存中…' : note ? '保存修改' : '公开发布' }}
      </button>
    </div>
    <p v-if="error" class="over" role="alert">{{ error }}</p>
    <p v-else-if="draft === 'failed'" class="over" role="status">草稿暂存失败，离开前请复制正文。</p>
  </form>
</template>

<style scoped>
.note-editor {
  padding: 16px 19px 12px;
  border: 1px solid var(--line);
  border-radius: 9px;
}
.note-editor:focus-within { border-color: var(--accent); }
.note-editor textarea {
  display: block;
  width: 100%;
  min-height: 4lh;
  max-height: clamp(144px, 46svh, 540px);
  field-sizing: content;
  resize: none;
  border: 0;
  padding: 0;
  color: var(--ink);
  caret-color: var(--accent);
  font: 18px/1.9 var(--body);
  background: transparent;
  overflow-wrap: anywhere;
}
.inline textarea { min-height: 3lh; }
.note-editor textarea:focus-visible { outline: none; }
textarea::placeholder { color: var(--soft); }
.actions {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-top: 14px;
  color: var(--soft);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}
.actions button { min-height: 40px; font-size: 14px; }
.actions .save, .actions .cancel { margin-left: auto; }
.actions .cancel + .save { margin-left: 0; }
.actions .save {
  padding-inline: 16px;
  color: var(--bg);
  background: var(--accent);
  border-radius: 6px;
}
.actions .save:enabled:hover { background: var(--plate); }
.actions .save:disabled { background: var(--wash); color: var(--soft); opacity: 1; }
.over { color: var(--note-error); }
p.over { margin-top: 10px; font-size: 14px; }
@media (max-width: 650px) {
  .note-editor { padding: 12px 14px 10px; }
  .note-editor textarea { font-size: 16px; }
  .actions { gap: 10px; }
  .actions .save { padding-inline: 13px; }
}
</style>
