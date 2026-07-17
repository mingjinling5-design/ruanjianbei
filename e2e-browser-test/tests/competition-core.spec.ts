import { expect, test, type Page, type Route } from '@playwright/test';
import './support/failure-screenshot';

function jsonResponse(data: unknown): Parameters<Route['fulfill']>[0] {
  return {
    status: 200,
    contentType: 'application/json',
    body: JSON.stringify({ code: 200, message: 'success', data }),
  };
}

async function injectUserSession(page: Page) {
  await page.addInitScript(() => {
    const payload = btoa(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 3600 }));
    localStorage.setItem('token', `e2e.${payload}.signature`);
    localStorage.setItem('aifix-token', `e2e.${payload}.signature`);
    localStorage.setItem('username', 'worker');
    localStorage.setItem('role', 'user');
  });
}

async function injectAdminSession(page: Page) {
  await page.addInitScript(() => {
    const payload = btoa(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 3600 }));
    localStorage.setItem('token', `e2e.${payload}.signature`);
    localStorage.setItem('aifix-token', `e2e.${payload}.signature`);
    localStorage.setItem('username', 'admin');
    localStorage.setItem('role', 'admin');
  });
}

test('知识检索会把选择的设备型号传给统一检索接口', async ({ page }) => {
  await injectUserSession(page);
  await page.route('**/api/**', async route => {
    const request = route.request();
    const pathname = new URL(request.url()).pathname;
    if (!pathname.startsWith('/api/')) return route.continue();
    if (pathname === '/api/equipment/models') {
      return route.fulfill(jsonResponse([{ model: 'DX-2025', name: 'DX-2025 电机控制柜' }]));
    }
    if (pathname === '/api/knowledge/search' && request.method() === 'POST') {
      return route.fulfill(jsonResponse({ query: '轴承温升', results: [] }));
    }
    if (pathname.includes('/api/knowledge')) return route.fulfill(jsonResponse([]));
    return route.fulfill(jsonResponse([]));
  });

  await page.goto('/user/knowledge', { waitUntil: 'domcontentloaded' });
  await page.locator('#advancedFilterBtn').click();
  await expect(page.locator('#deviceTypeFilter option[value="DX-2025"]')).toHaveCount(1);
  await page.locator('#deviceTypeFilter').selectOption('DX-2025');
  await page.locator('#knowledgeSearchInput').fill('轴承温升');
  const searchRequestPromise = page.waitForRequest(request => new URL(request.url()).pathname === '/api/knowledge/search');
  await page.locator('#knowledgeSearchBtn').click();
  const searchRequest = await searchRequestPromise;
  const searchBody = JSON.parse(searchRequest.postData() || '{}') as Record<string, unknown>;
  expect(searchBody, `实际检索请求体：${searchRequest.postData()}`).toMatchObject({ deviceModel: 'DX-2025' });
});

