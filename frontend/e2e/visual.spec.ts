import { test, expect } from '@playwright/test';
import { openScreen } from './quality-fixtures';
const user = { id: 'U42', login: 'ConnectHub Demo' };
const code = 'DEMO0001';
for (const mode of ['light', 'dark'] as const) {
    for (const width of [390, 1280]) {
        test(`visual ${mode} ${width}: profile and referrals`, async ({ page }) => {
            await page.setViewportSize({ width, height: width === 390 ? 844 : 900 });
            await page.addInitScript(({ id, mode }) => {
                localStorage.setItem('connecthub.actor', id);
                localStorage.setItem('connecthub.theme', mode);
            }, { id: user.id, mode });
            // Fixed fixture for reproducible screenshots only; the ordinary E2E suite uses the real backend.
            await page.route('**/api/**', route => {
                const url = new URL(route.request().url());
                if (url.pathname === '/api/me') return route.fulfill({ json: user });
                if (url.pathname === '/api/me/referral-code') return route.fulfill({ json: { referralCode: code } });
                if (url.pathname === '/api/me/referrals') return route.fulfill({ json: { items: [{ id: 'U43', login: 'Приглашённый пользователь' }], total: 1, page: Number(url.searchParams.get('page')), size: Number(url.searchParams.get('size')) } });
                if (['/api/me/friends', '/api/me/friend-requests/incoming', '/api/me/friend-requests/outgoing'].includes(url.pathname)) return route.fulfill({ json: { items: [], total: 0, page: Number(url.searchParams.get('page')), size: Number(url.searchParams.get('size')) } });
                return route.fulfill({ status: 404, json: { detail: 'Unexpected visual fixture endpoint' } });
            });
            await openScreen(page, '/profile', 'Мой профиль');
            await expect(page.getByTestId('profile-artwork')).toBeVisible();
            await expect(page.getByRole('heading', { name: 'Данные аккаунта' })).toBeVisible();
            await expect(page.getByText(code, { exact: true })).toBeVisible();
            await expect(page).toHaveScreenshot(`profile-${mode}-${width}.png`, { fullPage: true, animations: 'disabled', caret: 'hide' });
            await openScreen(page, '/referrals', 'Мои приглашения');
            await expect(page.getByRole('table', { name: 'Список' }).getByText('Приглашённый пользователь')).toBeVisible();
            // Origin differs between local and CI deployments; the link is still tested by E2E-22.
            await expect(page).toHaveScreenshot(`referrals-${mode}-${width}.png`, { fullPage: true, animations: 'disabled', caret: 'hide', mask: [page.getByRole('textbox', { name: 'Персональная ссылка' })] });
        });
    }
}
