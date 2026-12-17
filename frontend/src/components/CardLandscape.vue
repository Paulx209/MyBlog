<script setup lang="ts">
import { onUnmounted, ref, watch } from 'vue'
import { cardFestival, type cardSky } from '@/services/authorCard'

const props = defineProps<{ sky: ReturnType<typeof cardSky> }>()
const festival = ref(cardFestival(new Date()))
watch(() => props.sky, () => { festival.value = cardFestival(new Date()) })
const effect = ref('')
let reset: number
function play(name: string) {
  clearTimeout(reset)
  effect.value = name
  reset = window.setTimeout(() => { effect.value = '' }, 2400)
}
onUnmounted(() => clearTimeout(reset))
</script>

<template>
  <div class="card-landscape" :class="effect">
    <button v-if="!sky.rain && !sky.snow" class="sky-target" type="button"
      :aria-label="sky.day ? '点亮太阳' : '划过一颗流星'" @click="play(sky.day ? 'sunburst' : 'shooting')"></button>
    <button class="temple-target" type="button" aria-label="点亮天坛" @click="play('lighting')"></button>
    <svg viewBox="0 0 320 184" fill="currentColor" aria-hidden="true">
      <g v-if="festival === 'spring'" class="temple-fireworks">
        <g v-for="(pos, i) in ['58 43','248 42','126 24']" :key="pos" :transform="'translate(' + pos + ')'">
          <path v-for="n in 12" :key="n" :transform="'rotate(' + n*30 + ')'" d="M0-4V-24"
            stroke="currentColor" stroke-width="2" stroke-linecap="round" :style="{ animationDelay: i * 1.7 + 's' }" />
        </g>
      </g>
      <g v-if="!sky.rain && !sky.snow">
        <g v-if="sky.day">
          <circle class="temple-halo" cx="232" cy="72" r="38" opacity=".08" />
          <circle cx="232" cy="72" r="30" opacity=".23" />
          <g class="temple-flock" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round">
            <path class="temple-bird" d="M76 35q6-1 9 4 2-6 9-7" />
            <path class="temple-bird" d="M97 46q5-1 7 3 1-4 7-6" />
            <path class="temple-bird" d="M53 52q5 0 7 4 2-5 8-6" />
          </g>
        </g>
        <g v-else>
          <circle class="temple-halo" cx="236" cy="51" r="31" opacity=".09" />
          <path d="M241 30a22 22 0 1 0 16 30A21 21 0 0 1 241 30Z" opacity=".76" />
          <path v-for="(point, i) in ['46 35','82 61','104 17','177 34','283 22','271 68']" :key="point"
            :transform="'translate(' + point + ')'" class="temple-star" :style="{ animationDelay: -i * 1.37 + 's' }"
            d="M0-4Q.6-.5 3.6 0Q.6.5 0 4Q-.6.5-3.6 0Q-.6-.5 0-4" />
          <path class="temple-meteor" d="M168 6l-42 21-2 2 4-1Z" opacity="0" />
        </g>
      </g>
      <g fill="none" stroke="currentColor" stroke-linecap="round" opacity=".58">
        <path class="temple-cloud" d="M16 71h43m-29-6h46m13 33h50" />
        <path class="temple-cloud" d="M197 80h69m-20 6h46m-53-12h36" />
      </g>
      <!-- Distant hills sit behind the Hall of Prayer for Good Harvests. -->
      <path d="M0 91Q30 73 62 97T140 110T218 102Q260 109 281 86T320 74V184H0Z" opacity=".12" />
      <path d="M0 104Q35 87 83 119T199 125Q245 89 278 104L320 91V184H0Z" opacity=".21" />
      <path d="M0 132Q49 112 96 132T213 143Q259 116 320 116V184H0Z" opacity=".25" />
      <g transform="translate(148 0)">
        <path d="M-2 60v-6l2-7 2 7v6zM-30 79Q-8 70 0 59 8 70 30 79Q0 84-30 79M-36 98Q-14 94 0 83 14 94 36 98Q0 104-36 98M-43 118Q-21 114 0 102 21 114 43 118Q0 124-43 118" />
        <path d="M-22 81h44v12h-44zM-27 100h54v13h-54zM-33 120h66v20h-66z" opacity=".48" />
        <path d="M-21 80v13m42-13v13m-47 8v12m52-12v12m-58 8v18m64-18v18m-53-18v18m42-18v18m-32-18v18m22-18v18" stroke="currentColor" stroke-width="2.5" />
        <path d="M-6 125h12v15H-6zM-40 139h80v5h-80zM-48 146h96v5h-96zM-56 153H56v6H-56z"/>
        <g v-if="!sky.day || effect === 'lighting'" class="temple-windows">
          <path v-for="x in [-29, -19, 13, 23]" :key="x" :d="'M' + x + ' 125h6v12h-6z'" />
          <path d="M-4 138v-10a4 4 0 0 1 8 0v10Z" />
        </g>
        <g v-for="(x, index) in [-39, 39]" :key="x" :transform="'translate(' + x + ' 119)'">
          <g class="temple-lantern" :class="{ lit: !sky.day }" :style="{ '--delay': index * .4 + 's' }">
            <path d="M0 0v4m0 8v5" stroke="currentColor" stroke-width="1.2" />
            <rect x="-3.8" y="3.5" width="7.6" height="8.5" rx="3.5" />
          </g>
        </g>
      </g>
      <path d="M0 136Q57 130 122 157T256 149Q295 139 320 145V184H0Z" opacity=".8"/>
      <path d="M0 166Q70 143 136 164T252 167T320 158V184H0Z" />
      <g v-if="sky.rain || sky.snow || festival === 'christmas'" :class="sky.snow || festival === 'christmas' ? 'temple-snow' : 'temple-rain'">
        <path v-for="n in 24" :key="n" class="temple-drop" :style="{ animationDelay: -n * .73 + 's' }"
          :d="'M' + (n * 83 % 320) + ' 0' + (sky.snow || festival === 'christmas' ? 'v.2' : 'l-2 7')" />
      </g>
    </svg>
  </div>
</template>
