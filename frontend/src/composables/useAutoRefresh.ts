import { onBeforeUnmount, onMounted, ref } from 'vue'

export const DEFAULT_AUTO_REFRESH_INTERVAL = 30_000

type RefreshCallback = () => void | Promise<unknown>

type AutoRefreshOptions = {
  intervalMs?: number
  refreshOnVisible?: boolean
}

/**
 * Refresh the current page's live data without reloading the document. Calls are
 * paused while the tab is hidden and overlap is prevented when an API is slow.
 */
export function useAutoRefresh(refresh: RefreshCallback, options: AutoRefreshOptions = {}) {
  const intervalMs = Math.max(10_000, options.intervalMs ?? DEFAULT_AUTO_REFRESH_INTERVAL)
  const refreshOnVisible = options.refreshOnVisible !== false
  const refreshing = ref(false)
  const lastRefreshedAt = ref<Date | null>(null)
  let timer: number | undefined
  let stopped = false

  async function refreshNow() {
    if (stopped || refreshing.value || document.visibilityState === 'hidden') return
    refreshing.value = true
    try {
      await refresh()
      lastRefreshedAt.value = new Date()
    } catch (error) {
      console.warn('[aifix] automatic page refresh failed', error)
    } finally {
      refreshing.value = false
    }
  }

  function clearTimer() {
    if (timer !== undefined) window.clearInterval(timer)
    timer = undefined
  }

  function schedule() {
    clearTimer()
    timer = window.setInterval(() => { void refreshNow() }, intervalMs)
  }

  function handleVisibilityChange() {
    if (document.visibilityState === 'visible' && refreshOnVisible) void refreshNow()
  }

  onMounted(() => {
    document.addEventListener('visibilitychange', handleVisibilityChange)
    schedule()
  })

  onBeforeUnmount(() => {
    stopped = true
    clearTimer()
    document.removeEventListener('visibilitychange', handleVisibilityChange)
  })

  return { refreshing, lastRefreshedAt, refreshNow }
}
