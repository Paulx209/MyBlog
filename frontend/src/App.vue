<script setup lang="ts">
import { useRoute } from 'vue-router'
import VisitPrivacy from '@/components/VisitPrivacy.vue'
import { publicPath } from '@/services/visitTracking'

const route = useRoute()
</script>

<template>
  <RouterView />
  <VisitPrivacy v-if="publicPath(route)" />
</template>