test('工单详情按设备型号加载SOP并提交安全合规执行记录', async ({ page }) => {
  let sopRecord: Record<string, unknown> | null = null;
  const workOrder = {
    id: 101,
    code: 'WO-20260716-001',
    deviceName: 'DX-2025 电机控制柜',
    deviceModel: 'DX-2025',
    problemDesc: '轴承温升异常',
    priority: '高',
    status: 'PROCESSING',
    contact: '维修一组',
    submitTime: '2026-07-16 10:00:00',
  };
  const template = {
    id: 8,
    templateCode: 'SOP-DX-2025-A',
    title: 'DX-2025 A级检修标准作业指导书',
    deviceModel: 'DX-2025',
    inspectionLevel: 'A',
    contentJson: JSON.stringify([
      { id: 'isolation', title: '停机断电', risk: '高', content: '断开主电源并挂牌。', required: true, safetyChecks: ['设备已停机', '主电源已断开'] },
      { id: 'test', title: '复测归档', risk: '低', content: '填写复测结论。', required: true, measurementFields: [{ name: '复测结论', required: true }] },
    ]),
  };

  await injectUserSession(page);
  await page.route('**/api/**', async route => {
    const request = route.request();
    const pathname = new URL(request.url()).pathname;
    if (!pathname.startsWith('/api/')) return route.continue();
    if (pathname === '/api/work-orders/my') return route.fulfill(jsonResponse([workOrder]));
    if (pathname === '/api/devices') return route.fulfill(jsonResponse([]));
    if (pathname === '/api/knowledge/documents') return route.fulfill(jsonResponse([]));
    if (pathname === '/api/experiences') return route.fulfill(jsonResponse([]));
    if (pathname === '/api/sop/template') return route.fulfill(jsonResponse(template));
    if (pathname === '/api/sop/record' && request.method() === 'POST') {
      sopRecord = JSON.parse(request.postData() || '{}');
      return route.fulfill(jsonResponse({ id: 20, recordNo: 'SOP202607160001' }));
    }
    return route.fulfill(jsonResponse([]));
  });

  await page.goto('/user/workorder-detail?id=WO-20260716-001', { waitUntil: 'domcontentloaded' });
  await expect(page.locator('#sopSteps [data-sop-step]')).toHaveCount(2);
  await page.locator('[data-sop-step="isolation"] [data-sop-complete]').check();
  await page.locator('[data-sop-step="isolation"] [data-sop-safety]').first().check();
  await page.locator('[data-sop-step="isolation"] [data-sop-safety]').nth(1).check();
  await page.locator('[data-sop-step="test"] [data-sop-complete]').check();
  await page.locator('[data-sop-step="test"] [data-sop-measurement]').fill('温升恢复正常');
  await page.locator('#submitSopBtn').click();

  await expect.poll(() => sopRecord?.templateId).toBe(8);
  await expect(page.locator('#sopStatusTag')).toHaveText('已提交');
  expect((sopRecord?.result as { steps?: Array<{ safetyConfirmed?: boolean }> })?.steps?.[0].safetyConfirmed).toBe(true);
});

test('设备详情录入真实检测值并展示可靠性与BOM', async ({ page }) => {
  let measurement: Record<string, unknown> | null = null;
  await injectUserSession(page);
  await page.route('**/api/**', async route => {
    const request = route.request();
    const pathname = new URL(request.url()).pathname;
    if (!pathname.startsWith('/api/')) return route.continue();
    if (pathname === '/api/devices') return route.fulfill(jsonResponse([{ id: 1, deviceCode: 'DEV-1', deviceName: '1号水泵', deviceModel: 'PUMP-1', status: 1 }]));
    if (pathname === '/api/devices/1/health') return route.fulfill(jsonResponse({ score: 78, riskLevel: 'medium', dataMode: 'MEASUREMENT' }));
    if (pathname === '/api/devices/1/measurements' && request.method() === 'GET') return route.fulfill(jsonResponse([]));
    if (pathname === '/api/devices/1/measurements' && request.method() === 'POST') {
      measurement = JSON.parse(request.postData() || '{}');
      return route.fulfill(jsonResponse({ quality: 'ALERT' }));
    }
    if (pathname === '/api/devices/1/reliability') return route.fulfill(jsonResponse({ mtbfHours: 120, mttrMinutes: 45, downtimeMinutes: 60, repeatFailureRate: 10, events: [] }));
    if (pathname === '/api/devices/1/bom') return route.fulfill(jsonResponse([{ partName: '6205轴承', partCode: 'BR-6205', stockQuantity: 2, safetyStock: 3 }]));
    if (pathname === '/api/work-orders') return route.fulfill(jsonResponse([]));
    if (pathname === '/api/knowledge/documents') return route.fulfill(jsonResponse([]));
    return route.fulfill(jsonResponse([]));
  });

  await page.goto('/user/device-detail?id=1', { waitUntil: 'domcontentloaded' });
  await page.locator('#metricName').fill('轴承温度');
  await page.locator('#metricCode').fill('temperature');
  await page.locator('#metricValue').fill('92');
  await page.locator('#metricWarningMin').fill('20');
  await page.locator('#metricWarningMax').fill('80');
  await page.locator('#metricNote').fill('巡检仪表实测');
  await page.locator('#measurementForm button[type="submit"]').click();
  await expect.poll(() => measurement?.metricCode).toBe('temperature');
  expect(measurement).toMatchObject({ warningMin: '20', warningMax: '80', note: '巡检仪表实测', source: 'MANUAL' });
  await expect(page.locator('#deviceBomList')).toContainText('库存不足');
  await expect(page.locator('#reliabilityStats')).toContainText('120h');
});

