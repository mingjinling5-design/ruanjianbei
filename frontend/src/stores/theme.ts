import { computed, ref, watch } from 'vue'
import { defineStore } from 'pinia'
import type { ThemeMode } from '@/types'

const STORAGE_KEY = 'soe-theme-mode'
const themeModes: ThemeMode[] = ['system', 'dark', 'light']

function isThemeMode(value: string | null): value is ThemeMode {
  return Boolean(value && themeModes.includes(value as ThemeMode))
}

export const useThemeStore = defineStore('theme', () => {
  const mode = ref<ThemeMode>('system')
  const systemTheme = ref<'dark' | 'light'>('dark')
  let mediaQuery: MediaQueryList | undefined

  const resolvedTheme = computed<'dark' | 'light'>(() => (mode.value === 'system' ? systemTheme.value : mode.value))
  const modeLabel = computed(() => ({
    system: '跟随系统',
    dark: '深色',
    light: '浅色'
  }[mode.value]))

  function applyTheme() {
    document.documentElement.dataset.theme = resolvedTheme.value
    document.documentElement.style.colorScheme = resolvedTheme.value
  }

  function syncSystemTheme() {
    systemTheme.value = mediaQuery?.matches ? 'dark' : 'light'
  }

  function initTheme() {
    const savedMode = localStorage.getItem(STORAGE_KEY)
    mode.value = isThemeMode(savedMode) ? savedMode : 'system'
    mediaQuery = window.matchMedia('(prefers-color-scheme: dark)')
    syncSystemTheme()
    mediaQuery.addEventListener('change', syncSystemTheme)
    applyTheme()
  }

  function setMode(nextMode: ThemeMode) {
    mode.value = nextMode
    localStorage.setItem(STORAGE_KEY, nextMode)
    applyTheme()
  }

  function cycleMode() {
    const current = themeModes.indexOf(mode.value)
    setMode(themeModes[(current + 1) % themeModes.length])
  }

  watch(resolvedTheme, applyTheme)

  return {
    mode,
    resolvedTheme,
    modeLabel,
    initTheme,
    setMode,
    cycleMode
  }
})
