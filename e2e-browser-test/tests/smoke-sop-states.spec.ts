import { test, expect } from '@playwright/test'

const BASE = process.env.E2E_BASE_URL || 'http://localhost:5173'

test('SOP 三态冒烟', async ({ page }) => {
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

  // 独立打开（非 iframe）：顶部动作栏无"AI 开工规划"，但 SOP 卡头应有"生成排查 SOP"入口
  const toolbarAiCount = await page.locator('button:has-text("AI 开工规划")').count()
  console.log('动作栏 AI 开工规划按钮数(应为0):', toolbarAiCount)
  expect(toolbarAiCount).toBe(0)
  await expect(page.locator('button:has-text("生成排查 SOP")').first()).toBeVisible({ timeout: 3000 })
  console.log('SOP 卡头生成按钮: 可见')

  // 空态或就绪态至少出现一个
  const emptyVisible = await page.locator('text=当前工单尚未生成标准排查 SOP 规程').count()
  const readyVisible = await page.locator('text=安全前置规程').count()
  console.log('空态:', emptyVisible, '就绪态:', readyVisible)
  expect(emptyVisible + readyVisible).toBeGreaterThan(0)

  // 手动加一步 → 转就绪态
  await page.locator('button:has-text("加一步")').first().click()
  await page.waitForTimeout(300)
  await expect(page.locator('input[placeholder^="步骤 1"]').first()).toBeVisible({ timeout: 3000 })
  console.log('三态冒烟通过')
})
