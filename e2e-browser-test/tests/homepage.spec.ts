import { expect, test } from '@playwright/test'
import { collectRuntimeErrors, createMockAdminState, dismissFirstUseGuide, mockAdminApi, prepareAdminSession } from './support/app-fixtures'

test.describe('当前 Vue 路由的管理端回归', () => {
  test('匿名访问受保护的管理路由会跳转到登录页', async ({ page }) => {
    await page.goto('/admin/operations')

    await expect(page).toHaveURL(/\/admin\/login$/)
    await expect(page.getByRole('heading', { name: /统筹全局运营/ })).toBeVisible()
  })

  test('运维驾驶舱可进入质量回归，并保留当前导航状态', async ({ page }) => {
    const state = createMockAdminState()
    const runtimeErrors = collectRuntimeErrors(page)
    await prepareAdminSession(page)
    await mockAdminApi(page, state)

    await page.goto('/admin/operations')
    await dismissFirstUseGuide(page)
    await expect(page.getByRole('heading', { name: '运维驾驶舱' })).toBeVisible()

    await page.getByRole('link', { name: '质量回归' }).click()
    await expect(page).toHaveURL(/\/admin\/quality$/)
    await dismissFirstUseGuide(page)
    await expect(page.getByRole('heading', { name: '质量回归' })).toBeVisible()
    await expect(page.getByRole('link', { name: '质量回归' })).toHaveClass(/router-link-exact-active/)

    expect(state.unhandledRequests).toEqual([])
    expect(runtimeErrors).toEqual([])
  })
})
