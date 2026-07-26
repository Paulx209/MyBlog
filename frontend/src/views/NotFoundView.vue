<script setup lang="ts">
import { ArrowLeft, Compass, Sprout } from '@lucide/vue'
import { RouterLink } from 'vue-router'
</script>

<template>
  <section class="public-not-found" aria-labelledby="not-found-title">
    <div class="public-not-found-mark" aria-hidden="true">
      <span>404</span>
      <Compass :size="28" />
    </div>
    <p class="public-not-found-kicker">Lost between the leaves</p>
    <h1 id="not-found-title">这页还没被写进目录</h1>
    <p>这个地址不存在，或内容已经移动。你可以回到首页，也可以从文章索引继续寻找。</p>
    <div class="public-not-found-actions">
      <RouterLink class="public-not-found-primary" to="/">
        <ArrowLeft :size="16" aria-hidden="true" />
        返回首页
      </RouterLink>
      <RouterLink class="public-not-found-secondary" to="/explore">
        <Sprout :size="16" aria-hidden="true" />
        探索文章
      </RouterLink>
    </div>
  </section>
</template>
