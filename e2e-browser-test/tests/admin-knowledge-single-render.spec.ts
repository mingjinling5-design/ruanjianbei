import { expect, test } from '@playwright/test'
import { collectRuntimeErrors, dismissFirstUseGuide, prepareAdminSession } from './support/app-fixtures'

function response(data: unknown) {
  return { status: 200, contentType: 'application/json', body: JSON.stringify({ code: 200, data }) }
}

test('管理员知识库只保留审核主列表与上传文件入口', async ({ page }) => {
  const runtimeErrors = collectRuntimeErrors(page)
  await prepareAdminSession(page)

  await page.route(url => new URL(url).pathname.startsWith('/api/'), async route => {
    const pathname = new URL(route.request().url()).pathname
    if (pathname === '/api/knowledge/documents') {
      return route.fulfill(response([
        { id: 101, title: '变频器检修手册', fileType: 'TXT', sourceType: 'local_file', reviewStatus: 'APPROVED', keywords: ['变频器'] },
        { id: 102, title: '现场维修记录', fileType: 'WORD', sourceType: 'UPLOAD', reviewStatus: 'APPROVED', keywords: [] },
        { id: 103, title: '安全操作规程', fileType: 'TXT', sourceType: 'UPLOAD', reviewStatus: 'APPROVED', keywords: ['安全'] },
        { id: 104, title: '故障排查案例', fileType: 'TXT', sourceType: 'UPLOAD', reviewStatus: 'APPROVED', keywords: ['故障'] }
      ]))
    }
    if (pathname === '/api/knowledge/libraries') return route.fulfill(response([]))
    if (pathname === '/api/experiences') return route.fulfill(response([]))
    if (pathname === '/api/work-orders') return route.fulfill(response([]))
    if (pathname === '/api/devices') return route.fulfill(response([]))
    if (pathname === '/api/users') return route.fulfill(response([]))
    if (pathname === '/api/admin/logs') return route.fulfill(response([]))
    if (pathname === '/api/notifications') return route.fulfill(response([]))
    if (pathname === '/api/users/me') return route.fulfill(response({ username: 'e2e-admin', role: 'ADMIN' }))
    return route.fulfill(response([]))
  })

  await page.goto('/admin/knowledge', { waitUntil: 'domcontentloaded' })
  await dismissFirstUseGuide(page)

  const body = page.locator('#knowledgeTableBody')
  await expect(body).toHaveCount(1)
  await expect(body.locator('tr')).toHaveCount(4)
  await expect(page.locator('button[data-create-type="document"]')).toHaveText(/上传文件/)
  await expect(page.getByRole('button', { name: '上传本地文件' })).toHaveCount(0)
  await expect(body.locator('td:nth-child(2)').filter({ hasText: 'local_file' })).toHaveCount(0)
  await expect(body.locator('td:nth-child(3)').filter({ hasText: '已通过' })).toHaveCount(4)
  await expect(body.locator('[data-admin-knowledge-edit]')).toHaveCount(4)
  await expect(body.locator('[data-admin-knowledge-review]')).toHaveCount(8)
  await expect(body.locator('[data-admin-knowledge-delete]')).toHaveCount(4)

  expect(runtimeErrors).toEqual([])
})
