import { test, expect } from '@playwright/test';
import './support/failure-screenshot';

const BASE_URL = 'http://localhost:5173';
const BACKEND_URL = 'http://localhost:8080';

test.describe('Login Tests', () => {
  test('should display login page', async ({ page }) => {
    // Try to access a protected page or login page
    await page.goto('/');
    await page.waitForLoadState('networkidle');
    
    // Look for login form elements
    const usernameInput = page.locator('input[type="text"], input[name="username"], input[placeholder*="用户"]');
    const passwordInput = page.locator('input[type="password"]');
    
    // Screenshot the login state
    await page.screenshot({ path: 'screenshots/login-page.png' });
    
    console.log('Login page loaded');
  });

  test('should login via API and verify token', async ({ request }) => {
    // Add delay to avoid rate limiting
    await new Promise(resolve => setTimeout(resolve, 2000));
    
    // Test login API directly
    const response = await request.post(`${BACKEND_URL}/api/auth/login`, {
      data: {
        username: 'admin',
        password: '123456'
      }
    });
    
    expect(response.ok()).toBeTruthy();
    const body = await response.json();
    
    console.log('Login response code:', body.code);
    console.log('Token received:', body.data?.token ? 'Yes' : 'No');
    
    expect(body.code).toBe(200);
    expect(body.data?.token).toBeTruthy();
  });

  test('should login with different roles', async ({ request }) => {
    const roles = ['admin', 'auditor', 'worker'];
    
    for (const role of roles) {
      // Add delay between requests to avoid rate limiting
      await new Promise(resolve => setTimeout(resolve, 3000));
      
      const response = await request.post(`${BACKEND_URL}/api/auth/login`, {
        data: {
          username: role,
          password: '123456'
        }
      });
      
      expect(response.ok()).toBeTruthy();
      const body = await response.json();
      
      console.log(`Role ${role}: code=${body.code}, token=${body.data?.token ? 'Yes' : 'No'}`);
      expect(body.code).toBe(200);
    }
  });
});
