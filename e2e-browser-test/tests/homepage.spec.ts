import { test, expect, type Page, type Route } from '@playwright/test';
import './support/failure-screenshot';

const MOCK_DEVICES = [
  { id: 1, deviceCode: 'DX-2025', deviceName: 'DX-2025 电机控制柜', deviceModel: 'DX-2025', status: 1, area: 'A车间' },
  { id: 2, deviceCode: 'VF-800', deviceName: 'VF-800 变频器', deviceModel: 'VF-800', status: 1, area: 'B车间' },
  { id: 3, deviceCode: 'RB-410', deviceName: 'RB-410 机器人关节', deviceModel: 'RB-410', status: 1, area: 'C车间' },
];

const MOCK_WORK_ORDERS = [
  { id: 101, code: 'WO-20250601-001', deviceName: 'DX-2025 电机控制柜', deviceModel: 'DX-2025', problemDesc: '运行异响排查', priority: '高', status: 'PROCESSING', contact: '张工程师', submitTime: '2025-06-01 08:30' },
  { id: 102, code: 'WO-20250601-002', deviceName: 'VF-800 变频器', deviceModel: 'VF-800', problemDesc: '振动异常', priority: '中', status: 'PENDING', contact: '李技术员', submitTime: '2025-06-01 09:15' },
];

const MOCK_KNOWLEDGE = [
  { id: 1, title: '空压机常见故障诊断手册', fileType: 'PDF', sourceType: 'UPLOAD', parseStatus: 'COMPLETED', vectorStatus: 'INDEXED', fileName: '空压机故障手册.pdf', documentId: 'DOC-001' },
];

const MOCK_KNOWLEDGE_DETAIL = {
  id: 1,
  title: '空压机常见故障诊断手册',
  fileName: '空压机故障手册.pdf',
  fileType: 'PDF',
  parseStatus: 'COMPLETED',
  vectorStatus: 'INDEXED',
  documentId: 'DOC-001',
  sourceType: 'UPLOAD',
};

const REAL_KNOWLEDGE_TEXT = [
  '空压机常见故障诊断手册',
  '故障现象：设备启动后压力上升缓慢，并伴随间歇性异响。',
  '处理建议：检查进气滤芯、润滑油位和皮带张力，确认排气阀无卡滞。'
].join('\n');

const FORBIDDEN_RUNTIME_PATTERNS = [
  /echarts\s+is\s+not\s+defined/i,
  /MutationObserver\.observe/i,
  /parameter\s+1\s+is\s+not\s+of\s+type\s+'Node'/i,
  /cdn\.tailwindcss\.com/i,
  /should\s+not\s+be\s+used\s+in\s+production/i,
];

function jsonResponse(data: unknown): Parameters<Route['fulfill']>[0] {
  return {
    status: 200,
    contentType: 'application/json',
    body: JSON.stringify({ code: 200, message: 'success', data }),
  };
}

function injectAuthBeforeLoad(page: Page) {
  return page.addInitScript(() => {
    // The Vue router validates the JWT shape and expiry before entering a
    // protected route. The API calls are mocked below, so a signed token is
    // unnecessary; use a deterministic, non-expired test token instead.
    const payload = btoa(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 3600 }))
      .replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
    const token = `e2e.${payload}.signature`
    localStorage.setItem('token', token);
    localStorage.setItem('aifix-token', token);
    localStorage.setItem('username', '测试工程师');
    localStorage.setItem('role', 'user');
    (window as unknown as { AIFIX_DEV_AUTO_LOGIN: string }).AIFIX_DEV_AUTO_LOGIN = 'true';
  });
}

