import type { Page, Route } from '@playwright/test'

export type MockAdminState = {
  teams: Array<Record<string, unknown>>
  users: Array<Record<string, unknown>>
  localInference: Record<string, unknown>
  unhandledRequests: string[]
  lastCreatedTeam?: Record<string, unknown>
}

export function createMockAdminState(overrides: Partial<MockAdminState> = {}): MockAdminState {
  return {
    teams: [
      {
        id: 1,
        teamCode: 'ELECTRICAL',
        teamName: '电气检修班组',
        specialty: '电气',
        status: 'ACTIVE',
        memberCount: 1,
        activeMemberCount: 1,
        members: [{ id: 20, username: 'worker-a', realName: '王工', status: '启用' }]
      }
    ],
    users: [{ id: 20, username: 'worker-a', realName: '王工', roleCode: 'USER', teamId: 1 }],
    localInference: { mode: 'FALLBACK_RULES', remoteAvailable: false, architecture: 'x86_64' },
    unhandledRequests: [],
    ...overrides
  }
}

export async function prepareAdminSession(page: Page) {
  const token = createBrowserJwt()
  await page.addInitScript(({ token: sessionToken }) => {
    localStorage.setItem('token', sessionToken)
    localStorage.setItem('username', 'e2e-admin')
    localStorage.setItem('role', 'admin')
    // The delayed first-use prompt is not part of these route assertions.
    localStorage.setItem('aifix-guided-tour:admin:prompt-dismissed', 'true')
  }, { token })
}

export function collectRuntimeErrors(page: Page) {
  const errors: string[] = []
  page.on('pageerror', error => errors.push(error.message))
  page.on('console', message => {
    if (message.type() === 'error') errors.push(message.text())
  })
  return errors
}

export async function dismissFirstUseGuide(page: Page) {
  const dismissButton = page.getByRole('button', { name: '稍后' })
  if (await dismissButton.waitFor({ state: 'visible', timeout: 2000 }).then(() => true).catch(() => false)) {
    await dismissButton.click()
    await dismissButton.waitFor({ state: 'hidden', timeout: 2000 }).catch(() => undefined)
  }
}

export async function mockAdminApi(page: Page, state = createMockAdminState()) {
  await page.route(url => new URL(url).pathname.startsWith('/api/'), async route => {
    const request = route.request()
    const pathname = new URL(request.url()).pathname
    const method = request.method()

    if (pathname === '/api/maintenance-teams') {
      if (method === 'POST') {
        const payload = requestData(route)
        const nextId = Math.max(0, ...state.teams.map(team => Number(team.id) || 0)) + 1
        const team = {
          id: nextId,
          teamCode: String(payload.teamCode || '').toUpperCase(),
          teamName: String(payload.teamName || ''),
          specialty: String(payload.specialty || ''),
          description: String(payload.description || ''),
          status: String(payload.status || 'ACTIVE'),
          memberCount: 0,
          activeMemberCount: 0,
          members: []
        }
        state.teams.push(team)
        state.lastCreatedTeam = team
        return route.fulfill(apiResponse(team))
      }
      return route.fulfill(apiResponse(state.teams))
    }

    if (pathname === '/api/users') return route.fulfill(apiResponse(state.users))
    if (pathname === '/api/experiences') return route.fulfill(apiResponse([]))
    if (pathname === '/api/devices') return route.fulfill(apiResponse([]))
    if (pathname === '/api/knowledge/documents') return route.fulfill(apiResponse([]))
    if (pathname === '/api/knowledge/libraries') return route.fulfill(apiResponse([]))
    if (pathname === '/api/admin/logs') return route.fulfill(apiResponse([]))
    if (pathname === '/api/users/me') return route.fulfill(apiResponse({ username: 'e2e-admin', role: 'ADMIN' }))
    if (pathname === '/api/admin/system-settings') return route.fulfill(apiResponse([]))
    if (pathname === '/api/admin/announcements') return route.fulfill(apiResponse([]))
    if (pathname === '/api/notifications') return route.fulfill(apiResponse([]))
    if (pathname === '/api/devices/health/overview') {
      return route.fulfill(apiResponse({
        risk: 1,
        averageScore: 82,
        devices: [{ deviceId: 7, deviceName: 'DX-2025 控制柜', deviceCode: 'DX-2025', score: 58, status: 'RISK', dataMode: 'MEASUREMENT', recommendation: '优先检查散热风扇' }]
      }))
    }
    if (pathname === '/api/reliability/overview') return route.fulfill(apiResponse({ devices: [], failureModes: [] }))
    if (pathname === '/api/safety/permits') return route.fulfill(apiResponse([]))
    if (pathname === '/api/spare-parts') return route.fulfill(apiResponse([]))
    if (pathname === '/api/preventive-plans') return route.fulfill(apiResponse([]))
    if (pathname === '/api/work-orders') return route.fulfill(apiResponse([]))
    if (pathname === '/api/local-inference/health') return route.fulfill(apiResponse(state.localInference))

    state.unhandledRequests.push(`${method} ${pathname}`)
    return route.fulfill(apiResponse({}))
  })
  return state
}

function createBrowserJwt() {
  const payload = Buffer.from(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 60 * 60 })).toString('base64url')
  return `e2e.${payload}.signature`
}

function requestData(route: Route): Record<string, unknown> {
  try {
    const value = route.request().postDataJSON()
    return value && typeof value === 'object' ? value as Record<string, unknown> : {}
  } catch {
    return {}
  }
}

function apiResponse(data: unknown) {
  return {
    status: 200,
    contentType: 'application/json',
    body: JSON.stringify({ code: 200, message: 'success', data })
  }
}
