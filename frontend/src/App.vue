<template>
  <router-view />
  <GuidedTour />
  <ConfirmDialogHost />
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import { useThemeStore } from '@/stores/theme'
import GuidedTour from '@/components/onboarding/GuidedTour.vue'
import ConfirmDialogHost from '@/components/ConfirmDialogHost.vue'

const theme = useThemeStore()

onMounted(() => {
  theme.initTheme()
})
</script>