async function mockAllApiRoutes(page: Page, workOrders = MOCK_WORK_ORDERS) {
  await page.route('**/api/**', async route => {
    const request = route.request();
    const url = new URL(request.url());
    const pathname = url.pathname;
    const method = request.method();
    if (!pathname.startsWith('/api/')) return route.continue();

    if (/\/api\/(auth|dev\/auth)/.test(pathname)) {
      return route.fulfill(jsonResponse({ token: 'e2e-test-token', username: '测试工程师', role: 'user' }));
    }

    if (/\/api\/work-orders(\/|$)/.test(pathname)) {
      if (method === 'POST') return route.fulfill(jsonResponse({ id: 999, code: 'WO-20250602-NEW' }));
      return route.fulfill(jsonResponse(workOrders));
    }

    if (/\/api\/devices(\/|$)/.test(pathname)) {
      return route.fulfill(jsonResponse(MOCK_DEVICES));
    }

    if (/\/api\/knowledge\/documents\/\d+\/file/.test(pathname)) {
      return route.fulfill({
        status: 200,
        contentType: 'text/plain; charset=utf-8',
        body: REAL_KNOWLEDGE_TEXT,
      });
    }
    if (/\/api\/knowledge\/documents\/\d+\/viewer/.test(pathname)) {
      return route.fulfill(jsonResponse(MOCK_KNOWLEDGE_DETAIL));
    }
    if (/\/api\/knowledge\/documents\/\d+/.test(pathname)) {
      return route.fulfill(jsonResponse(MOCK_KNOWLEDGE_DETAIL));
    }
    if (/\/api\/knowledge/.test(pathname)) {
      return route.fulfill(jsonResponse(MOCK_KNOWLEDGE));
    }

    if (/\/api\/dashboard|\/api\/user|\/api\/notifications/.test(pathname)) {
      return route.fulfill(jsonResponse({ status: 'UP' }));
    }

    return route.fulfill(jsonResponse(null));
  });
}

function collectRuntimeIssues(page: Page) {
  const issues: string[] = [];
  page.on('pageerror', error => issues.push(`pageerror: ${error.message}`));
  page.on('console', msg => {
    if (msg.type() !== 'error' && msg.type() !== 'warning') return;
    issues.push(`${msg.type()}: ${msg.text()}`);
  });
  return issues;
}

function expectNoForbiddenRuntimeIssues(issues: string[], context: string) {
  const forbidden = issues.filter(issue => FORBIDDEN_RUNTIME_PATTERNS.some(pattern => pattern.test(issue)));
  expect(forbidden, `${context} 不应出现可见运行时错误或 Tailwind CDN warning。收集到: ${issues.join('; ')}`).toHaveLength(0);
}

