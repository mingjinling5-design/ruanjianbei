import { expect, test, type Page, type Route } from '@playwright/test';
import './support/failure-screenshot';

function jsonResponse(data: unknown): Parameters<Route['fulfill']>[0] {
  return {
    status: 200,
    contentType: 'application/json',
    body: JSON.stringify({ code: 200, message: 'success', data }),
  };
}

async function injectAdminSession(page: Page) {
  await page.addInitScript(() => {
    const payload = btoa(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 3600 }));
    localStorage.setItem('token', `e2e.${payload}.signature`);
    localStorage.setItem('username', 'admin');
    localStorage.setItem('role', 'admin');
  });
}

test('管理员用户权限页面首次加载始终使用完整权限表格', async ({ page }) => {
  const runtimeErrors: string[] = [];
  let userRequestCount = 0;
  const users = [
    {
      id: 1,
      username: 'admin',
      realName: '系统管理员',
      name: '系统管理员',
      groupName: 'System Administrators',
      roleCode: 'ADMINISTRATOR',
      role: '管理员',
      scope: '管理总览、审核中心、工单监管、知识库、设备、用户权限、系统日志',
      phone: '',
      email: '',
      status: '启用',
    },
    {
      id: 3,
      username: 'worker',
      realName: '维修人员',
      name: '维修人员',
      groupName: 'Maintenance Team',
      roleCode: 'USER',
      role: '维修人员',
      scope: '员工端工作台、工单处理、知识检索、设备查看',
      phone: '13900000000',
      email: 'worker@example.com',
      status: '启用',
    },
  ];

  page.on('pageerror', error => runtimeErrors.push(error.message));
  await injectAdminSession(page);
  await page.route('**/api/**', async route => {
    const pathname = new URL(route.request().url()).pathname;
    if (pathname === '/api/users' && route.request().method() === 'GET') {
      userRequestCount += 1;
      // The enhanced and legacy admin modules request the same endpoint.
      // Delay every second response so the legacy request completes last,
      // which reproduces the historical first-load race deterministically.
      if (userRequestCount % 2 === 0) {
        await new Promise(resolve => setTimeout(resolve, 350));
      }
      return route.fulfill(jsonResponse(users));
    }
    if (pathname === '/api/admin/overview') {
      return route.fulfill(jsonResponse({ users: users.length, devices: 0, knowledge: 0, workOrders: 0, pendingAudit: 0, openAlerts: 0, recentLogs: [] }));
    }
    return route.fulfill(jsonResponse([]));
  });

  for (let attempt = 0; attempt < 3; attempt += 1) {
    if (attempt === 0) {
      await page.goto('/admin/users', { waitUntil: 'domcontentloaded' });
    } else {
      await page.reload({ waitUntil: 'domcontentloaded' });
    }

    await expect(page.locator('#users')).toBeVisible();
    const rows = page.locator('#usersTableBody tr');
    await expect(rows).toHaveCount(users.length, { timeout: 10000 });
    await expect(rows.first()).toContainText('admin');
    await expect(rows.first()).toContainText('System Administrators');
    await expect(rows.nth(1)).toContainText('Maintenance Team');
    await expect(page.locator('#usersTableBody [data-admin-user-edit]')).toHaveCount(users.length);
    await expect(page.locator('#usersTableBody [data-admin-user-reset]')).toHaveCount(users.length);
    await expect(page.locator('#usersTableBody [data-user-toggle]')).toHaveCount(users.length);
  }

  expect(runtimeErrors, `页面不应出现运行时错误：${runtimeErrors.join('; ')}`).toHaveLength(0);
});
