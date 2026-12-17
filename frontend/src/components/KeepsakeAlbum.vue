<script setup lang="ts">
import { Download, X } from '@lucide/vue'
import { computed, nextTick, ref, watch } from 'vue'
import { album, clearAlbum, localOnly, scenes, stickers, type Scene, type Sticker } from '@/services/keepsakes'
import TravelSticker from './TravelSticker.vue'
import { paintPostcard } from '@/services/postcard'

const dialog = ref<HTMLDialogElement>()
const print = ref<HTMLCanvasElement>()
const data = ref(album())
const scene = ref<Scene>('day')
const selected = ref<Sticker>('hello')
const showingWall = ref(true)
const confirming = ref(false)
const news = ref('')
const count = computed(() => Object.keys(data.value.awards).length)
const scenesOwned = computed(() => (Object.keys(scenes) as Scene[]).filter(k => data.value.cards[k]))
const temporary = ref(false)
let trigger: HTMLElement | null = null

async function open(gift?: { scene: Scene, earned: Sticker[] }) {
  data.value = album()
  temporary.value = localOnly()
  confirming.value = false
  scene.value = gift?.scene || scenesOwned.value[0] || 'day'
  selected.value = gift?.earned[0] || 'hello'
  showingWall.value = !gift
  news.value = gift?.earned.length ? '新贴纸 · ' + gift.earned.map(k => stickers[k][0]).join('、') : ''
  trigger = document.activeElement instanceof HTMLElement ? document.activeElement : null
  await nextTick()
  dialog.value?.showModal()
}
defineExpose({ open })

function paint() {
  const date = data.value.cards[scene.value]
  if (print.value && date) paintPostcard(print.value, scene.value, date, location.host)
}
watch([print, scene, data], paint, { flush: 'post' })

function save() {
  if (!print.value) return
  const link = document.createElement('a')
  link.download = `etge-${scene.value}-${data.value.cards[scene.value]}.png`
  link.href = print.value.toDataURL('image/png')
  link.click()
}
function erase() {
  clearAlbum()
  data.value = album()
  showingWall.value = true
  confirming.value = false
  news.value = ''
}
</script>

<template>
  <dialog ref="dialog" class="keepsake-dialog" aria-label="我的纪念册" @click.self="dialog?.close()" @close="trigger?.focus()">
    <section>
      <header>
        <button type="button" :aria-pressed="!showingWall" @click="showingWall = false">明信片</button>
        <button type="button" :aria-pressed="showingWall" @click="showingWall = true">贴纸墙 <small>{{ count }} / {{ Object.keys(stickers).length }}</small></button>
        <button type="button" class="album-close" aria-label="关闭纪念册" @click="dialog?.close()"><X :size="20" /></button>
      </header>
      <template v-if="showingWall">
        <div class="sticker-board">
          <button v-for="(item, id, index) in stickers" :key="id" type="button"
            :aria-pressed="selected === id" :class="{ locked: !data.awards[id] }"
            @click="selected = id">
            <span :style="{ '--angle': (index % 2 ? 7 : -8) + 'deg' }">
              <TravelSticker :id="id" />
            </span>
            {{ item[0] }}
          </button>
        </div>
        <p aria-live="polite">{{ stickers[selected][1] }} · {{ data.awards[selected] || '尚未获得' }}</p>
      </template>
      <template v-else-if="scenesOwned.length">
        <canvas ref="print" role="img" :aria-label="'北京 · ' + scenes[scene] + '明信片，' + data.cards[scene]"></canvas>
        <div class="album-actions">
          <button v-for="id in scenesOwned" :key="id" type="button" :aria-pressed="id === scene" @click="scene = id">{{ scenes[id] }}</button>
          <button class="save-print" type="button" @click="save"><Download :size="16" />保存明信片</button>
        </div>
        <p v-if="news" role="status">{{ news }}</p>
      </template>
      <p v-else>在名片正面打个招呼，收一张来自北京的明信片。</p>
      <footer>
        <template v-if="confirming">
          清空本机的明信片、贴纸和进度？
          <button type="button" @click="confirming = false">取消</button>
          <button type="button" @click="erase">确认清空</button>
        </template>
        <template v-else>
          {{ temporary ? '浏览器存储不可用，仅本次有效' : '纪念册只保存在当前浏览器' }}
          <button type="button" @click="confirming = true">清空</button>
        </template>
      </footer>
    </section>
  </dialog>
</template>
