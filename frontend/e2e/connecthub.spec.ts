import { test, expect, type Page, type APIRequestContext, type Locator } from '@playwright/test';
import { randomUUID } from 'node:crypto';

const unique = (prefix: string) => `${prefix}_${randomUUID().slice(0, 12)}`;
const loginField = (page: Page) => page.getByRole('textbox', { name: /^Логин\s*\*?$/ });
const heading = (page: Page, name: string) => page.getByRole('heading', { name, exact: true, level: 1 });
const list = (page: Page) => page.getByRole('table', { name: 'Список', exact: true });
const userRow = (page: Page, login: string) => list(page).getByRole('row').filter({
    has: page.getByText(login, { exact: true }),
});

async function makeUser(request: APIRequestContext, login = unique('e2e'), referralCode?: string) {
    const response = await request.post('/api/users', { data: { login, ...(referralCode ? { referralCode } : {}) } });
    expect(response.status(), `Registration API: ${await response.text()}`).toBe(200);
    const data = await response.json() as { id: string; referralCode: string };
    expect(data.id).toBeTruthy();
    expect(data.referralCode).toMatch(/^[A-Z0-9]{8}$/);
    return { ...data, login };
}

async function signIn(page: Page, login: string) {
    await page.goto('/login');
    await expect(heading(page, 'Вход в ConnectHub')).toBeVisible();
    await loginField(page).fill(login);
    const response = page.waitForResponse(r => new URL(r.url()).pathname === '/api/login' && r.request().method() === 'POST');
    await page.getByRole('button', { name: 'Войти', exact: true }).click();
    const result = await response;
    expect(result.status(), `Login API: ${await result.text()}`).toBe(200);
    await expect(heading(page, 'Главная')).toBeVisible();
}

async function signOut(page: Page) {
    await page.getByRole('button', { name: 'Меню профиля', exact: true }).click();
    await page.getByRole('menuitem', { name: 'Выйти', exact: true }).click();
    await expect(heading(page, 'Вход в ConnectHub')).toBeVisible();
    await expect.poll(() => page.evaluate(() => localStorage.getItem('connecthub.actor'))).toBeNull();
}

async function register(page: Page, login: string) {
    await loginField(page).fill(login);
    const response = page.waitForResponse(r => new URL(r.url()).pathname === '/api/users' && r.request().method() === 'POST');
    await page.getByRole('button', { name: 'Зарегистрироваться', exact: true }).click();
    const result = await response;
    expect(result.status(), `Registration API: ${await result.text()}`).toBe(200);
    const dialog = page.getByRole('dialog');
    await expect(dialog.getByTestId('registered-id')).toHaveText(/\S/);
    await expect(dialog.getByTestId('registered-code')).toHaveText(/^[A-Z0-9]{8}$/);
    const id = await dialog.getByTestId('registered-id').innerText();
    await dialog.getByRole('button', { name: 'Перейти на главную', exact: true }).click();
    await expect(heading(page, 'Главная')).toBeVisible();
    await expect.poll(() => page.evaluate(() => localStorage.getItem('connecthub.actor'))).toBe(id);
    return id;
}

async function send(page: Page, login: string) {
    await page.goto('/friends');
    await expect(heading(page, 'Мои друзья')).toBeVisible();
    // There are two identical buttons when the friends list is empty.
    await page.getByRole('button', { name: 'Добавить друга', exact: true }).first().click();
    const dialog = page.getByRole('dialog');
    await dialog.getByRole('textbox', { name: 'Логин или ID', exact: true }).fill(login);
    await dialog.getByRole('button', { name: 'Найти', exact: true }).click();
    await expect(dialog.getByText(login, { exact: true })).toBeVisible();
    await dialog.getByRole('button', { name: 'Отправить заявку', exact: true }).click();
    await expect(dialog.getByRole('button', { name: 'Заявка отправлена', exact: true })).toBeDisabled();
    await dialog.getByRole('button', { name: 'Закрыть', exact: true }).click();
    await expect(dialog).toBeHidden();
}

async function confirm(page: Page, label: string) {
    const dialog = page.getByRole('dialog');
    await dialog.getByRole('button', { name: label, exact: true }).click();
    await expect(dialog).toBeHidden();
}

