import { expect, test } from '@playwright/test'
import { collectRuntimeErrors, createMockAdminState, dismissFirstUseGuide, mockAdminApi, prepareAdminSession } from './support/app-fixtures'

test.describe('当前 Vue 路由的管理端回归', () => {
  test('匿名访问受保护的管理路由会跳转到登录页', async ({ page }) => {
    await page.goto('/admin/operations')

    await expect(page).toHaveURL(/\/admin\/login$/)
    await expect(page.getByRole('heading', { name: /统筹全局运营/ })).toBeVisible()
  })

  test('管理员只保留一级导航，工作区标签可切换和关闭', async ({ page }) => {
    const state = createMockAdminState()
    const runtimeErrors = collectRuntimeErrors(page)
    await prepareAdminSession(page)
    await mockAdminApi(page, state)

    await page.goto('/admin/overview')
    await dismissFirstUseGuide(page)
    await expect(page.locator('.admin-secondary-entry-bar')).toHaveCount(0)
    await expect(page.locator('.admin-workspace-tabbar')).toBeVisible()
    await expect(page.locator('.admin-workspace-tab').filter({ hasText: '管理总览' })).toBeVisible()

    await page.locator('.admin-primary-tab').filter({ hasText: '设备管理' }).click()
    await expect(page).toHaveURL(/\/admin\/devices(?:#devices)?$/)
    await expect(page.locator('.admin-workspace-tab').filter({ hasText: '设备管理' })).toBeVisible()

    await page.locator('.admin-workspace-tab-close[aria-label="关闭设备管理"]').click()
    await expect(page).toHaveURL(/\/admin\/overview(?:#overview)?$/)
    await expect(page.locator('.admin-workspace-tab').filter({ hasText: '设备管理' })).toHaveCount(0)

    expect(state.unhandledRequests).toEqual([])
    expect(runtimeErrors).toEqual([])
  })

})
