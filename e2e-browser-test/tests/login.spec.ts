import { expect, test } from '@playwright/test'

test.describe('登录入口', () => {
  test('员工与管理入口均提供带标签的登录表单', async ({ page }) => {
    for (const portal of [
      { path: '/user/login', heroText: ['智能赋能', '设备维保新纪元'] },
      { path: '/admin/login', heroText: ['统筹全局运营', '让设备管理更高效'] }
    ]) {
      await page.goto(portal.path)

      const hero = page.locator('.hero-content h1')
      await expect(hero).toBeVisible()
      for (const text of portal.heroText) await expect(hero).toContainText(text)
      await expect(page.getByLabel('登录账号')).toBeVisible()
      await expect(page.getByLabel('登录密码')).toBeVisible()
      await expect(page.getByRole('button', { name: '显示密码' })).toBeVisible()
      await expect(page.getByRole('button', { name: '登录' })).toBeVisible()
    }
  })
})