test('管理员可以驳回不合规的安全许可证并填写整改原因', async ({ page }) => {
  let rejection: Record<string, unknown> | null = null;
  await injectAdminSession(page);
  await page.route('**/api/**', async route => {
    const request = route.request();
    const pathname = new URL(request.url()).pathname;
    if (!pathname.startsWith('/api/')) return route.continue();
    if (pathname === '/api/devices') return route.fulfill(jsonResponse([{ id: 1, deviceName: '1号水泵' }]));
    if (pathname === '/api/users') return route.fulfill(jsonResponse([{ id: 7, username: 'worker', realName: '维修人员' }]));
    if (pathname === '/api/work-orders') return route.fulfill(jsonResponse([]));
    if (pathname === '/api/safety/permits' && request.method() === 'GET') return route.fulfill(jsonResponse([{
      id: 18, permit_no: 'SP-18', work_order_no: 'WO-18', workOrderTitle: '高压柜检修',
      operatorName: '维修人员', risk_level: 'HIGH', isolation_point: 'QF-01', lock_tag_no: 'LOCK-18',
    }]));
    if (pathname === '/api/safety/permits/18/reject') {
      rejection = JSON.parse(request.postData() || '{}');
      return route.fulfill(jsonResponse({ id: 18, permit_status: 'REJECTED' }));
    }
    if (pathname === '/api/devices/health/overview') return route.fulfill(jsonResponse({ total: 1, healthy: 1, attention: 0, risk: 0, averageScore: 90 }));
    if (pathname === '/api/reliability/overview') return route.fulfill(jsonResponse({ devices: [], failureModes: [] }));
    if (pathname === '/api/local-inference/health') return route.fulfill(jsonResponse({ mode: 'RULE_ENGINE', architecture: 'loongarch64' }));
    return route.fulfill(jsonResponse([]));
  });

  await page.goto('/admin/audit/permits', { waitUntil: 'domcontentloaded' });
  await expect(page.getByRole('button', { name: /SP-18/ })).toBeVisible();
  await page.getByPlaceholder('驳回时必须填写，批准时可留空').fill('缺少现场验电照片');
  await page.getByRole('button', { name: '驳回整改' }).click();
  await expect.poll(() => rejection?.reason).toBe('缺少现场验电照片');
});

test('管理员运维增强中心可以把工单分派给真实用户', async ({ page }) => {
  let assignment: Record<string, unknown> | null = null;
  await injectAdminSession(page);
  await page.route('**/api/**', async route => {
    const request = route.request();
    const pathname = new URL(request.url()).pathname;
    if (!pathname.startsWith('/api/')) return route.continue();
    if (pathname === '/api/devices') return route.fulfill(jsonResponse([{ id: 1, deviceName: '1号水泵' }]));
    if (pathname === '/api/users') return route.fulfill(jsonResponse([{ id: 7, username: 'worker', realName: '维修人员', roleCode: 'USER', status: '启用', teamId: 3, groupName: '电气班组' }]));
    if (pathname === '/api/maintenance-teams') return route.fulfill(jsonResponse([{ id: 3, teamCode: 'ELECTRICAL', teamName: '电气班组', status: 'ACTIVE', activeMemberCount: 1 }]));
    if (pathname === '/api/work-orders') return route.fulfill(jsonResponse([{ id: 9, code: 'WO-9', title: '水泵振动', status: '待分派' }]));
    if (pathname === '/api/work-orders/9/assign') {
      assignment = JSON.parse(request.postData() || '{}');
      return route.fulfill(jsonResponse({ id: 9, status: '待接单', assignedUserId: 7 }));
    }
    if (pathname === '/api/devices/health/overview') return route.fulfill(jsonResponse({ total: 1, healthy: 0, attention: 1, risk: 0, averageScore: 78 }));
    if (pathname === '/api/reliability/overview') return route.fulfill(jsonResponse({ devices: [], failureModes: [] }));
    if (pathname === '/api/local-inference/health') return route.fulfill(jsonResponse({ mode: 'RULE_ENGINE', architecture: 'loongarch64' }));
    return route.fulfill(jsonResponse([]));
  });

  await page.goto('/admin/orders/dispatch', { waitUntil: 'domcontentloaded' });
  await page.locator('select').nth(0).selectOption('9');
  await page.locator('select').nth(1).selectOption('3');
  await page.locator('select').nth(2).selectOption('7');
  await page.getByRole('button', { name: '确认分派' }).click();
  await expect.poll(() => assignment?.assigneeUserId).toBe(7);
  expect(assignment).toMatchObject({ teamId: 3, assignedTeam: '电气班组' });
  await expect(page.getByText('工单已分派，责任人可在任务中心接单。')).toBeVisible();
});

