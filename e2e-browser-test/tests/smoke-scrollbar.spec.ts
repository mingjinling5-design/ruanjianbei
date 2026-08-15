import { test, expect } from '@playwright/test'

const BASE = process.env.E2E_BASE_URL || 'http://localhost:5173'

async function login(page: import('@playwright/test').Page) {
  await page.goto(`${BASE}/user/login`)
  await page.fill('input[autocomplete="username"]', 'worker')
  await page.fill('input[autocomplete="current-password"]', '123456')
  await page.click('form.auth-form button[type="submit"]')
  await page.waitForURL(/\/user\/home|\/user\/tasks/, { timeout: 15000 })
}

test('滚动条一致性：任务中心/设备台账/知识库/首页', async ({ page }) => {
  await login(page)
  await page.goto(`${BASE}/user/tasks`)
  await page.waitForTimeout(1500)
  const tasksGutter = await page.evaluate(() => getComputedStyle(document.documentElement).scrollbarGutter)
  expect(tasksGutter, 'html 应预留滚动条 gutter').toBe('stable')

  const viewportWidths: Record<string, number> = {}
  for (const path of ['/user/tasks', '/user/devices', '/user/knowledge', '/user/home', '/user/tasks']) {
    await page.goto(`${BASE}${path}`)
    await page.waitForTimeout(1200)
    viewportWidths[path] = await page.evaluate(() => document.documentElement.clientWidth)
    console.log(`${path} clientWidth=${viewportWidths[path]}`)
  }

  const distinct = new Set(Object.values(viewportWidths)).size
  expect(distinct, '各页面视口宽度应一致（滚动条不再导致顶栏跳动）').toBe(1)
})