async function loadedImage(image: Locator) {
    await expect(image).toBeVisible();
    await image.scrollIntoViewIfNeeded();
    await expect.poll(() => image.evaluate((element: HTMLImageElement) => element.complete && element.naturalWidth > 0)).toBe(true);
}

test('registration, duplicate login, session restoration and logout', async ({ page }) => {
    const login = unique('register');
    await page.goto('/register');
    const id = await register(page, login);
    await page.reload();
    await expect(heading(page, 'Главная')).toBeVisible();
    await expect.poll(() => page.evaluate(() => localStorage.getItem('connecthub.actor'))).toBe(id);
    await signOut(page);
    await page.goto('/register');
    await loginField(page).fill(login);
    const duplicate = page.waitForResponse(r => new URL(r.url()).pathname === '/api/users' && r.request().method() === 'POST');
    await page.getByRole('button', { name: 'Зарегистрироваться', exact: true }).click();
    expect((await duplicate).status()).toBe(409);
    await expect(page.getByText('Этот логин уже занят.', { exact: true })).toBeVisible();
    await signIn(page, login);
    await page.goto('/profile');
    await expect(page.getByText('Вы зарегистрировались самостоятельно, без реферального приглашения.', { exact: true })).toBeVisible();
});

test('referral link, inviter profile and referral list', async ({ page, request }) => {
    const inviter = await makeUser(request);
    const login = unique('invitee');
    await page.goto('/join?ref=' + inviter.referralCode);
    await expect(page.getByRole('textbox', { name: 'Реферальный код', exact: true })).toHaveValue(inviter.referralCode);
    await register(page, login);
    await page.goto('/profile');
    await expect(page.getByText(inviter.login, { exact: true })).toBeVisible();
    await signOut(page);
    await signIn(page, inviter.login);
    await page.goto('/referrals');
    await expect(userRow(page, login)).toBeVisible();
    await expect(page.getByRole('textbox', { name: 'Персональная ссылка', exact: true }))
        .toHaveValue(new RegExp('/join\\?ref=' + inviter.referralCode + '$'));
});

test('friend request acceptance, rejection, cancellation and deletion', async ({ page, request }) => {
    const a = await makeUser(request);
    const b = await makeUser(request);
    const c = await makeUser(request);
    await signIn(page, a.login);
    await send(page, b.login);
    await page.goto('/requests?tab=outgoing&status=pending');
    await expect(userRow(page, b.login)).toContainText('Ожидает решения');
    await signOut(page);
    await signIn(page, b.login);
    await page.goto('/requests');
    const row = userRow(page, a.login);
    await row.getByRole('button', { name: 'Принять', exact: true }).click();
    await expect(list(page)).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Нет входящих заявок', exact: true })).toBeVisible();
    await expect(row).toHaveCount(0);
    await page.goto('/friends');
    await expect(userRow(page, a.login)).toBeVisible();
    await userRow(page, a.login).getByRole('button', { name: `Действия ${a.login}`, exact: true }).click();
    await page.getByRole('menuitem', { name: 'Удалить друга', exact: true }).click();
    await confirm(page, 'Удалить');
    await expect(page.getByRole('heading', { name: 'У вас пока нет друзей', exact: true })).toBeVisible();
    await expect(userRow(page, a.login)).toHaveCount(0);
    await send(page, c.login);
    await page.goto('/requests?tab=outgoing');
    const outgoing = userRow(page, c.login);
    await outgoing.getByRole('button', { name: 'Отменить', exact: true }).click();
    await confirm(page, 'Отменить заявку');
    await expect(outgoing).toContainText('Отменена');
    await signOut(page);
    await signIn(page, a.login);
    await send(page, c.login);
    await signOut(page);
    await signIn(page, c.login);
    await page.goto('/requests');
    await userRow(page, a.login).getByRole('button', { name: 'Отклонить', exact: true }).click();
    await confirm(page, 'Отклонить заявку');
    await expect(page.getByRole('heading', { name: 'Нет входящих заявок', exact: true })).toBeVisible();
    await expect(userRow(page, a.login)).toHaveCount(0);
});

