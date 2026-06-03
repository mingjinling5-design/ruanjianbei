import { test } from '@playwright/test';
import * as fs from 'fs';
import * as path from 'path';

const SCREENSHOT_DIR = path.resolve(__dirname, '..', '..', 'screenshots');
if (!fs.existsSync(SCREENSHOT_DIR)) {
  fs.mkdirSync(SCREENSHOT_DIR, { recursive: true });
}

test.afterEach(async ({ page }, testInfo) => {
  if (testInfo.status === testInfo.expectedStatus) return;

  const safeName = testInfo.title.replace(/[^a-zA-Z0-9一-鿿_-]/g, '_');
  const filePath = path.join(SCREENSHOT_DIR, `${safeName}-${Date.now()}.png`);

  try {
    await page.screenshot({ path: filePath, fullPage: true });
    await testInfo.attach('failure-screenshot', { path: filePath, contentType: 'image/png' });
  } catch {
    // The page may already be closed by Playwright after a hard failure.
  }
});
