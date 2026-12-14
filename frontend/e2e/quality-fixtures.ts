import { expect, type APIRequestContext, type Page } from '@playwright/test';
import { randomUUID } from 'node:crypto';
export const nameOf = (prefix = 'quality', long = false) => {
    const base = `${prefix}_${randomUUID().replaceAll('-', '')}`;
    return long ? base.padEnd(255, 'x') : base;
};
export async function createUser(request: APIRequestContext, login = nameOf(), referralCode?: string) {
    const response = await request.post('/api/users', { data: { login, ...(referralCode ? { referralCode } : {}) } });
    expect(response.status(), await response.text()).toBe(200);
    return { ...(await response.json() as { id: string; referralCode: string }), login };
}
export async function signIn(page: Page, login: string) {
    await page.goto('/login');
    await page.getByRole('textbox', { name: /^Логин или ID\s*\*?$/ }).fill(login);
    await page.getByRole('button', { name: 'Войти', exact: true }).click();
    await expect(page.getByRole('heading', { level: 1, name: 'Главная', exact: true })).toBeVisible();
}
export async function openScreen(page: Page, path: string, title: string) {
    await page.goto(path);
    await expect(page.getByRole('heading', { level: 1, name: title, exact: true })).toBeVisible();
}
export async function noPageOverflow(page: Page) {
    await page.evaluate(async () => { await document.fonts.ready; });
    await expect.poll(() => page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth),
        { message: `Page must fit viewport at ${page.url()}` }).toBeLessThanOrEqual(1);
}
export async function seedLists(request: APIRequestContext, actor: { id: string; referralCode: string }) {
    const friend = await createUser(request, nameOf('friend', true), actor.referralCode);
    const pending = await createUser(request, nameOf('pending', true));
    const inbound = await createUser(request, nameOf('inbound', true));
    const send = async (sender: string, recipient: string) => {
        const result = await request.post('/api/friend-requests', { headers: { 'X-User-Id': sender }, data: { recipientId: recipient } });
        expect(result.status(), await result.text()).toBe(200);
        return (await result.json() as { id: string }).id;
    };
    const id = await send(actor.id, friend.id);
    const accepted = await request.post(`/api/friend-requests/${encodeURIComponent(id)}/accept`, { headers: { 'X-User-Id': friend.id } });
    expect(accepted.status(), await accepted.text()).toBe(200);
    await send(actor.id, pending.id);
    await send(inbound.id, actor.id);
    return { friend, pending };
}
export const screens = [
    ['/', 'Главная'], ['/friends', 'Мои друзья'], ['/requests', 'Заявки в друзья'],
    ['/requests?tab=outgoing', 'Заявки в друзья'], ['/referrals', 'Мои приглашения'],
    ['/profile', 'Мой профиль'], ['/about', 'О сервисе'],
] as const;
export async function waitForScreenData(page: Page, path: string) {
    if (path === '/friends' || path.startsWith('/requests') || path === '/referrals') {
        await expect(page.getByRole('table', { name: 'Список' })).toBeVisible();
    } else if (path === '/profile') {
        await expect(page.getByRole('heading', { name: 'Данные аккаунта' })).toBeVisible();
    } else if (path === '/') {
        await expect(page.getByTestId('welcome-banner')).toBeVisible();
    } else if (path === '/about') {
        await expect(page.getByText('Общий статус', { exact: true })).toBeVisible();
    }
}
