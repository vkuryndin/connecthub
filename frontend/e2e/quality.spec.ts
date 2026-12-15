import { test, expect } from '@playwright/test';
import { createUser, nameOf, noPageOverflow, openScreen, screens, seedLists, signIn, waitForScreenData } from './quality-fixtures';

const sizes = [[320, 568], [360, 800], [390, 844], [768, 1024], [900, 1200], [1024, 768], [1280, 720], [2560, 1440]] as const;
for (const [width, height] of sizes) {
    test(`responsive ${width}x${height}: all screens and long logins`, async ({ page, request }, info) => {
        test.setTimeout(120_000);
        await page.setViewportSize({ width, height });
        const user = await createUser(request, nameOf('viewport', true));
        await seedLists(request, user);
        await openScreen(page, '/login', 'Вход в ConnectHub'); await noPageOverflow(page);
        await openScreen(page, '/register', 'Создать аккаунт'); await noPageOverflow(page);
        await openScreen(page, `/join?ref=${user.referralCode}`, 'Создать аккаунт'); await noPageOverflow(page);
        await signIn(page, user.login);
        for (const [path, title] of screens) {
            await openScreen(page, path, title); await waitForScreenData(page, path); await noPageOverflow(page);
        }
        if (width === 390 || width === 1280) {
            await openScreen(page, '/profile', 'Мой профиль'); await waitForScreenData(page, '/profile');
            await info.attach('profile-light', { body: await page.screenshot({ fullPage: true, animations: 'disabled' }), contentType: 'image/png' });
            await page.getByRole('button', { name: 'Тёмная тема' }).click(); await noPageOverflow(page);
            await info.attach('profile-dark', { body: await page.screenshot({ fullPage: true, animations: 'disabled' }), contentType: 'image/png' });
        }
    });
}

test('session is synchronized across tabs and old account data disappears', async ({ page, request, context }) => {
    const a = await createUser(request), b = await createUser(request);
    await signIn(page, a.login);
    const second = await context.newPage(); await openScreen(second, '/profile', 'Мой профиль');
    await expect(second.getByRole('heading', { name: 'Данные аккаунта' })).toBeVisible();
    await page.getByRole('button', { name: 'Меню профиля' }).click();
    await page.getByRole('menuitem', { name: 'Выйти', exact: true }).click();
    await expect(second.getByRole('heading', { name: 'Вход в ConnectHub' })).toBeVisible();
    await signIn(page, b.login);
    await expect(second.getByRole('heading', { name: 'Главная', exact: true })).toBeVisible();
    await expect(second.getByTestId('welcome-banner')).toContainText(b.login);
    await expect(second.getByTestId('welcome-banner')).not.toContainText(a.login);
    await second.close();
});

test('malformed successful list response is reported and can be retried', async ({ page, request }) => {
    const actor = await createUser(request); const { friend } = await seedLists(request, actor);
    await signIn(page, actor.login);
    const pattern = '**/api/me/friends?**';
    await page.route(pattern, route => route.fulfill({ status: 200, json: { items: null, total: 1, page: 0, size: 20 } }));
    await openScreen(page, '/friends', 'Мои друзья');
    await expect(page.getByText('Сервис вернул некорректный ответ.', { exact: true })).toBeVisible();
    await page.unroute(pattern);
    await page.getByRole('button', { name: 'Повторить', exact: true }).click();
    await expect(page.getByRole('table', { name: 'Список' }).getByText(friend.login, { exact: true })).toBeVisible();
});

test('keyboard skip link focuses the main region', async ({ page }) => {
    await openScreen(page, '/about', 'О сервисе');
    await page.keyboard.press('Tab');
    const skip = page.getByRole('link', { name: 'Перейти к содержимому', exact: true });
    await expect(skip).toBeFocused(); await page.keyboard.press('Enter');
    await expect(page.getByRole('main')).toBeFocused();
});

test('unknown browser route follows the same redirect on direct navigation', async ({ page }) => {
    await page.goto('/unknown-connecthub-page');
    await expect(page.getByRole('heading', { level: 1, name: 'Вход в ConnectHub' })).toBeVisible();
});
