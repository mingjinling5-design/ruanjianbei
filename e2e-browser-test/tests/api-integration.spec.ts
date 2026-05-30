import { test, expect } from '@playwright/test';

const BACKEND_URL = 'http://localhost:8080';
const FRONTEND_URL = 'http://localhost:5173';

let authToken: string;

test.beforeAll(async ({ request }) => {
  // Wait a bit to avoid rate limiting
  await new Promise(resolve => setTimeout(resolve, 2000));
  
  // Login to get token
  const response = await request.post(`${BACKEND_URL}/api/auth/login`, {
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
    expect(body.data?.status).toBe('UP');
  });

  test('should fetch health via frontend proxy', async ({ request }) => {
    // Add delay to avoid rate limiting
    await new Promise(resolve => setTimeout(resolve, 1000));
    
    const response = await request.get(`${FRONTEND_URL}/api/health`);
    expect(response.ok()).toBeTruthy();
    
    const body = await response.json();
    console.log('Frontend proxy health:', body.data?.status);
    expect(body.data?.status).toBe('UP');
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
    await page.goto('/');
    await page.waitForLoadState('networkidle');
    
    // Try to navigate to device page
    const deviceLink = page.locator('a[href*="device"], a:has-text("设备")').first();
    
    if (await deviceLink.isVisible()) {
      await deviceLink.click();
      await page.waitForLoadState('networkidle');
      await page.screenshot({ path: 'screenshots/device-page.png' });
      console.log('Device page loaded');
    } else {
      console.log('Device link not found on homepage');
      await page.screenshot({ path: 'screenshots/homepage-for-device.png' });
    }
  });

  test('should load knowledge page', async ({ page }) => {
    await page.goto('/');
    await page.waitForLoadState('networkidle');
    
    // Try to navigate to knowledge page
    const knowledgeLink = page.locator('a[href*="knowledge"], a:has-text("知识")').first();
    
    if (await knowledgeLink.isVisible()) {
      await knowledgeLink.click();
      await page.waitForLoadState('networkidle');
      await page.screenshot({ path: 'screenshots/knowledge-page.png' });
      console.log('Knowledge page loaded');
    } else {
      console.log('Knowledge link not found on homepage');
      await page.screenshot({ path: 'screenshots/homepage-for-knowledge.png' });
    }
  });

  test('should load workorder page', async ({ page }) => {
    await page.goto('/');
    await page.waitForLoadState('networkidle');
    
    // Try to navigate to workorder page
    const workorderLink = page.locator('a[href*="workorder"], a:has-text("工单")').first();
    
    if (await workorderLink.isVisible()) {
      await workorderLink.click();
      await page.waitForLoadState('networkidle');
      await page.screenshot({ path: 'screenshots/workorder-page.png' });
      console.log('Workorder page loaded');
    } else {
      console.log('Workorder link not found on homepage');
      await page.screenshot({ path: 'screenshots/homepage-for-workorder.png' });
    }
  });
});