test('维修人员任务中心只加载本人任务并显示管理员分派信息', async ({ page }) => {
  let myRequests = 0;
  let globalRequests = 0;
  await injectUserSession(page);
  await page.route('**/api/**', async route => {
    const pathname = new URL(route.request().url()).pathname;
    if (!pathname.startsWith('/api/')) return route.continue();
    if (pathname === '/api/work-orders/my') {
      myRequests += 1;
      return route.fulfill(jsonResponse([{
        id: 41, code: 'PM-41', title: '1号水泵月度保养', deviceId: 1, deviceName: '1号水泵',
        status: '待接单', priority: '中', source: '预防性维护', assignedTeam: '机修班组',
        assigneeName: '维修人员', dueAt: '2026-07-17 12:00:00',
      }]));
    }
    if (pathname === '/api/work-orders') {
      globalRequests += 1;
      return route.fulfill(jsonResponse([]));
    }
    if (pathname === '/api/devices') return route.fulfill(jsonResponse([]));
    if (pathname === '/api/knowledge/documents') return route.fulfill(jsonResponse([]));
    return route.fulfill(jsonResponse([]));
  });

  await page.goto('/user/tasks', { waitUntil: 'domcontentloaded' });
  await expect(page.getByText('1号水泵月度保养')).toBeVisible();
  await expect(page.getByText('待接单').first()).toBeVisible();
  expect(myRequests).toBeGreaterThan(0);
  expect(globalRequests).toBe(0);
});

test('维修人员设备详情同步展示维护计划和本人预防性维护工单', async ({ page }) => {
  await injectUserSession(page);
  await page.route('**/api/**', async route => {
    const request = route.request();
    const url = new URL(request.url());
    const pathname = url.pathname;
    if (!pathname.startsWith('/api/')) return route.continue();
    if (pathname === '/api/devices') return route.fulfill(jsonResponse([{ id: 1, deviceCode: 'DEV-1', deviceName: '1号水泵', deviceModel: 'PUMP-1', status: 1 }]));
    if (pathname === '/api/devices/1/health') return route.fulfill(jsonResponse({ score: 90, riskLevel: 'low', dataMode: 'STATUS_FALLBACK' }));
    if (pathname === '/api/devices/1/measurements') return route.fulfill(jsonResponse([]));
    if (pathname === '/api/devices/1/reliability') return route.fulfill(jsonResponse({ mtbfHours: 120, mttrMinutes: 30, downtimeMinutes: 30, repeatFailureRate: 0, events: [] }));
    if (pathname === '/api/devices/1/bom') return route.fulfill(jsonResponse([]));
    if (pathname === '/api/preventive-plans' && url.searchParams.get('deviceId') === '1') return route.fulfill(jsonResponse([{
      id: 12, plan_name: '月度润滑保养', inspection_level: 'A', cycle_days: 30,
      next_run_at: '2026-08-01 08:00:00', enabled: 1, assignedTeam: '机修班组', assigneeName: '维修人员',
    }]));
    if (pathname === '/api/work-orders/my') return route.fulfill(jsonResponse([{
      id: 41, code: 'PM-41', deviceId: 1, title: '预防性维护：月度润滑保养', source: '预防性维护', status: '待接单',
    }]));
    if (pathname === '/api/knowledge/documents') return route.fulfill(jsonResponse([]));
    return route.fulfill(jsonResponse([]));
  });

  await page.goto('/user/device-detail?id=1', { waitUntil: 'domcontentloaded' });
  await expect(page.locator('#maintenancePlanList')).toContainText('月度润滑保养');
  await expect(page.locator('#maintenancePlanList')).toContainText('机修班组');
  await expect(page.locator('#deviceMaintenanceOrders')).toContainText('PM-41');
  await expect(page.locator('#deviceMaintenanceOrders a')).toHaveAttribute('href', /workorder-detail\?id=PM-41/);
});

