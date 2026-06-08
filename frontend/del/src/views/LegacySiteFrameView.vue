<template>
  <section class="legacy-site-frame">
    <iframe :src="frameSrc" :title="frameTitle" />
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()

// Legacy iframe shell is reserved for admin/static fallback pages only.
const frameSrc = computed(() => String(route.meta.frameSrc || '/admin/index.html'))
const frameTitle = computed(() => String(route.meta.frameTitle || '智能设备检修系统 - 管理员端'))
</script>

<style scoped>
.legacy-site-frame {
  width: 100%;
  height: 100vh;
  overflow: hidden;
  background: #f0f2f5;
}

.legacy-site-frame iframe {
  display: block;
  width: 100%;
  height: 100%;
  border: 0;
  background: #f0f2f5;
}
</style>
