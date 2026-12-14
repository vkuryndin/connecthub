import { defineConfig, devices } from '@playwright/test';

// Use the installed Chrome on local Windows (no Playwright browser download).
// CI and other platforms use the bundled Chromium unless explicitly overridden.
const channel = process.env.E2E_BROWSER_CHANNEL ||
    (process.platform === 'win32' && !process.env.CI ? 'chrome' : undefined);

export default defineConfig({
    testDir: './e2e', fullyParallel: false, workers: 1, retries: 0,
    timeout: 60000, expect: { timeout: 10000 },
    reporter: [['list'], ['html', { open: 'never' }]],
    use: {
        baseURL: process.env.E2E_BASE_URL || 'http://127.0.0.1:5173',
        locale: 'ru-RU', actionTimeout: 10000, navigationTimeout: 20000,
        trace: 'retain-on-failure', screenshot: 'only-on-failure',
    },
    projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'], ...(channel ? { channel } : {}) } }],
});
