<script setup lang="ts">
import {useRoute} from 'vue-router'
defineProps<{timeline:boolean}>()
const route=useRoute()
function destination(vine:boolean) {
  return {path:route.path, query:{...route.query, view:vine ? 'timeline' : route.name==='archive' ? 'list' : undefined}}
}
</script>
<template>
  <div class="switch" aria-label="文章浏览方式" role="group">
    <RouterLink :to="destination(false)" :aria-current="timeline ? false : 'page'"
      aria-label="列表浏览" :title="route.name==='archive'?'按年列表':'最新与近期文章'">
      <svg aria-hidden="true"><use href="#grid"/></svg>
    </RouterLink>
    <RouterLink :to="destination(true)" :aria-current="timeline ? 'page' : false"
      aria-label="时间线浏览" title="时间线浏览">
      <svg aria-hidden="true"><use href="#vine"/></svg>
    </RouterLink>
  </div>
</template>
