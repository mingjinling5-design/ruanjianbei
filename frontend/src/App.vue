<template>
  <div class="app-viewport">
    <router-view v-slot="{ Component }">
      <transition :name="isUserRoute ? 'page-fade' : ''" mode="out-in">
        <component :is="Component" :key="isUserRoute ? route.path : undefined" />
      </transition>
    </router-view>
  </div>
  <!-- 嵌入态（工作台 iframe 内的详情页）隐藏内部新手教学入口，避免与工作台外层按钮重复。 -->
  <GuidedTour v-if="!embedded" />
  <ConfirmDialogHost />
</template>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { useThemeStore } from '@/stores/theme'
import GuidedTour from '@/components/onboarding/GuidedTour.vue'
import ConfirmDialogHost from '@/components/ConfirmDialogHost.vue'

const route = useRoute()
const isUserRoute = computed(() => route.path === '/user' || route.path.startsWith('/user/'))
const embedded = window.self !== window.top
const theme = useThemeStore()

onMounted(() => {
  theme.initTheme()
})
</script>

<style>
.app-viewport {
  min-height: 100vh;
  background: #f0f2f5;
}
.page-fade-enter-active {
  animation: page-fade-in 160ms ease-out;
}
.page-fade-leave-active {
  animation: page-fade-out 110ms ease-in;
}
@keyframes page-fade-in {
  from { opacity: 0; transform: translateY(3px); }
  to { opacity: 1; transform: translateY(0); }
}
@keyframes page-fade-out {
  from { opacity: 1; }
  to { opacity: 0; }
}
</style>
