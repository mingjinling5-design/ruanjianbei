<template>
  <router-view />
  <GuidedTour />
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import { useThemeStore } from '@/stores/theme'
import GuidedTour from '@/components/onboarding/GuidedTour.vue'

const theme = useThemeStore()

onMounted(() => {
  theme.initTheme()
})
</script>
