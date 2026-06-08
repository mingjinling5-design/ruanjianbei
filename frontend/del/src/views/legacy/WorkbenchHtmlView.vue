<!--
  Deprecated: whole-page HTML injection was only a temporary migration aid.
  The official ordinary-user /user workbench must render UserWorkbenchView.vue, not this component.
-->
<template>
  <div ref="hostRef" class="workbench-html-host" />
</template>

<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'

const WORKBENCH_HTML_URL = '/工作台.html'
const SCRIPT_LOAD_ATTR = 'data-workbench-html-src'

const hostRef = ref<HTMLElement>()
let previousBodyClass = ''
let previousBodyStyle = ''

function resolveAssetUrl(value: string) {
  if (!value) return ''
  try {
    return new URL(value, window.location.origin + '/').toString()
  } catch {
    return value
  }
}

function appendStyle(node: HTMLStyleElement) {
  const style = document.createElement('style')
  style.setAttribute('data-workbench-html', 'true')
  style.textContent = node.textContent || ''
  document.head.appendChild(style)
}

function appendLink(node: HTMLLinkElement) {
  const href = resolveAssetUrl(node.getAttribute('href') || '')
  const alreadyLoaded = Array.from(document.head.querySelectorAll('link[data-workbench-html-link]'))
    .some((item) => item.getAttribute('data-workbench-html-link') === href)
  if (!href || alreadyLoaded) return
  const link = document.createElement('link')
  Array.from(node.attributes).forEach((attr) => link.setAttribute(attr.name, attr.value))
  link.href = href
  link.setAttribute('data-workbench-html-link', href)
  document.head.appendChild(link)
}

function executeInlineScript(node: HTMLScriptElement) {
  const script = document.createElement('script')
  script.textContent = node.textContent || ''
  document.body.appendChild(script)
  script.remove()
}

function loadExternalScript(node: HTMLScriptElement) {
  const src = resolveAssetUrl(node.getAttribute('src') || '')
  if (!src) return Promise.resolve()
  const existing = Array.from(document.querySelectorAll(`script[${SCRIPT_LOAD_ATTR}]`))
    .find((item) => item.getAttribute(SCRIPT_LOAD_ATTR) === src) as HTMLScriptElement | undefined
  if (existing?.dataset.loaded === 'true') return Promise.resolve()
  return new Promise<void>((resolve, reject) => {
    const script = existing || document.createElement('script')
    if (!existing) {
      Array.from(node.attributes).forEach((attr) => {
        if (attr.name !== 'src' && attr.name !== 'defer') script.setAttribute(attr.name, attr.value)
      })
      script.src = src
      script.setAttribute(SCRIPT_LOAD_ATTR, src)
      document.body.appendChild(script)
    }
    script.addEventListener('load', () => {
      script.dataset.loaded = 'true'
      resolve()
    }, { once: true })
    script.addEventListener('error', () => reject(new Error(`Failed to load ${src}`)), { once: true })
  })
}

async function mountWorkbenchHtml() {
  const host = hostRef.value
  if (!host) return
  const response = await fetch(WORKBENCH_HTML_URL, { cache: 'no-store' })
  const html = await response.text()
  const doc = new DOMParser().parseFromString(html, 'text/html')

  previousBodyClass = document.body.className
  previousBodyStyle = document.body.getAttribute('style') || ''
  document.body.className = doc.body.className
  document.body.setAttribute('style', doc.body.getAttribute('style') || '')
  document.title = doc.title || document.title

  doc.head.querySelectorAll('style').forEach((node) => appendStyle(node as HTMLStyleElement))
  doc.head.querySelectorAll('link[rel="stylesheet"]').forEach((node) => appendLink(node as HTMLLinkElement))

  host.innerHTML = doc.body.innerHTML
  await nextTick()

  doc.head.querySelectorAll('script:not([src])').forEach((node) => executeInlineScript(node as HTMLScriptElement))

  const headExternalScripts = Array.from(doc.head.querySelectorAll('script[src]')) as HTMLScriptElement[]
  for (const script of headExternalScripts) {
    await loadExternalScript(script)
  }

  const bodyScripts = Array.from(doc.body.querySelectorAll('script')) as HTMLScriptElement[]
  for (const script of bodyScripts) {
    if (script.src || script.getAttribute('src')) {
      await loadExternalScript(script)
    } else {
      executeInlineScript(script)
    }
  }

  document.dispatchEvent(new Event('DOMContentLoaded', { bubbles: true }))
}

onMounted(() => {
  mountWorkbenchHtml().catch((error) => {
    console.error('工作台页面迁移挂载失败', error)
  })
})

onBeforeUnmount(() => {
  document.body.className = previousBodyClass
  if (previousBodyStyle) {
    document.body.setAttribute('style', previousBodyStyle)
  } else {
    document.body.removeAttribute('style')
  }
})
</script>

<style scoped>
.workbench-html-host {
  min-height: 100vh;
}
</style>