test('paginated referral list uses backend totals and page navigation', async ({ page, request }) => {
    const user = await makeUser(request);
    for (let i = 0; i < 11; i++) {
        await makeUser(request, unique('page'), user.referralCode);
    }
    await signIn(page, user.login);
    await page.goto('/referrals');
    await expect(page.getByText('1–11 из 11', { exact: true })).toBeVisible();
    await expect(list(page).getByRole('row')).toHaveCount(12);
    await page.getByRole('combobox').click();
    await page.getByRole('option', { name: '10', exact: true }).click();
    await expect(page.getByText('1–10 из 11', { exact: true })).toBeVisible();
    await expect(list(page).getByRole('row')).toHaveCount(11);
    await page.getByRole('button', { name: 'Следующая страница', exact: true }).click();
    await expect(page.getByText('11–11 из 11', { exact: true })).toBeVisible();
    await expect(list(page).getByRole('row')).toHaveCount(2);
});

test('invalid login, public diagnostics and theme', async ({ page }) => {
    await page.goto('/login');
    await loginField(page).fill(unique('missing'));
    const response = page.waitForResponse(r => new URL(r.url()).pathname === '/api/login' && r.request().method() === 'POST');
    await page.getByRole('button', { name: 'Войти', exact: true }).click();
    expect((await response).status()).toBe(404);
    await expect(page.getByText('Пользователь не найден. Проверьте логин.', { exact: true })).toBeVisible();
    await page.getByRole('link', { name: 'О сервисе', exact: true }).click();
    await expect(heading(page, 'О сервисе')).toBeVisible();
    await expect(page.getByText('Сервис работает', { exact: true })).toBeVisible();
    await expect(page.getByText('Время работы', { exact: true })).toBeVisible();
    await page.getByRole('button', { name: 'Тёмная тема', exact: true }).click();
    await expect(page.getByRole('button', { name: 'Светлая тема', exact: true })).toBeVisible();
    await page.reload();
    await expect(page.getByRole('button', { name: 'Светлая тема', exact: true })).toBeVisible();
});

test('mobile navigation', async ({ page, request }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    const user = await makeUser(request);
    await signIn(page, user.login);
    await page.getByRole('button', { name: 'Открыть меню', exact: true }).click();
    // The home dashboard also contains a link with the same title.
    await page.locator('.MuiDrawer-paper').getByRole('link', { name: 'Мои друзья', exact: true }).click();
    await expect(heading(page, 'Мои друзья')).toBeVisible();
});

test('local illustrations and persistent avatar across pages and theme', async ({ page, request }) => {
    const user = await makeUser(request);
    await page.goto('/login');
    await loadedImage(page.locator('img[src*="auth"]'));
    await signIn(page, user.login);
    await loadedImage(page.getByTestId('welcome-banner').locator('img'));
    const headerAvatar = page.getByRole('button', { name: 'Меню профиля', exact: true }).getByTestId('user-avatar').locator('img');
    await loadedImage(headerAvatar);
    const src = await headerAvatar.getAttribute('src');
    expect(src).toBeTruthy();
    await page.goto('/profile');
    await expect(heading(page, 'Мой профиль')).toBeVisible();
    // Scope to the account card, not the inviter's avatar or header.
    const profileAvatar = page.locator('.MuiCard-root').filter({
        has: page.getByRole('heading', { name: 'Данные аккаунта', exact: true }),
    }).getByTestId('user-avatar').locator('img');
    await loadedImage(profileAvatar);
    await expect(profileAvatar).toHaveAttribute('src', src!);
    await page.getByRole('button', { name: 'Тёмная тема', exact: true }).click();
    await expect(page.getByRole('button', { name: 'Светлая тема', exact: true })).toBeVisible();
    await page.reload();
    await expect(heading(page, 'Мой профиль')).toBeVisible();
    await loadedImage(headerAvatar);
    await expect(headerAvatar).toHaveAttribute('src', src!);
    await expect(profileAvatar).toHaveAttribute('src', src!);
    await page.goto('/referrals');
    await loadedImage(page.locator('img[src*="referral"]'));
    await loadedImage(page.locator('img[src*="empty"]'));
});
