import { test, expect } from '@playwright/test'

const BASE = process.env.E2E_BASE_URL || 'http://localhost:5173'

test('Agent 生成 SOP 端到端（真实 SSE）', async ({ page }) => {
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

  // 只有一个生成按钮
  const genButtons = await page.locator('button:has-text("生成排查 SOP")').count()
  console.log('生成按钮数量(应为1):', genButtons)
  expect(genButtons).toBe(1)

  // 点击生成，等待三态流转
  await page.locator('button:has-text("生成排查 SOP")').first().click()
  await page.waitForTimeout(1500)
  const loadingVisible = await page.locator('text=检修 Copilot 正在检索知识库并生成 SOP 规程').count()
  console.log('生成中骨架可见:', loadingVisible > 0)

  // 等待 Agent 完成（最长 120s）
  let readySteps = 0
  for (let i = 0; i < 60; i++) {
    await page.waitForTimeout(2000)
    readySteps = await page.locator('input[placeholder^="步骤"]').count()
    const emptyState = await page.locator('text=当前工单尚未生成标准排查 SOP 规程').count()
    if (readySteps > 0 || emptyState > 0) break
  }
  console.log('回填步骤数:', readySteps)

  // 生成成功（有步骤）或如实提示失败（不谎报"已生成"）
  const failureText = await page.locator('text=未生成 SOP 步骤').count()
  expect(readySteps > 0 || failureText > 0, '要么生成了步骤，要么如实提示失败').toBeTruthy()
  console.log('端到端冒烟通过')
})
