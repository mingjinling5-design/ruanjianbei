import { expect, test } from '@playwright/test'

const workbenchBaseUrl = process.env.WORKBENCH_TEST_BASE_URL || 'http://localhost:5173'

const workOrders = [
  {
    id: 101,
    code: 'WO-20260730-001',
    deviceId: 1,
    deviceName: 'DX-2025 电机控制柜',
    deviceModel: 'DX-2025',
    problemDesc: '变频器过流故障',
    priority: '高',
    status: '处理中',
    assignedTeam: '电气班组',
    submitTime: '2026-07-30 08:30'
  }
]

const devices = [
  {
    id: 1,
    deviceCode: 'DX-2025',
    deviceName: 'DX-2025 电机控制柜',
    deviceModel: 'DX-2025',
    runningStatus: '运行中',
    nextMaintenanceDate: '2026-08-05',
    area: 'A 车间'
  }
]

const documents = [
  {
    id: 1,
    title: 'DX-2025 维修手册',
    fileName: 'DX-2025-维修手册.txt',
    fileType: 'TXT',
    sourceType: 'UPLOAD',
    parseStatus: 'PARSED',
    vectorStatus: 'INDEXED'
  }
]

function response(data: unknown) {
  return { status: 200, contentType: 'application/json', body: JSON.stringify({ code: 200, data }) }
}

test('工作台在左侧标签中打开工单与知识原文', async ({ page }) => {
  await page.addInitScript(() => {
    const header = btoa(JSON.stringify({ alg: 'none' }))
    const payload = btoa(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 3600 }))
    localStorage.setItem('token', `${header}.${payload}.signature`)
    localStorage.setItem('username', '测试工程师')
    localStorage.setItem('role', 'user')
  })

  await page.route((url) => url.pathname.startsWith('/api/'), async (route) => {
    const path = new URL(route.request().url()).pathname
    if (path === '/api/work-orders/my') return route.fulfill(response(workOrders))
    if (path === '/api/work-orders/101') return route.fulfill(response({ ...workOrders[0], record: '已完成参数复核。' }))
    if (path === '/api/devices') return route.fulfill(response(devices))
    if (path === '/api/devices/1') return route.fulfill(response(devices[0]))
    if (path === '/api/knowledge/documents') return route.fulfill(response(documents))
    if (path === '/api/knowledge/documents/1/viewer') return route.fulfill(response({
      documentId: 1,
      title: documents[0].title,
      fileName: documents[0].fileName,
      fileType: 'TXT',
      parseStatus: 'PARSED',
      vectorStatus: 'INDEXED'
    }))
    if (path === '/api/knowledge/documents/1/file') {
      return route.fulfill({ status: 200, contentType: 'text/plain; charset=utf-8', body: 'DX-2025 真实维修手册原文\n第 4 章：过流排查指引' })
    }
    if (path === '/api/ai/chat') {
      const body = [
        'event: session\ndata: {"conversationId":"conversation-1","references":[]}\n\n',
        'event: delta\ndata: {"content":"建议先执行断电隔离，"}\n\n',
        'event: delta\ndata: {"content":"再检查输出端相间电阻。"}\n\n',
        'event: done\ndata: {"conversationId":"conversation-1","answer":"建议先执行断电隔离，再检查输出端相间电阻。","references":[{"documentId":1,"title":"DX-2025 维修手册","pageNo":42,"sourceLocation":{"documentId":1,"pageNumber":42,"viewerUrl":"/knowledge/viewer?documentId=1&page=42"}}]}\n\n'
      ].join('')
      return route.fulfill({ status: 200, contentType: 'text/event-stream; charset=utf-8', body })
    }
    return route.fulfill(response([]))
  })

  await page.goto(`${workbenchBaseUrl}/user/workbench`, { waitUntil: 'domcontentloaded' })
  await expect(page.getByRole('tab', { name: '工作台' })).toBeVisible()
  await expect(page.locator('body')).not.toContainText('设备告警')
  await expect(page.getByRole('heading', { name: '检修 Copilot', exact: true })).toBeVisible()
  // 2026-08-10 会话契约：开局不自动引用工单/设备，需在欢迎页选定设备后才可发送。
  await expect(page.locator('#chat-assistant')).toContainText('DX-2025')
  await page.locator('#copilot-welcome-device').selectOption({ label: 'DX-2025 电机控制柜' })

  await page.locator('.copilot-input-shell textarea').fill('请给出过流故障的第一步检查建议')
  await page.locator('.copilot-send-button').click()
  await expect(page.locator('#chat-assistant')).toContainText('建议先执行断电隔离，再检查输出端相间电阻。')
  await page.locator('#chat-assistant .copilot-source-strip button').first().click()
  await expect(page.getByRole('tab', { name: 'DX-2025 维修手册' })).toBeVisible()
  await expect(page.locator('.workspace-document-viewer h2')).toContainText('DX-2025 维修手册')
  await expect(page.locator('.workspace-text-preview')).toContainText('第 4 章：过流排查指引')
  await expect(page).toHaveURL(/\/user\/workbench$/)
  await page.getByRole('tab', { name: '工作台' }).click()

  await page.locator('#viewWorkOrderBtn').click()
  await expect(page.getByRole('tab', { name: /WO-20260730-001/ })).toBeVisible()
  await expect(page.locator('.workspace-entity-card')).toContainText('变频器过流故障')
  await expect(page).toHaveURL(/\/user\/workbench$/)

  await page.getByRole('tab', { name: '工作台' }).click()
  await page.locator('.workspace-knowledge-card .workspace-document-list button').first().click()
  await expect(page.getByRole('tab', { name: 'DX-2025 维修手册' })).toBeVisible()
  await expect(page.locator('.workspace-text-preview')).toContainText('第 4 章：过流排查指引')
  await expect(page).toHaveURL(/\/user\/workbench$/)
})
