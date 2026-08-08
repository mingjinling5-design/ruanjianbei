import { expect, test } from '@playwright/test'
import { collectRuntimeErrors, createMockAdminState, dismissFirstUseGuide, mockAdminApi, prepareAdminSession } from './support/app-fixtures'

test.describe('运维驾驶舱降级状态', () => {
  test('远程推理不可用时，驾驶舱明确显示规则降级', async ({ page }) => {
    const state = createMockAdminState({
      localInference: { mode: 'FALLBACK_RULES', remoteAvailable: false, architecture: 'x86_64' }
    })
    const runtimeErrors = collectRuntimeErrors(page)
    await prepareAdminSession(page)
    await mockAdminApi(page, state)

    await page.goto('/admin/operations')
    await dismissFirstUseGuide(page)
    await expect(page.getByRole('heading', { name: '运维驾驶舱' })).toBeVisible()
    await expect(page.getByText('规则降级可用')).toBeVisible()

    expect(state.unhandledRequests).toEqual([])
    expect(runtimeErrors).toEqual([])
  })
})
