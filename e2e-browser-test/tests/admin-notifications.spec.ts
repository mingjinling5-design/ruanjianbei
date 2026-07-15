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

test('管理员可从平台治理中心发布公告并在通知中心查看', async ({ page }) => {
  const runtimeErrors: string[] = [];
  let published = false;
  let settingsSaved = false;
  const systemSettings = {
    systemName: '智能设备检修系统',
    supportContact: '',
    allowRegistration: true,
    maintenanceMode: false,
    notifyWorkOrder: true,
    notifyExperience: true,
    notifySystemError: true,
    sessionTimeout: 60,
    pageSize: 20,
    enableAIDiagnosis: true,
    logRetentionDays: 30,
    backupSchedule: 'daily',
  };
  const announcements = [
    {
      id: 1,
      title: '季度检修窗口安排',
      content: '本周六 02:00 至 04:00 进行系统维护，请提前保存进行中的任务。',
      category: 'MAINTENANCE',
      priority: 'HIGH',
      audience: 'ALL',
      status: 'PUBLISHED',
      publisherName: 'admin',
      publishedAt: '2026-07-15T13:30:00',
      updatedAt: '2026-07-15T13:30:00',
    },
  ];

  page.on('pageerror', error => runtimeErrors.push(error.message));
  await injectAdminSession(page);
  await page.route('**/api/**', async route => {
    const request = route.request();
    const pathname = new URL(request.url()).pathname;
    if (pathname === '/api/admin/announcements' && request.method() === 'GET') {
      return route.fulfill(jsonResponse(announcements));
    }
    if (pathname === '/api/admin/announcements' && request.method() === 'POST') {
      const data = JSON.parse(request.postData() || '{}');
      const created = {
        id: 2,
        ...data,
        status: data.publishNow ? 'PUBLISHED' : 'DRAFT',
        publisherName: 'admin',
        publishedAt: data.publishNow ? '2026-07-15T14:20:00' : null,
        updatedAt: '2026-07-15T14:20:00',
      };
      announcements.unshift(created);
      published = Boolean(data.publishNow);
      return route.fulfill(jsonResponse(created));
    }
    if (pathname === '/api/admin/system-settings' && request.method() === 'GET') {
      return route.fulfill(jsonResponse(systemSettings));
    }
    if (pathname === '/api/admin/system-settings' && request.method() === 'PUT') {
      Object.assign(systemSettings, JSON.parse(request.postData() || '{}'));
      settingsSaved = true;
      return route.fulfill(jsonResponse(systemSettings));
    }
    if (pathname === '/api/notifications') {
      return route.fulfill(jsonResponse([
        {
          id: 'announcement-1',
          type: 'ANNOUNCEMENT',
          title: announcements[0].title,
          message: announcements[0].content,
          severity: announcements[0].priority,
          status: 'OPEN',
          createdAt: announcements[0].publishedAt,
        },
      ]));
    }
    if (/\/api\/notifications\/.+\/read$/.test(pathname)) return route.fulfill(jsonResponse({ status: 'HANDLED' }));
    if (pathname === '/api/admin/overview') return route.fulfill(jsonResponse({ users: 6, devices: 12, knowledge: 8, workOrders: 4, pendingAudit: 2, openAlerts: 1, recentLogs: [] }));
    if (/\/api\/(users|devices|work-orders|knowledge|experiences|admin\/logs)/.test(pathname)) return route.fulfill(jsonResponse([]));
    return route.fulfill(jsonResponse([]));
  });

  await page.goto('/admin/overview', { waitUntil: 'domcontentloaded' });
  await expect(page.getByRole('button', { name: /平台治理中心/ })).toBeVisible();

  await page.locator('#adminAccountMenuTrigger').click();
  await expect(page.locator('#adminAccountMenu')).toBeVisible();
  await expect(page.locator('#adminAccountMenu')).toContainText('通知公告');
  await expect(page.locator('#adminAccountMenu')).toContainText('系统设置');
  await page.screenshot({ path: 'screenshots/admin-platform-menu.png', fullPage: true });

  await page.locator('[data-admin-view="announcements"]').click();
  await expect(page).toHaveURL(/\/admin\/announcements/);
  await expect(page.locator('#announcements')).toBeVisible();
  await expect(page.locator('#announcementList')).toContainText('季度检修窗口安排');

  await page.locator('#announcementTitle').fill('设备巡检制度更新');
  await page.locator('#announcementContent').fill('新版设备巡检制度将于明日起生效，请各班组负责人组织成员学习并确认。');
  await page.locator('[data-announcement-submit="publish"]').click();
  await expect.poll(() => published).toBe(true);
  await expect(page.locator('#announcementList')).toContainText('设备巡检制度更新');
  await page.screenshot({ path: 'screenshots/admin-announcement-center.png', fullPage: true });

  await page.locator('#adminNotificationTrigger').click();
  await expect(page.locator('#aifix-notification-center')).toBeVisible();
  await expect(page.locator('#aifix-notification-center')).toContainText('通知公告');
  await expect(page.locator('#aifix-notification-center')).toContainText('设备巡检制度更新');
  await page.screenshot({ path: 'screenshots/admin-notification-drawer.png', fullPage: true });

  await page.locator('.aifix-notification-close').click();
  await page.locator('#adminAccountMenuTrigger').click();
  await page.locator('[data-admin-view="settings"]').click();
  await expect(page).toHaveURL(/\/admin\/settings/);
  await expect(page.locator('#settings')).toBeVisible();
  await expect(page.locator('#settingSystemName')).toHaveValue('智能设备检修系统');
  await expect(page.locator('#settingMaintenanceMode')).toBeVisible();
  await page.locator('#settingSupportContact').fill('400-800-2026');
  await page.locator('#settingMaintenanceMode').check();
  await page.locator('#adminSettingsSaveBtn').click();
  await expect.poll(() => settingsSaved).toBe(true);
  expect(systemSettings.supportContact).toBe('400-800-2026');
  expect(systemSettings.maintenanceMode).toBe(true);
  await page.screenshot({ path: 'screenshots/admin-system-settings.png', fullPage: true });

  expect(runtimeErrors, `页面不应出现运行时错误：${runtimeErrors.join('; ')}`).toHaveLength(0);
});
