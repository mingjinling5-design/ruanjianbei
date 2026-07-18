import { test, expect } from '@playwright/test';
import './support/failure-screenshot';

const BACKEND_URL = 'http://localhost:8080';
const FRONTEND_URL = 'http://localhost:5173';

let authToken: string;

test.beforeAll(async ({ request }) => {
  // Wait a bit to avoid rate limiting
  await new Promise(resolve => setTimeout(resolve, 2000));
  
  // Login to get token
  const response = await request.post(`${BACKEND_URL}/api/auth/login`, {
    headers: { 'X-Forwarded-For': `e2e-api-${Date.now()}` },
    data: {
      username: 'admin',
      password: '123456'
    }
  });
  
  const body = await response.json();
  authToken = body.data?.token;
  console.log('Auth token obtained for API tests');
});

test.describe('API Integration Tests', () => {
  test('should fetch health status', async ({ request }) => {
    const response = await request.get(`${BACKEND_URL}/api/health`);
    expect(response.ok()).toBeTruthy();
    
    const body = await response.json();
    console.log('Health status:', body.data?.status);
    expect(['UP', 'DEGRADED']).toContain(body.data?.status);
  });

  test('should fetch health via frontend proxy', async ({ request }) => {
    // Add delay to avoid rate limiting
    await new Promise(resolve => setTimeout(resolve, 1000));
    
    const response = await request.get(`${FRONTEND_URL}/api/health`);
    expect(response.ok()).toBeTruthy();
    
    const body = await response.json();
    console.log('Frontend proxy health:', body.data?.status);
    expect(['UP', 'DEGRADED']).toContain(body.data?.status);
  });

  test('should fetch devices list', async ({ request }) => {
    // Add delay to avoid rate limiting
    await new Promise(resolve => setTimeout(resolve, 1000));
    
    const response = await request.get(`${BACKEND_URL}/api/devices`, {
      headers: {
        'Authorization': `Bearer ${authToken}`
      }
    });
    
    expect(response.ok()).toBeTruthy();
    const body = await response.json();
    
    console.log('Devices count:', body.data?.length);
    expect(body.code).toBe(200);
    expect(body.data?.length).toBeGreaterThan(0);
  });

  test('should fetch knowledge documents', async ({ request }) => {
    // Add delay to avoid rate limiting
    await new Promise(resolve => setTimeout(resolve, 1000));
    
    const response = await request.get(`${BACKEND_URL}/api/knowledge/documents`, {
      headers: {
        'Authorization': `Bearer ${authToken}`
      }
    });
    
    expect(response.ok()).toBeTruthy();
    const body = await response.json();
    
    console.log('Knowledge documents response code:', body.code);
    expect(body.code).toBe(200);
  });

  test('should fetch work orders', async ({ request }) => {
    // Add delay to avoid rate limiting
    await new Promise(resolve => setTimeout(resolve, 1000));
    
    const response = await request.get(`${BACKEND_URL}/api/work-orders`, {
      headers: {
        'Authorization': `Bearer ${authToken}`
      }
    });
    
    expect(response.ok()).toBeTruthy();
    const body = await response.json();
    
    console.log('Work orders response code:', body.code);
    expect(body.code).toBe(200);
  });

  test('should fetch dashboard data', async ({ request }) => {
    // Add delay to avoid rate limiting
    await new Promise(resolve => setTimeout(resolve, 1000));
    
    const response = await request.get(`${BACKEND_URL}/api/dashboard`, {
      headers: {
        'Authorization': `Bearer ${authToken}`
      }
    });
    
    expect(response.ok()).toBeTruthy();
    const body = await response.json();
    
    console.log('Dashboard response code:', body.code);
    expect(body.code).toBe(200);
  });
});

test.describe('Frontend Page Tests', () => {
  test('should load device page', async ({ page }) => {
    await page.addInitScript((token) => {
      localStorage.setItem('token', token as string);
      localStorage.setItem('username', 'admin');
      localStorage.setItem('role', 'user');
    }, authToken);
    await page.goto('/user/home', { waitUntil: 'domcontentloaded' });
    const deviceLink = page.locator('nav a', { hasText: '设备台账' }).first();
    await expect(deviceLink, 'homepage must expose a real device ledger navigation link').toBeVisible();
    await expect(deviceLink).toHaveAttribute('href', /设备台账|device/i);
    await deviceLink.click();
    expect(decodeURIComponent(new URL(page.url()).pathname)).toMatch(/设备台账|device/i);
    await expect(page.locator('body')).toContainText('设备');
    await page.screenshot({ path: 'screenshots/device-page.png' });
  });

  test('should load knowledge page', async ({ page }) => {
    await page.addInitScript((token) => {
      localStorage.setItem('token', token as string);
      localStorage.setItem('username', 'admin');
      localStorage.setItem('role', 'user');
    }, authToken);
    await page.goto('/user/home', { waitUntil: 'domcontentloaded' });
    const knowledgeLink = page.locator('nav a', { hasText: '智能知识库' }).first();
    await expect(knowledgeLink, 'homepage must expose a real knowledge navigation link').toBeVisible();
    await expect(knowledgeLink).toHaveAttribute('href', /ai知识库|knowledge/i);
    await knowledgeLink.click();
    expect(decodeURIComponent(new URL(page.url()).pathname)).toMatch(/ai知识库|knowledge/i);
    await expect(page.locator('body')).toContainText('知识');
    await page.screenshot({ path: 'screenshots/knowledge-page.png' });
  });

  test('should load workorder page', async ({ page }) => {
    await page.addInitScript((token) => {
      localStorage.setItem('token', token as string);
      localStorage.setItem('username', 'admin');
      localStorage.setItem('role', 'user');
    }, authToken);
    await page.goto('/user/home', { waitUntil: 'domcontentloaded' });
    const workorderLink = page.locator('nav a', { hasText: '任务中心' }).first();
    await expect(workorderLink, 'homepage must expose a real work-order navigation link').toBeVisible();
    await expect(workorderLink).toHaveAttribute('href', /任务中心|workorder|user\/tasks/i);
    await workorderLink.click();
    expect(decodeURIComponent(new URL(page.url()).pathname)).toMatch(/任务中心|workorder|user\/tasks/i);
    await expect(page.locator('body')).toContainText('工单');
    await page.screenshot({ path: 'screenshots/workorder-page.png' });
  });
});
