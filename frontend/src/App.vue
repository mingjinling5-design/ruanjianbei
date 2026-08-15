<template>
  <router-view />
  <!-- 嵌入态（工作台 iframe 内的详情页）隐藏内部新手教学入口，避免与工作台外层按钮重复。 -->
  <GuidedTour v-if="!embedded" />
  <ConfirmDialogHost />
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import { useThemeStore } from '@/stores/theme'
import GuidedTour from '@/components/onboarding/GuidedTour.vue'
import ConfirmDialogHost from '@/components/ConfirmDialogHost.vue'

const embedded = window.self !== window.top
const theme = useThemeStore()

onMounted(() => {
  theme.initTheme()
})
</script>
