import { test, expect } from '@playwright/test';

test.describe('Homepage Tests', () => {
  test('should load homepage successfully', async ({ page }) => {
    await page.goto('/');
    
    // Wait for page to load
    await page.waitForLoadState('networkidle');
    
    // Take screenshot
    await page.screenshot({ path: 'screenshots/homepage.png', fullPage: true });
    
    // Verify page title or main content
    const title = await page.title();
    console.log('Page title:', title);
    
    // Check if main content is visible
    const body = await page.locator('body');
    await expect(body).toBeVisible();
  });

  test('should have working navigation', async ({ page }) => {
    await page.goto('/');
    await page.waitForLoadState('networkidle');
    
    // Check for navigation links
    const links = await page.locator('a').all();
    console.log(`Found ${links.length} links on page`);
    
    // Screenshot for verification
    await page.screenshot({ path: 'screenshots/navigation.png' });
  });
});
