<script setup lang="ts">
import { computed, onMounted, onBeforeUnmount, ref } from 'vue'
import { X, ArrowUpRight, Clock3, MapPin } from '@lucide/vue'
import { api, type VisitorDetail, type VisitStep } from '@/services/api'
import { area, duration, pageLabel, stamp } from '@/services/visitorAnalytics'

const props = defineProps<{ id: number }>()
const emit = defineEmits<{ close: [] }>()
const dialog = ref<HTMLDialogElement>()
const data = ref<VisitorDetail>()
const client = computed(() => data.value?.steps[0]?.client)
const busy = ref(false)
const error = ref(false)
const controller = new AbortController()
const groups = computed(() => {
  const visits = new Map<number, VisitStep[]>()
  for (const step of data.value?.steps ?? []) {
    const group = visits.get(step.session) ?? []
    group.push(step)
    visits.set(step.session, group)
  }
  return [...visits.values()].map(steps => steps.reverse())
})
async function load() {
  if (busy.value) return
  busy.value = true
  error.value = false
  try {
    const next = await api.visitorDetail(props.id, data.value?.steps.at(-1)?.id, controller.signal)
    if (data.value) next.steps = [...data.value.steps, ...next.steps]
    data.value = next
  } catch { error.value = true }
  finally { busy.value = false }
}
onMounted(() => {
  dialog.value?.showModal()
  void load()
})
onBeforeUnmount(() => {
  controller.abort()
  dialog.value?.close()
})
</script>

<template>
  <dialog ref="dialog" class="journey" aria-labelledby="visitor-title" @close="emit('close')"
    @click.self="dialog?.close()">
    <div class="sheet">
      <div class="sheet-head">
        <h2 id="visitor-title">访客 #{{ id }}</h2>
        <button type="button" class="icon-button" aria-label="关闭访客详情" autofocus @click="dialog?.close()">
          <X :size="20"/>
        </button>
      </div>
      <template v-if="data && client">
        <div class="summary">
          <span><b>{{ data.visits }}</b> 次来访</span>
          <span><b>{{ data.views }}</b> 次浏览</span>
          <span><b>{{ duration(data.seconds) }}</b> 停留</span>
        </div>
        <dl>
          <dt>首次记录</dt><dd>{{ stamp(data.firstSeen) }}</dd>
          <dt>最近活动</dt><dd>{{ stamp(data.lastSeen) }}</dd>
          <dt>最近 IP</dt><dd>{{ client.ip }}</dd>
          <dt>大致地区</dt><dd>{{ area(client) }} {{ client.isp }}</dd>
          <dt>设备环境</dt><dd>{{ [client.device, client.os, client.browser, client.screen].filter(Boolean).join(' · ') }}</dd>
        </dl>
        <div class="v-heading"><h2>访问轨迹</h2><small>北京时间 · 新来访在前</small></div>
        <section v-for="steps in groups" :key="steps[0].session" class="session">
          <h3><Clock3 :size="14"/> {{ stamp(steps[0].time) }}<span>{{ steps[0].source || '直接或未知' }}</span></h3>
          <ol>
            <li v-for="(step,i) in steps" :key="step.id">
              <div class="step"><time>{{ step.time.slice(11,19) }}</time><strong>{{ pageLabel(step.path, step.title) }}</strong></div>
              <p>{{ duration(step.seconds) }}<template v-if="step.path.startsWith('/posts/')"> · 滚动 {{ step.progress }}%</template></p>
              <p v-if="!i || steps[i-1].client.ip !== step.client.ip" class="meta">
                <MapPin :size="13"/>{{ area(step.client) }} · {{ step.client.ip }} · {{ step.client.browser }} / {{ step.client.os }}
              </p>
              <p v-if="step.outbound" class="meta"><ArrowUpRight :size="14"/>前往 {{ step.outbound }}</p>
            </li>
          </ol>
        </section>
      </template>
      <p v-if="busy" role="status">正在读取轨迹…</p>
      <button v-else-if="error || data?.more" type="button" class="v-btn" @click="load">
        {{ error ? '加载失败，重试' : '加载更早记录' }}
      </button>
    </div>
  </dialog>
</template>

<style scoped>
.journey { position:fixed;inset:0 0 0 auto;margin:0;width:min(520px,100vw);height:100dvh;max-height:none;max-width:100vw;border:none;color:inherit;padding:0;overscroll-behavior:contain }
.journey::backdrop { background:#0f291a4f; backdrop-filter:blur(2px) }
.sheet { padding:0 clamp(18px,5vw,30px) 36px;min-height:100%;background:#fff;font-size:14px;overflow-wrap:anywhere }
.sheet-head,.summary,.step,h3,.meta { display:flex;align-items:center;gap:9px }
.sheet-head { position:sticky;top:0;background:#fffffff5;padding:20px 0 16px;justify-content:space-between;z-index:1 }
.sheet-head h2 { font-size:21px }
.summary { padding:19px 14px;justify-content:space-around;background:#eef5ef;border-radius:14px;color:var(--v-muted);font-size:12px;text-align:center }
.summary b { display:block;font-size:16px;color:var(--v-green);margin-bottom:6px }
dl { display:grid; grid-template-columns:76px minmax(0,1fr);row-gap:10px;margin:24px 0 30px;line-height:1.5 }
dt,time,p { color:var(--v-muted);font-size:13px }
dd { margin:0 }
.session { margin-top:18px }
h3 { flex-wrap:wrap;font-size:13px;background:#f5f7f3;border-radius:8px;padding:10px 12px;color:#36543c }
h3 span { margin-left:auto;font-weight:400 }
ol { list-style:none;margin:20px 0 0 16px;padding:0 }
li { position:relative;padding:0 0 24px 20px;border-left:1px solid #d5e3d6 }
li:last-child { border-color:transparent }
li::before { content:'';position:absolute;left:-5px;top:5px;width:7px;height:7px;border-radius:50%;background:#55936a;box-shadow:0 0 0 4px #edf6eb;border:1px solid white }
.step { align-items:baseline }
time { font-variant-numeric:tabular-nums }
p { margin:6px 0 0;line-height:1.6 }
.meta { gap:4px;font-size:12px;align-items:start }
.meta svg { flex-shrink:0;margin-top:3px }
</style>
