import { test, expect } from '@playwright/test'

const BASE = process.env.E2E_BASE_URL || 'http://localhost:5173'

test('冒烟：任务中心与工单详情数据渲染', async ({ page }) => {
  await page.goto(`${BASE}/user/login`)
  await page.fill('input[autocomplete="username"]', 'worker')
  await page.fill('input[autocomplete="current-password"]', '123456')
  await page.click('form.auth-form button[type="submit"]')
  await page.waitForURL(/\/user\/home|\/user\/tasks/, { timeout: 15000 })
  await page.goto(`${BASE}/user/tasks`)
  await page.waitForTimeout(2500)

  const firstRow = page.locator('.custom-table tbody tr').first()
  await expect(firstRow).toBeVisible({ timeout: 10000 })

  const cellText = await firstRow.locator('td').allTextContents()
  console.log('任务中心首行单元格:', JSON.stringify(cellText))
  expect(cellText[1], '设备与型号应显示').not.toBe('')
  expect(cellText[2], '故障描述应显示').not.toBe('')
  expect(cellText[5], '责任班组应显示').not.toBe('')
  expect(cellText[6], '提交时间应显示').not.toBe('')
  expect(cellText[6]).toMatch(/\d{4}-\d{2}-\d{2}/)

  const summary = await page.locator('section.panel-card span.font-bold').first().textContent()
  console.log('表格统计:', summary)

  await firstRow.locator('button').first().click()
  await page.waitForURL(/\/user\/workorder-detail/, { timeout: 10000 })
  await page.waitForTimeout(3000)

  const title = await page.locator('h1').first().textContent()
  const metrics = await page.locator('main .grid-cols-2 > div, main .sm\\:grid-cols-4 > div').allTextContents()
  console.log('详情标题:', title)
  console.log('详情指标条:', JSON.stringify(metrics))

  expect(title).toBeTruthy()
  const allMetricText = metrics.join('')
  expect(allMetricText, '指标条应包含设备/班组/时间').toContain('班组')
  expect(page.locator('#root, body').first()).toBeVisible()
})
