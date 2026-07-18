import { expect, test, type Page, type Route } from '@playwright/test'
import './support/failure-screenshot'

function jsonResponse(data: unknown): Parameters<Route['fulfill']>[0] {
  return { status: 200, contentType: 'application/json', body: JSON.stringify({ code: 200, message: 'success', data }) }
}

async function injectSession(page: Page, role: 'user' | 'admin') {
  await page.addInitScript(({ sessionRole }) => {
    const payload = btoa(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 3600 }))
    localStorage.setItem('token', `tour.${payload}.signature`)
    localStorage.setItem('role', sessionRole)
    localStorage.setItem('username', sessionRole === 'admin' ? 'admin' : 'worker')
    Object.keys(localStorage).filter(key => key.startsWith('aifix-guided-tour:')).forEach(key => localStorage.removeItem(key))
  }, { sessionRole: role })
}

async function stubApis(page: Page) {
  await page.route('**/api/**', async route => {
    const pathname = new URL(route.request().url()).pathname
    if (!pathname.startsWith('/api/')) return route.continue()
    if (pathname.includes('/health')) return route.fulfill(jsonResponse({ status: 'UP', total: 0, healthy: 0, devices: [] }))
    if (pathname === '/api/reliability/overview') return route.fulfill(jsonResponse({ summary: {}, devices: [], failureModes: [] }))
    if (pathname === '/api/local-inference/health') return route.fulfill(jsonResponse({ mode: 'RULE_ENGINE', architecture: 'loongarch64' }))
    if (pathname.endsWith('/overview') || pathname.includes('/dashboard')) return route.fulfill(jsonResponse({ recentLogs: [] }))
    return route.fulfill(jsonResponse([]))
  })
}

test('维修人员教学中心支持分章节学习、下一步和上一步', async ({ page }) => {
  await injectSession(page, 'user')
  await stubApis(page)
  await page.goto('/user/home', { waitUntil: 'domcontentloaded' })

  const firstRun = page.getByLabel('首次使用引导')
  await expect(firstRun).toBeVisible({ timeout: 3000 })
  await expect(firstRun).toContainText('维修人员建议路线')
  await firstRun.getByRole('button', { name: '开始' }).click()
  await expect(page.locator('.guided-tour-tooltip')).toContainText('顶部主导航')
  await page.locator('.guided-tour-tooltip').getByRole('button', { name: '退出教学' }).click()
  await page.locator('[data-guided-tour-trigger]').click()
  await expect(page.getByRole('dialog', { name: '维修人员新手教学中心' })).toBeVisible()
  await expect(page.getByLabel('建议学习路线')).toContainText('从发现问题到获得可信建议')
  await expect(page.locator('.guided-tour-module-list article')).toHaveCount(3)
  await page.getByRole('button', { name: '全部课程' }).click()
  await expect(page.locator('.guided-tour-module-list article')).toHaveCount(8)
  await expect(page.getByText('工单现场闭环')).toBeVisible()

  const firstModule = page.locator('.guided-tour-module-list article').filter({ hasText: '首页与全局导航' })
  await firstModule.getByRole('button', { name: '开始' }).click()
  await expect(page.locator('.guided-tour-tooltip')).toContainText('顶部主导航')
  await expect(page.locator('.guided-tour-tooltip')).toContainText('能做什么')
  await expect(page.locator('.guided-tour-tooltip')).toContainText('完成标准')

  await page.locator('.guided-tour-tooltip').getByRole('button', { name: /下一步/ }).click()
  await expect(page.locator('.guided-tour-tooltip')).toContainText('首页能力说明')
  await page.locator('.guided-tour-tooltip').getByRole('button', { name: /上一步/ }).click()
  await expect(page.locator('.guided-tour-tooltip')).toContainText('顶部主导航')
  await page.locator('.guided-tour-tooltip').getByRole('button', { name: '退出教学' }).click()
  await expect(page.locator('[data-guided-tour-trigger]')).toBeVisible()
})

test('管理员教学中心包含全部治理区域并可跳转到真实模块', async ({ page }) => {
  await injectSession(page, 'admin')
  await stubApis(page)
  await page.goto('/admin/overview', { waitUntil: 'domcontentloaded' })

  await page.locator('[data-guided-tour-trigger]').click()
  const center = page.getByRole('dialog', { name: '管理员新手教学中心' })
  await expect(center).toBeVisible()
  await expect(page.locator('.guided-tour-module-list article')).toHaveCount(3)
  await center.getByRole('button', { name: '全部课程' }).click()
  await expect(center.getByRole('heading', { name: '工单分派与时限', exact: true })).toBeVisible()
  await expect(center.getByRole('heading', { name: '安全许可证复核', exact: true })).toBeVisible()
  await expect(center.getByRole('heading', { name: '备件库存与设备物料清单', exact: true })).toBeVisible()
  await expect(center.getByRole('heading', { name: '公告、系统设置与个人中心', exact: true })).toBeVisible()
  await expect(center.getByRole('heading', { name: '检索质量回归', exact: true })).toBeVisible()
  await expect(page.locator('.guided-tour-module-list article')).toHaveCount(15)

  const operationsModule = page.locator('.guided-tour-module-list article').filter({ hasText: '运维驾驶舱' })
  await operationsModule.getByRole('button', { name: '开始' }).click()
  await expect(page).toHaveURL(/\/admin\/operations/)
  await expect(page.locator('.guided-tour-tooltip')).toContainText('系统与能力状态')
  await page.locator('.guided-tour-tooltip').getByRole('button', { name: /下一步/ }).click()
  await expect(page.locator('.guided-tour-tooltip')).toContainText('优先处理队列')
})

test('维修人员详情教学在没有业务数据时给出明确提示', async ({ page }) => {
  await injectSession(page, 'user')
  await stubApis(page)
  await page.goto('/user/home', { waitUntil: 'domcontentloaded' })

  await page.locator('[data-guided-tour-trigger]').click()
  await page.getByRole('button', { name: '全部课程' }).click()
  const module = page.locator('.guided-tour-module-list article').filter({ hasText: '工单现场闭环' })
  await module.getByRole('button', { name: '开始' }).click()

  await expect(page).toHaveURL(/\/user\/tasks/)
  await expect(page.locator('.guided-tour-target-message')).toContainText('当前任务中心暂无可演示工单')
})

test('账号教学按步骤进入个人资料、设置和公告页面', async ({ page }) => {
  await injectSession(page, 'user')
  await stubApis(page)
  await page.goto('/user/home', { waitUntil: 'domcontentloaded' })

  await page.locator('[data-guided-tour-trigger]').click()
  await page.getByRole('button', { name: '全部课程' }).click()
  const module = page.locator('.guided-tour-module-list article').filter({ hasText: '公告、个人资料与设置' })
  await module.getByRole('button', { name: '开始' }).click()
  await expect(page).toHaveURL(/\/user\/profile/)

  await page.locator('.guided-tour-tooltip').getByRole('button', { name: /下一步/ }).click()
  await expect(page).toHaveURL(/\/user\/settings/)
  await page.locator('.guided-tour-tooltip').getByRole('button', { name: /下一步/ }).click()
  await expect(page).toHaveURL(/\/user\/announcements/)
})