test('维修人员只能从设备BOM为本人工单领用或退回备件', async ({ page }) => {
  let inventoryPayload: Record<string, unknown> | null = null;
  await injectUserSession(page);
  await page.route('**/api/**', async route => {
    const request = route.request();
    const pathname = new URL(request.url()).pathname;
    if (!pathname.startsWith('/api/')) return route.continue();
    if (pathname === '/api/work-orders/WO-PART-1') return route.fulfill(jsonResponse({
      id: 61, code: 'WO-PART-1', title: '水泵轴承更换', deviceId: 1, deviceName: '1号水泵',
      deviceModel: 'PUMP-1', problemDesc: '轴承异响', status: '处理中', priority: '高',
      assignedTeam: '机修班组', assigneeName: '维修人员', submitTime: '2026-07-16 20:00:00',
    }));
    if (pathname === '/api/devices/1/bom') return route.fulfill(jsonResponse([{
      id: 8, sparePartId: 3, partCode: 'BR-6205', partName: '6205轴承', stockQuantity: 6, safetyStock: 2,
    }]));
    if (pathname === '/api/spare-parts/3/transactions' && request.method() === 'POST') {
      inventoryPayload = JSON.parse(request.postData() || '{}');
      return route.fulfill(jsonResponse({ id: 3, stock_quantity: 5 }));
    }
    if (pathname === '/api/spare-parts/3/transactions' && request.method() === 'GET') {
      return route.fulfill(jsonResponse(inventoryPayload ? [{
        id: 1, transactionType: 'OUT', quantity: 1, beforeQuantity: 6, afterQuantity: 5,
        note: '更换驱动端轴承', createdAt: '2026-07-16 23:00:00',
      }] : []));
    }
    if (pathname === '/api/safety/permits') return route.fulfill(jsonResponse([]));
    if (pathname === '/api/work-orders/WO-PART-1/assignment-history') return route.fulfill(jsonResponse([]));
    if (pathname === '/api/sop/template') return route.fulfill(jsonResponse({ contentJson: '[]' }));
    return route.fulfill(jsonResponse([]));
  });

  await page.goto('/user/workorder-detail?id=WO-PART-1', { waitUntil: 'domcontentloaded' });
  await expect(page.locator('#workOrderSparePart option[value="3"]')).toContainText('6205轴承');
  await page.locator('#workOrderSparePart').selectOption('3');
  await page.locator('#workOrderInventoryQuantity').fill('1');
  await page.locator('#workOrderInventoryNote').fill('更换驱动端轴承');
  await page.locator('#saveWorkOrderInventoryBtn').click();

  await expect.poll(() => inventoryPayload).not.toBeNull();
  expect(inventoryPayload).toMatchObject({ transactionType: 'OUT', quantity: 1, workOrderId: 'WO-PART-1' });
  await expect(page.locator('#workOrderInventoryHint')).toContainText('管理员库存已同步');
  await expect(page.locator('#workOrderInventoryHistory')).toContainText('更换驱动端轴承');
});

test('管理员确认待确认工单后调用闭环接口并同步设备维护状态', async ({ page }) => {
  let closePayload: Record<string, unknown> | null = null;
  let closed = false;
  await injectAdminSession(page);
  await page.route('**/api/**', async route => {
    const request = route.request();
    const pathname = new URL(request.url()).pathname;
    if (!pathname.startsWith('/api/')) return route.continue();
    if (pathname === '/api/work-orders' && request.method() === 'GET') return route.fulfill(jsonResponse(closed ? [] : [{
      id: 51, code: 'PM-51', title: '1号水泵月度保养', status: '待确认', source: '预防性维护',
      assignedTeam: '机修班组', assigneeName: '维修人员', finalResult: '润滑完成，振动复测正常', record: '已完成月度保养',
    }]));
    if (pathname === '/api/work-orders/51/close' && request.method() === 'POST') {
      closePayload = JSON.parse(request.postData() || '{}');
      closed = true;
      return route.fulfill(jsonResponse({ id: 51, code: 'PM-51', status: '已关闭' }));
    }
    if (pathname === '/api/users') return route.fulfill(jsonResponse([]));
    if (pathname === '/api/maintenance-teams') return route.fulfill(jsonResponse([]));
    return route.fulfill(jsonResponse([]));
  });

  await page.goto('/admin/orders/dispatch', { waitUntil: 'domcontentloaded' });
  await expect(page.getByText('润滑完成，振动复测正常')).toBeVisible();
  page.once('dialog', dialog => dialog.accept());
  await page.getByRole('button', { name: '确认闭环' }).click();
  await expect.poll(() => closePayload).not.toBeNull();
  await expect(page.getByText('工单已闭环，设备最近检修日期和运行状态已同步。')).toBeVisible();
  await expect(page.getByText('暂无需要分派的打开工单。')).toBeVisible();
});