test.describe('前端质量治理 E2E 测试', () => {
  test('首页必须能找到真实导航链接', async ({ page }) => {
    const runtimeIssues = collectRuntimeIssues(page);
    await injectAuthBeforeLoad(page);
    await mockAllApiRoutes(page);

    await page.goto('/user/home', { waitUntil: 'domcontentloaded', timeout: 30000 });
    const mainNav = page.locator('nav').filter({ has: page.locator('a[href="/user/home"]') }).first();
    await expect(mainNav, '首页必须渲染真实导航容器').toBeVisible({ timeout: 10000 });
    await expect(mainNav.locator('a'), '首页导航链接数量应覆盖主功能入口').toHaveCount(5, { timeout: 10000 });

    const requiredNavItems = [
      { label: '首页', hrefPattern: /user\/home/ },
      { label: '工作台', hrefPattern: /user\/workbench/ },
      { label: '任务中心', hrefPattern: /user\/tasks/ },
      { label: '智能知识库', hrefPattern: /user\/knowledge/i },
      { label: '设备台账', hrefPattern: /user\/devices/i },
    ];

    for (const { label, hrefPattern } of requiredNavItems) {
      const link = mainNav.locator('a', { hasText: label }).first();
      await expect(link, `导航链接「${label}」必须可见`).toBeVisible({ timeout: 10000 });
      const href = await link.getAttribute('href');
      expect(href, `导航链接「${label}」必须有 href`).toBeTruthy();
      expect(href, `导航链接「${label}」不能是占位符`).not.toBe('#');
      expect(href, `导航链接「${label}」href 应指向真实页面`).toMatch(hrefPattern);

      const response = await page.request.get(new URL(href!, page.url()).toString());
      expect(response.status(), `导航链接「${label}」目标页面应可访问`).toBeLessThan(400);
    }

    await expect(page).toHaveTitle(/智能设备检修系统/);
    expectNoForbiddenRuntimeIssues(runtimeIssues, '首页');
  });

  test('任务中心不得显示 echarts is not defined', async ({ page }) => {
    const runtimeIssues = collectRuntimeIssues(page);
    await injectAuthBeforeLoad(page);
    await mockAllApiRoutes(page);

    await page.goto('/user/tasks', { waitUntil: 'domcontentloaded', timeout: 30000 });
    await expect(page.locator('#statusChart'), '状态分布图表容器必须存在').toBeAttached({ timeout: 10000 });
    await expect(page.locator('#metricGrid > div'), '指标区应渲染统计卡片').toHaveCount(4, { timeout: 10000 });
    await expect(page.locator('#orderRows tr'), '工单表格应渲染 mock 数据行').toHaveCount(MOCK_WORK_ORDERS.length, { timeout: 10000 });
    await expect(page.locator('#orderRows')).toContainText('运行异响排查');

    expectNoForbiddenRuntimeIssues(runtimeIssues, '任务中心');
  });

  test('智能知识库详情必须显示真实正文或PDF预览', async ({ page }) => {
    const runtimeIssues = collectRuntimeIssues(page);
    await injectAuthBeforeLoad(page);
    await mockAllApiRoutes(page);

    await page.goto('/user/knowledge-detail?id=1', { waitUntil: 'domcontentloaded', timeout: 30000 });
    await expect(page.locator('#kbTitle'), '标题应加载为后端返回的真实文档标题').toHaveText(MOCK_KNOWLEDGE_DETAIL.title, { timeout: 15000 });
    await expect(page.locator('#docId'), '文档ID应加载').toHaveText(MOCK_KNOWLEDGE_DETAIL.documentId);

    const pdfSrc = await page.locator('#pdfViewer').getAttribute('src').catch(() => null);
    const textVisible = await page.locator('#textContent').isVisible().catch(() => false);
    const textValue = await page.locator('#textContent').textContent().catch(() => '');
    expect(pdfSrc || (textVisible && textValue?.trim()), 'PDF 预览或文本正文至少一个应可用').toBeTruthy();
    await expect(page.locator('#textContent'), '知识详情应渲染真实文档正文').toContainText('故障现象：设备启动后压力上升缓慢', { timeout: 10000 });
    await expect(page.locator('#loadingStatus')).toHaveText('文本内容加载完成');

    expectNoForbiddenRuntimeIssues(runtimeIssues, '智能知识库详情');
  });

  test('工单新增必须成功并在列表出现', async ({ page }) => {
    const runtimeIssues = collectRuntimeIssues(page);
    let postReceived = false;
    let postBody: Record<string, unknown> | null = null;

    await injectAuthBeforeLoad(page);

    await page.route('**/api/**', async route => {
      const request = route.request();
      const url = new URL(request.url());
      const pathname = url.pathname;
      const method = request.method();
      if (!pathname.startsWith('/api/')) return route.continue();

      if (/\/api\/(auth|dev\/auth)/.test(pathname)) {
        return route.fulfill(jsonResponse({ token: 'e2e-test-token', username: '测试工程师', role: 'user' }));
      }

      if (/\/api\/work-orders(\/|$)/.test(pathname)) {
        if (method === 'POST') {
          postReceived = true;
          try {
            postBody = JSON.parse(request.postData() || '{}');
          } catch {
            postBody = null;
          }
          return route.fulfill(jsonResponse({ id: 999, code: 'WO-20250602-NEW' }));
        }

        const rows = [...MOCK_WORK_ORDERS];
        if (postReceived) {
          rows.push({
            id: 999,
            code: 'WO-20250602-NEW',
            deviceName: 'DX-2025 电机控制柜',
            deviceModel: 'DX-2025',
            problemDesc: 'E2E自动测试工单',
            priority: '中',
            status: 'PENDING',
            contact: '测试工程师',
            submitTime: '2025-06-02 10:00',
          });
        }
        return route.fulfill(jsonResponse(rows));
      }

      if (/\/api\/devices(\/|$)/.test(pathname)) {
        return route.fulfill(jsonResponse(MOCK_DEVICES));
      }

      return route.fulfill(jsonResponse(null));
    });

    await page.goto('/user/tasks', { waitUntil: 'domcontentloaded', timeout: 30000 });
    await expect(page.locator('#orderRows tr')).toHaveCount(MOCK_WORK_ORDERS.length, { timeout: 10000 });

    await page.locator('#openCreateBtn').click();
    const modal = page.locator('#createModal');
    await expect(modal).toBeVisible({ timeout: 5000 });

    await page.waitForFunction(() => {
      const select = document.getElementById('createDevice') as HTMLSelectElement | null;
      return !!select && !select.disabled && select.options.length > 0;
    }, { timeout: 8000 });
    await page.locator('#createDevice').selectOption({ index: 0 });

    await page.locator('#createTitle').fill('E2E自动测试工单');
    await page.locator('#createProblem').fill('由 Playwright E2E 测试自动创建，验证工单提交流程。');
    await page.locator('#createSubmitBtn').click();

    await expect(modal).toBeHidden({ timeout: 10000 });
    expect(postReceived, '应向后端发送 POST 请求').toBe(true);
    expect(postBody, 'POST 请求应包含工单数据').toBeTruthy();
    expect(postBody?.title, 'POST 请求应包含填写的标题').toBe('E2E自动测试工单');
    expect(postBody?.problemDesc, 'POST 请求应包含填写的故障描述').toContain('Playwright E2E 测试');

    await page.locator('#refreshBtn').click();
    await expect(page.locator('#orderRows'), '列表应包含新工单').toContainText('E2E自动测试工单', { timeout: 10000 });
    expectNoForbiddenRuntimeIssues(runtimeIssues, '工单新增');
  });

  test('首页、任务中心和工作台不得出现可见控制台错误', async ({ page }) => {
    const runtimeIssues = collectRuntimeIssues(page);
    await injectAuthBeforeLoad(page);
    await mockAllApiRoutes(page);

    const protectedImageHeaders: string[] = [];
    await page.route('**/api/knowledge/images/42/file', async route => {
      protectedImageHeaders.push(route.request().headers().authorization || '');
      await route.fulfill({
        status: 200,
        contentType: 'image/png',
        body: Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=', 'base64')
      });
    });

    for (const url of ['/user/home', '/user/tasks', '/user/workbench']) {
      await page.goto(url, { waitUntil: 'domcontentloaded', timeout: 30000 });
      await page.waitForLoadState('networkidle', { timeout: 10000 }).catch(() => {});
      if (url === '/user/workbench') {
        await page.evaluate(() => {
          const image = document.createElement('img');
          image.id = 'authenticated-image-probe';
          image.dataset.role = 'reference-image';
          image.src = '/api/knowledge/images/42/file';
          document.querySelector('.legacy-static-page')?.appendChild(image);
        });
        await expect.poll(
          () => page.locator('#authenticated-image-probe').getAttribute('src'),
          { message: 'Protected image should be replaced with an authenticated Blob URL.' }
        ).toMatch(/^blob:/);
        expect(protectedImageHeaders.some(header => header.startsWith('Bearer '))).toBeTruthy();
      }
      expectNoForbiddenRuntimeIssues(runtimeIssues, url);
      runtimeIssues.length = 0;
    }
  });
});
