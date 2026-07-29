import { promises as fs } from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const scriptDir = path.dirname(fileURLToPath(import.meta.url))
const frontendRoot = path.resolve(scriptDir, '..', 'frontend')
const allowedRootFiles = new Set([
  'index.html',
  'vite.config.ts',
  'package.json',
  'package-lock.json',
  'README.md',
  'API_INTERFACE.md',
  'DESIGN.md',
  'soul.md',
  'tsconfig.json',
  'tsconfig.node.json',
  '.env.development',
  '.env.production'
])

const blockedPatterns = [
  /(^|[\\/])src[\\/]views[\\/]legacy([\\/]|$)/,
  /(^|[\\/])LegacySiteFrameView\.vue$/,
  /(^|[\\/])UserSiteView\.vue$/,
  /(^|[\\/])WorkbenchHtmlView\.vue$/,
  /(^|[\\/])(workorder-detail|device-detail|attachment-detail|knowledge-detail)\.html$/,
  /(^|[\\/])api-interface\.js$/
]

const allowedRawLegacyScripts = new Set([
  'src/legacy/scripts/api-interface.js'
])

const ignoredDirectories = new Set([
  '.git',
  '.vite',
  'coverage',
  'del',
  'dist',
  'node_modules',
  'playwright-report',
  'test-results'
])

const allowedPublicExtensions = new Set([
  '.avif', '.css', '.gif', '.ico', '.jpeg', '.jpg', '.json', '.map',
  '.png', '.svg', '.txt', '.webmanifest', '.webp', '.woff', '.woff2', '.xml'
])

const allowedPublicScripts = new Set(['sw.js'])

async function walk(dir, results = []) {
  const entries = await fs.readdir(dir, { withFileTypes: true })
  for (const entry of entries) {
    const absolute = path.join(dir, entry.name)
    if (entry.isDirectory()) {
      if (ignoredDirectories.has(entry.name)) continue
      await walk(absolute, results)
    } else {
      results.push(absolute)
    }
  }
  return results
}

const files = await walk(frontendRoot)
const violations = []

for (const file of files) {
  const relative = path.relative(frontendRoot, file)
  const normalized = relative.split(path.sep).join('/')
  if (allowedRawLegacyScripts.has(normalized)) continue
  if (normalized.startsWith('public/')) {
    const publicPath = normalized.slice('public/'.length)
    const extension = path.extname(publicPath).toLowerCase()
    if (!allowedPublicScripts.has(publicPath) && !allowedPublicExtensions.has(extension)) {
      violations.push(normalized)
    }
    continue
  }
  if (blockedPatterns.some((pattern) => pattern.test(normalized))) violations.push(normalized)
  if (path.dirname(normalized) === '.' && normalized !== 'index.html') {
    if (normalized.endsWith('.html') || normalized.endsWith('.js')) violations.push(normalized)
  }
}

const uniqueViolations = [...new Set(violations)].sort()
if (uniqueViolations.length) {
  console.error('[frontend-entry-check] Unexpected legacy/static entry files found:')
  for (const item of uniqueViolations) console.error(` - ${item}`)
  process.exit(1)
}

console.log('[frontend-entry-check] OK: only the Vue entry remains outside del/')