test('管理员可以创建维修班组并把维修人员加入班组', async ({ page }) => {
  let createdTeam: Record<string, unknown> | null = null;
  let memberUpdate: Record<string, unknown> | null = null;
  let teams: Array<Record<string, unknown>> = [];
  const users: Array<Record<string, any>> = [{ id: 7, username: 'worker', realName: '维修人员', roleCode: 'USER', status: '启用', teamId: null, groupName: '未分组' }];
  await injectAdminSession(page);
  await page.route('**/api/**', async route => {
    const request = route.request();
    const pathname = new URL(request.url()).pathname;
    if (!pathname.startsWith('/api/')) return route.continue();
    if (pathname === '/api/maintenance-teams' && request.method() === 'GET') return route.fulfill(jsonResponse(teams));
    if (pathname === '/api/maintenance-teams' && request.method() === 'POST') {
      createdTeam = JSON.parse(request.postData() || '{}');
      teams = [{ ...createdTeam, id: 12, memberCount: 0, activeMemberCount: 0, members: [] }];
      return route.fulfill(jsonResponse(teams[0]));
    }
    if (pathname === '/api/users' && request.method() === 'GET') return route.fulfill(jsonResponse(users));
    if (pathname === '/api/admin/users/7' && request.method() === 'PATCH') {
      memberUpdate = JSON.parse(request.postData() || '{}');
      users[0] = { ...users[0], teamId: 12, groupName: '机修一班' };
      teams[0] = { ...teams[0], memberCount: 1, activeMemberCount: 1, members: [users[0]] };
      return route.fulfill(jsonResponse(users[0]));
    }
    return route.fulfill(jsonResponse([]));
  });

  await page.goto('/admin/users/teams', { waitUntil: 'domcontentloaded' });
  await page.getByPlaceholder('例如 MECHANICAL').fill('MECH_A');
  await page.getByPlaceholder('例如 机修班组').fill('机修一班');
  await page.getByRole('button', { name: '保存班组' }).click();
  await expect.poll(() => createdTeam?.teamName).toBe('机修一班');
  await page.locator('select.min-w-56').selectOption('7');
  await page.getByRole('button', { name: '加入班组' }).click();
  await expect.poll(() => memberUpdate?.teamId).toBe(12);
  await expect(page.getByText('维修人员').last()).toBeVisible();
});

test('运维驾驶舱只保留总览并跳转到对应业务模块', async ({ page }) => {
  await injectAdminSession(page);
  await page.route('**/api/**', async route => {
    const pathname = new URL(route.request().url()).pathname;
    if (!pathname.startsWith('/api/')) return route.continue();
    if (pathname === '/api/devices/health/overview') return route.fulfill(jsonResponse({ total: 1, healthy: 1, attention: 0, risk: 0, averageScore: 92, devices: [] }));
    if (pathname === '/api/reliability/overview') return route.fulfill(jsonResponse({ devices: [], failureModes: [] }));
    if (pathname === '/api/local-inference/health') return route.fulfill(jsonResponse({ mode: 'RULE_ENGINE', architecture: 'loongarch64' }));
    return route.fulfill(jsonResponse([]));
  });

  await page.goto('/admin/operations', { waitUntil: 'domcontentloaded' });
  await expect(page.getByRole('heading', { name: '运维驾驶舱' })).toBeVisible();
  await expect(page.getByRole('link', { name: '工单分派' }).first()).toHaveAttribute('href', '/admin/orders/dispatch');
  await expect(page.getByRole('link', { name: '班组设置' }).first()).toHaveAttribute('href', '/admin/users/teams');
  await expect(page.getByRole('link', { name: '安全许可' }).first()).toHaveAttribute('href', '/admin/audit/permits');
  await expect(page.getByRole('link', { name: '备件管理' }).first()).toHaveAttribute('href', '/admin/spare-parts');
  await expect(page.getByRole('link', { name: '维护计划' }).first()).toHaveAttribute('href', '/admin/devices/maintenance');
});
