import { expect, test } from '@playwright/test'
import { collectRuntimeErrors, createMockAdminState, dismissFirstUseGuide, mockAdminApi, prepareAdminSession } from './support/app-fixtures'

test.describe('班组设置', () => {
  test('小屏创建班组不产生横向溢出，提交时规范化班组编码', async ({ page }) => {
    await page.setViewportSize({ width: 320, height: 720 })
    const state = createMockAdminState()
    const runtimeErrors = collectRuntimeErrors(page)
    await prepareAdminSession(page)
    await mockAdminApi(page, state)

    await page.goto('/admin/users/teams')
    await dismissFirstUseGuide(page)
    await expect(page.getByRole('heading', { name: '维修班组设置' })).toBeVisible()
    await expect.poll(() => page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(320)

    await page.getByRole('button', { name: '新建班组' }).first().click()
    await page.getByPlaceholder('例如 MECHANICAL').fill('mechanical')
    await page.getByPlaceholder('例如 机修班组').fill('机修班组')
    await page.getByRole('button', { name: '保存班组' }).click()

    await expect(page.getByText('班组“机修班组”已创建')).toBeVisible()
    expect(state.lastCreatedTeam).toMatchObject({ teamCode: 'MECHANICAL', teamName: '机修班组' })
    expect(state.unhandledRequests).toEqual([])
    expect(runtimeErrors).toEqual([])
  })
})
