import { defineConfig, devices } from '@playwright/test';

// Keep the original default: Windows uses installed Chrome, CI uses bundled Chromium.
const channel = process.env.E2E_BROWSER_CHANNEL ||
    (process.platform === 'win32' && !process.env.CI ? 'chrome' : undefined);
const matrix = process.env.E2E_MATRIX === '1';
const performance = process.env.E2E_PERF === '1';
const visual = process.env.E2E_VISUAL === '1';

export default defineConfig({
    testDir: './e2e', fullyParallel: false, workers: 1, retries: 0,
    timeout: 60000, expect: { timeout: 10000 },
    reporter: [['list'], ['html', { open: 'never' }]],
    testIgnore: [...(!performance ? ['**/performance.spec.ts'] : []), ...(!visual ? ['**/visual.spec.ts'] : [])],
    use: {
        baseURL: process.env.E2E_BASE_URL || 'http://127.0.0.1:5173',
        locale: 'ru-RU', actionTimeout: 10000, navigationTimeout: 20000,
        trace: 'retain-on-failure', screenshot: 'only-on-failure',
    },
    projects: [
        { name: 'chromium', use: { ...devices['Desktop Chrome'], ...(channel ? { channel } : {}) } },
        ...(matrix ? [
            { name: 'firefox', testMatch: '**/compat.spec.ts', use: { ...devices['Desktop Firefox'] } },
            { name: 'webkit', testMatch: '**/compat.spec.ts', use: { ...devices['Desktop Safari'] } },
            { name: 'android', testMatch: '**/compat.spec.ts', use: { ...devices['Pixel 7'] } },
            { name: 'iphone', testMatch: '**/compat.spec.ts', use: { ...devices['iPhone 13'] } },
        ] : []),
    ],
});
