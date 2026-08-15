import { test, expect } from '@playwright/test'

const BASE = process.env.E2E_BASE_URL || 'http://localhost:5173'

test('工单详情 Tabs 布局冒烟', async ({ page }) => {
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

  // 标题与指标
  const title = await page.locator('h1').first().textContent()
  expect(title).toBeTruthy()
  console.log('标题:', title)

  // 面包屑条应已删除
  const backButtons = await page.locator('button:has-text("返回工单列表"), button:has-text("返回来源")').count()
  console.log('返回按钮数量(应为0):', backButtons)
  expect(backButtons).toBe(0)

  // 4 个 Tab 存在
  for (const label of ['SOP 作业规程', '故障现象与影像凭证', '实际处置与根因归档', '备件领退登记']) {
    await expect(page.locator(`button:has-text("${label}")`).first()).toBeVisible()
  }

  // Tab 切换
  await page.locator('button:has-text("实际处置与根因归档")').click()
  await page.waitForTimeout(300)
  await expect(page.locator('textarea[placeholder*="处置措施"]').first()).toBeVisible()
  await page.locator('button:has-text("备件领退登记")').click()
  await page.waitForTimeout(300)
  await expect(page.locator('button:has-text("登记流水")')).toBeVisible()
  await page.locator('button:has-text("故障现象与影像凭证")').click()
  await page.waitForTimeout(300)
  await expect(page.locator('label:has-text("拍照 / 上传凭证")').first()).toBeVisible()

  // 独立打开（非 iframe）：顶部动作栏无"AI 开工规划"（仅工作台内嵌时显示），SOP 卡头应有"生成排查 SOP"入口
  const toolbarAiCount = await page.locator('button:has-text("AI 开工规划")').count()
  expect(toolbarAiCount).toBe(0)
  expect(await page.locator('button:has-text("生成排查 SOP")').count()).toBeGreaterThan(0)
  console.log('冒烟通过')
})
