import { test, expect } from '@playwright/test'

const BASE = process.env.E2E_BASE_URL || 'http://localhost:5173'

test('SOP 生成后刷新不丢失', async ({ page }) => {
  test.setTimeout(180000)
  await page.goto(`${BASE}/user/login`)
  await page.fill('input[autocomplete="username"]', 'worker')
  await page.fill('input[autocomplete="current-password"]', '123456')
  await page.click('form.auth-form button[type="submit"]')
  await page.waitForURL(/\/user\/home|\/user\/tasks/, { timeout: 15000 })

  await page.goto(`${BASE}/user/tasks`)
  await page.waitForTimeout(2000)
  await page.locator('.custom-table tbody tr').first().locator('button').first().click()
  await page.waitForURL(/\/user\/workorder-detail/, { timeout: 10000 })
  await page.waitForTimeout(2500)

  // 点击生成，等待回填
  await page.locator('button:has-text("生成排查 SOP")').first().click()
  let readySteps = 0
  for (let i = 0; i < 60; i++) {
    await page.waitForTimeout(2000)
    readySteps = await page.locator('input[placeholder^="步骤"]').count()
    if (readySteps > 0) break
  }
  console.log('生成步骤数:', readySteps)
  expect(readySteps).toBeGreaterThan(0)

  // 刷新页面
  await page.reload()
  await page.waitForTimeout(3000)

  const afterRefresh = await page.locator('input[placeholder^="步骤"]').count()
  console.log('刷新后步骤数:', afterRefresh)
  expect(afterRefresh).toBe(readySteps)
  console.log('刷新持久化冒烟通过')
})
