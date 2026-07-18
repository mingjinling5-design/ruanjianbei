import { expect, test, type Page } from '@playwright/test'
import './support/failure-screenshot'

type Role = 'user' | 'admin'

const routeGroups: Array<{ role: Role; routes: string[] }> = [
  {
    role: 'user',
    routes: [
      '/user/home',
      '/user/workbench',
      '/user/tasks',
      '/user/knowledge',
      '/user/devices',
      '/user/workorder-detail?id=1',
      '/user/device-detail?id=1',
      '/user/knowledge-detail?id=1',
      '/user/knowledge-category',
      '/user/knowledge-item-create',
      '/user/knowledge-library-create',
      '/user/attachment-detail?id=1',
      '/user/announcements',
      '/user/profile',
      '/user/settings',
    ],
  },
  {
    role: 'admin',
    routes: [
      '/admin/overview',
      '/admin/audit',
      '/admin/orders',
      '/admin/knowledge',
      '/admin/devices',
      '/admin/users',
      '/admin/announcements',
      '/admin/profile',
      '/admin/settings',
      '/admin/logs',
      '/admin/operations',
      '/admin/orders/dispatch',
      '/admin/users/teams',
      '/admin/audit/permits',
      '/admin/spare-parts',
      '/admin/devices/maintenance',
    ],
  },
]

const publicRoutes = ['/user/login', '/user/register', '/user/forgot', '/admin/login']

const viewports = [
  { name: 'desktop', width: 1440, height: 900 },
  { name: 'laptop', width: 1024, height: 768 },
  { name: 'tablet', width: 768, height: 1024 },
  { name: 'mobile', width: 390, height: 844 },
]

async function injectSession(page: Page, role: Role) {
  await page.addInitScript((sessionRole: Role) => {
    const payload = btoa(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 3600 }))
      .replace(/\+/g, '-')
      .replace(/\//g, '_')
      .replace(/=+$/, '')
    localStorage.setItem('token', `e2e.${payload}.signature`)
    localStorage.setItem('aifix-token', `e2e.${payload}.signature`)
    localStorage.setItem('username', sessionRole === 'admin' ? 'admin' : 'worker')
    localStorage.setItem('role', sessionRole)
  }, role)
}

async function collectLayoutIssues(page: Page) {
  return page.evaluate(() => {
    const viewportWidth = document.documentElement.clientWidth
    const tolerance = 2
    const issues: string[] = []

    if (document.documentElement.scrollWidth > viewportWidth + tolerance) {
      issues.push(`document horizontal overflow: ${document.documentElement.scrollWidth}px > ${viewportWidth}px`)
    }

    const describe = (element: Element) => {
      const html = element as HTMLElement
      const id = html.id ? `#${html.id}` : ''
      const classes = typeof html.className === 'string'
        ? html.className.trim().split(/\s+/).slice(0, 3).map(name => `.${name}`).join('')
        : ''
      return `${html.tagName.toLowerCase()}${id}${classes}`
    }

    document.querySelectorAll<HTMLElement>('header, nav, main, aside, [role="dialog"], .page-section').forEach(element => {
      const style = getComputedStyle(element)
      if (style.display === 'none' || style.visibility === 'hidden') return
      const rect = element.getBoundingClientRect()
      if (rect.width > tolerance && (rect.left < -tolerance || rect.right > viewportWidth + tolerance)) {
        issues.push(`${describe(element)} outside viewport: left=${rect.left.toFixed(1)}, right=${rect.right.toFixed(1)}`)
      }
    })

    document.querySelectorAll<HTMLElement>('button, a, label, h1, h2, h3, .el-tag').forEach(element => {
      const style = getComputedStyle(element)
      const rect = element.getBoundingClientRect()
      if (style.display === 'none' || style.visibility === 'hidden' || rect.width < 1 || rect.height < 1) return
      const allowsHorizontalScroll = ['auto', 'scroll'].includes(style.overflowX)
      const visibleText = (element.innerText || '').trim()
      const clipsText = visibleText.length > 2
        && element.scrollWidth > element.clientWidth + tolerance
        && !allowsHorizontalScroll
      if (clipsText) issues.push(`${describe(element)} clips content: ${element.scrollWidth}px > ${element.clientWidth}px`)
    })

    return [...new Set(issues)].slice(0, 30)
  })
}

for (const viewport of viewports) {
  test.describe(`UI layout ${viewport.name} ${viewport.width}x${viewport.height}`, () => {
    test.use({ viewport: { width: viewport.width, height: viewport.height } })

    for (const group of routeGroups) {
      test(`${group.role} routes stay within the viewport`, async ({ page }, testInfo) => {
        await injectSession(page, group.role)

        for (const route of group.routes) {
          await page.goto(route, { waitUntil: 'domcontentloaded' })
          await page.waitForTimeout(350)
          const issues = await collectLayoutIssues(page)

          if (issues.length > 0) {
            const slug = route.replace(/^\//, '').replace(/[^a-zA-Z0-9_-]+/g, '-') || 'root'
            await page.screenshot({
              path: testInfo.outputPath(`${viewport.name}-${group.role}-${slug}.png`),
              fullPage: true,
            })
          }

          expect(issues, `${route} at ${viewport.width}px has layout issues:\n${issues.join('\n')}`).toEqual([])
        }
      })
    }

    test('public authentication routes stay within the viewport', async ({ page }, testInfo) => {
      for (const route of publicRoutes) {
        await page.goto(route, { waitUntil: 'domcontentloaded' })
        await page.waitForTimeout(250)
        const issues = await collectLayoutIssues(page)

        if (issues.length > 0) {
          const slug = route.replace(/^\//, '').replace(/[^a-zA-Z0-9_-]+/g, '-') || 'root'
          await page.screenshot({ path: testInfo.outputPath(`${viewport.name}-public-${slug}.png`), fullPage: true })
        }

        expect(issues, `${route} at ${viewport.width}px has layout issues:\n${issues.join('\n')}`).toEqual([])
      }
    })
  })
}
