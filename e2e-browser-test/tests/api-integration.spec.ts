import { expect, test } from '@playwright/test'
import { collectRuntimeErrors, createMockAdminState, dismissFirstUseGuide, mockAdminApi, prepareAdminSession } from './support/app-fixtures'

test.describe('质量回归与降级状态', () => {
  test('质量回归展示失败用例，驾驶舱明确显示规则降级', async ({ page }) => {
    const state = createMockAdminState({
      localInference: { mode: 'FALLBACK_RULES', remoteAvailable: false, architecture: 'x86_64' }
    })
    const runtimeErrors = collectRuntimeErrors(page)
    await prepareAdminSession(page)
    await mockAdminApi(page, state)

    await page.goto('/admin/quality')
    await dismissFirstUseGuide(page)
    await expect(page.getByRole('heading', { name: '质量回归' })).toBeVisible()
    await expect(page.getByText('审核入库后的质量回归')).toBeVisible()
    await expect(page.getByText('expected_keyword_hit')).toBeVisible()

    await page.goto('/admin/operations')
    await dismissFirstUseGuide(page)
    await expect(page.getByText('规则降级可用')).toBeVisible()

    expect(state.unhandledRequests).toEqual([])
    expect(runtimeErrors).toEqual([])
  })
})
