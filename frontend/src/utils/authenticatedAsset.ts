const protectedAssetPattern = /^\/api\/(?:knowledge\/images\/\d+\/file|knowledge\/documents\/\d+\/file|attachments\/\d+\/file)(?:[?#].*)?$/i

export function isProtectedAssetUrl(value: string) {
  return protectedAssetPattern.test(String(value || '').trim())
}

export function createAuthenticatedAssetLoader() {
  const cache = new Map<string, string>()
  const pending = new Map<string, Promise<string>>()
  let disposed = false

  async function load(rawUrl: string) {
    const url = String(rawUrl || '').trim()
    if (disposed || !isProtectedAssetUrl(url)) return disposed ? '' : url

    const cached = cache.get(url)
    if (cached) return cached

    const inFlight = pending.get(url)
    if (inFlight) return inFlight

    const request = (async () => {
      try {
        const token = localStorage.getItem('token')
        if (!token) return ''

        const response = await fetch(url, {
          headers: { Authorization: `Bearer ${token}` }
        })
        if (!response.ok) return ''

        const objectUrl = URL.createObjectURL(await response.blob())
        if (disposed) {
          URL.revokeObjectURL(objectUrl)
          return ''
        }
        cache.set(url, objectUrl)
        return objectUrl
      } catch {
        return ''
      }
    })().finally(() => pending.delete(url))

    pending.set(url, request)
    return request
  }

  function get(rawUrl: string) {
    return cache.get(String(rawUrl || '').trim()) || ''
  }

  function revokeAll() {
    disposed = true
    cache.forEach((url) => URL.revokeObjectURL(url))
    cache.clear()
    pending.clear()
  }

  return { get, load, revokeAll }
}
