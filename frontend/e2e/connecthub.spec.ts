import { test, expect, type Page, type APIRequestContext, type Locator } from '@playwright/test';
import { randomUUID } from 'node:crypto';
import { readFileSync } from 'node:fs';
const appVersion = readFileSync(new URL('../../VERSION', import.meta.url), 'utf8').trim();

const unique = (prefix: string) => `${prefix}_${randomUUID().slice(0, 12)}`;
const loginField = (page: Page) => page.getByRole('textbox', { name: /^Логин\s*\*?$/ });
const signInField = (page: Page) => page.getByRole('textbox', { name: /^Логин или ID\s*\*?$/ });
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
    await signInField(page).fill(login);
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
    await expect(dialog).toHaveCSS('outline-style', 'none');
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
    // Resolve the current DOM node on each poll: loading or tab changes may replace it.
    await expect.poll(() => image.evaluateAll(elements => {
        if (elements.length !== 1) return false;
        const element = elements[0] as HTMLImageElement;
        element.scrollIntoView({ block: 'nearest', inline: 'nearest' });
        return element.isConnected && element.complete && element.naturalWidth > 0;
    }), { message: 'Illustration must load successfully' }).toBe(true);
    await expect(image).toBeVisible();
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
    await expect(page.getByText('Учётная запись с таким логином уже существует.', { exact: true })).toBeVisible();
    await signIn(page, login);
    await page.goto('/profile');
    await expect(page.getByText('Вы зарегистрировались самостоятельно, без реферального приглашения.', { exact: true })).toBeVisible();
});

test('sign in by existing ID and choose the correct account on collision', async ({ page, request }) => {
    const actor = await makeUser(request);
    await page.goto('/login');
    await signInField(page).fill(actor.id);
    const profile = page.waitForResponse(r => new URL(r.url()).pathname === '/api/me' && r.request().headers()['x-user-id'] === actor.id);
    await page.getByRole('button', { name: 'Войти', exact: true }).click();
    expect((await profile).status()).toBe(200);
    await expect(heading(page, 'Главная')).toBeVisible();
    await expect.poll(() => page.evaluate(() => localStorage.getItem('connecthub.actor'))).toBe(actor.id);
    await signOut(page);

    const other = await makeUser(request, actor.id);
    await signInField(page).fill(actor.id);
    await page.getByRole('button', { name: 'Войти', exact: true }).click();
    await expect(page.getByText('Логин и ID совпадают у разных пользователей. Выберите аккаунт.', { exact: true })).toBeVisible();
    expect(await page.evaluate(() => localStorage.getItem('connecthub.actor'))).toBeNull();
    await page.getByRole('button', { name: `По ID: ${actor.login} (${actor.id})`, exact: true }).click();
    await expect(heading(page, 'Главная')).toBeVisible();
    await expect.poll(() => page.evaluate(() => localStorage.getItem('connecthub.actor'))).toBe(actor.id);
    await signOut(page);
    await signInField(page).fill(actor.id);
    await page.getByRole('button', { name: 'Войти', exact: true }).click();
    await page.getByRole('button', { name: `По логину: ${other.login} (${other.id})`, exact: true }).click();
    await expect(heading(page, 'Главная')).toBeVisible();
    await expect.poll(() => page.evaluate(() => localStorage.getItem('connecthub.actor'))).toBe(other.id);
});

test('referral link, inviter profile and referral list', async ({ page, request }) => {
    const inviter = await makeUser(request);
    const login = unique('invitee');
    await page.goto('/join?ref=' + inviter.referralCode);
    await expect(page.getByRole('textbox', { name: 'Реферальный код', exact: true })).toHaveValue(inviter.referralCode);
    await expect(page.getByText('Реферальный код действителен.', { exact: true })).toBeVisible();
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
    await page.clock.install();
    await page.goto('/login');
    await signInField(page).fill(unique('missing'));
    const response = page.waitForResponse(r => new URL(r.url()).pathname === '/api/login' && r.request().method() === 'POST');
    await page.getByRole('button', { name: 'Войти', exact: true }).click();
    expect((await response).status()).toBe(404);
    await expect(page.getByText('Пользователь не найден. Проверьте логин или ID.', { exact: true })).toBeVisible();
    await page.getByRole('link', { name: 'О сервисе', exact: true }).click();
    await expect(heading(page, 'О сервисе')).toBeVisible();
    await expect(page.getByText('ConnectHub — сервис друзей и реферальных приглашений', { exact: true })).toBeVisible();
    await expect(page.getByText('Сервис работает', { exact: true })).toBeVisible();
    await expect(page.getByText('Время работы', { exact: true })).toBeVisible();
    const healthCard = page.locator('.MuiCard-root').filter({ has: page.getByRole('heading', { name: 'Состояние приложения · Health Check', exact: true }) });
    await expect(healthCard.getByText('UP', { exact: true })).toHaveCount(5);
    for (const label of ['Общий статус', 'Работоспособность (Liveness)', 'Готовность к запросам (Readiness)', 'Диагностика окружения', 'Подключение к PostgreSQL']) {
        await expect(healthCard.getByText(label, { exact: true })).toBeVisible();
    }
    for (const label of ['Приложение', 'Операционная система', 'Версия ОС / ядра', 'Архитектура', 'Имя хоста / контейнера', 'IP-адреса приложения', 'Название базы данных', 'Версия PostgreSQL', 'IP-адрес сервера БД', 'Порт сервера БД', 'IP-адрес клиента со стороны БД', 'Память JVM Heap', 'Загрузка CPU процесса', 'Потоки JVM', 'Ответ API (из браузера)', 'Версия схемы Flyway', 'Git commit', 'Дата сборки', 'Запуск сервиса', 'Серверное время (последний опрос)']) {
        await expect(page.getByText(label, { exact: true })).toBeVisible();
    }
    for (const [label, href] of [['Swagger / OpenAPI', '/swagger-ui/index.html'], ['OpenAPI JSON', '/v3/api-docs'], ['Health Check · JSON', '/actuator/health'], ['Диагностика окружения · JSON', '/actuator/health/environment'], ['GitHub Repository', 'https://github.com/vkuryndin/connecthub']]) {
        await expect(page.getByRole('link', { name: label, exact: true })).toHaveAttribute('href', href);
    }
    for (const label of ['Версия backend', 'Версия frontend']) {
        await expect(page.locator('.MuiCard-root').filter({ has: page.getByText(label, { exact: true }) }).getByText(appVersion, { exact: true })).toBeVisible();
    }
    const endpoints = ['/actuator/health', '/actuator/health/liveness', '/actuator/health/readiness', '/actuator/health/environment', '/actuator/info'];
    const responses = () => Promise.all(endpoints.map(path => page.waitForResponse(r => new URL(r.url()).pathname === path && r.request().method() === 'GET')));
    const manual = responses();
    await page.getByRole('button', { name: 'Обновить', exact: true }).click();
    expect((await manual).every(r => r.ok())).toBe(true);
    await expect(page.getByRole('button', { name: 'Обновить', exact: true })).toBeEnabled();
    const automatic = responses();
    await page.clock.fastForward(31_000);
    expect((await automatic).every(r => r.ok())).toBe(true);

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
    for (const [label, title] of [['Заявки в друзья', 'Заявки в друзья'], ['Мои приглашения', 'Мои приглашения'], ['Мой профиль', 'Мой профиль'], ['О сервисе', 'О сервисе'], ['Главная', 'Главная']]) {
        await page.getByRole('button', { name: 'Открыть меню', exact: true }).click();
        await page.locator('.MuiDrawer-paper').getByRole('link', { name: label, exact: true }).click();
        await expect(heading(page, title)).toBeVisible();
    }
});

test('local illustrations and persistent avatar across pages and theme', async ({ page, request }) => {
    const user = await makeUser(request);
    await page.goto('/login');
    await loadedImage(page.locator('img[src*="auth"]'));
    const favicon = page.locator('link[rel="icon"]');
    const href = await favicon.getAttribute('href');
    expect(href).toBeTruthy();
    expect((await request.get(href!)).ok()).toBe(true);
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
    await loadedImage(page.getByTestId('profile-artwork'));
    await expect(profileAvatar).toHaveAttribute('src', src!);
    await page.getByRole('button', { name: 'Тёмная тема', exact: true }).click();
    await expect(page.getByRole('button', { name: 'Светлая тема', exact: true })).toBeVisible();
    await page.reload();
    await expect(heading(page, 'Мой профиль')).toBeVisible();
    await loadedImage(headerAvatar);
    await loadedImage(page.getByTestId('profile-artwork'));
    await expect(headerAvatar).toHaveAttribute('src', src!);
    await expect(profileAvatar).toHaveAttribute('src', src!);
    await page.goto('/referrals');
    await loadedImage(page.locator('img[src*="referral"]'));
    await loadedImage(page.locator('img[src*="search-empty"]'));
    await page.goto('/friends'); await loadedImage(page.locator('img[src*="search-empty"]'));
    await page.goto('/requests');
    const incomingEmpty = page.getByRole('heading', { name: 'Нет входящих заявок', exact: true });
    await expect(incomingEmpty).toBeVisible();
    await loadedImage(incomingEmpty.locator('..').locator('img[src*="search-empty"]'));
    const outgoingTab = page.getByRole('tab', { name: /Исходящие/ });
    await outgoingTab.click();
    await expect(outgoingTab).toHaveAttribute('aria-selected', 'true');
    const outgoingEmpty = page.getByRole('heading', { name: 'Исходящих заявок нет', exact: true });
    await expect(outgoingEmpty).toBeVisible();
    await loadedImage(outgoingEmpty.locator('..').locator('img[src*="search-empty"]'));
    await page.getByRole('button', { name: 'Светлая тема', exact: true }).click();
    await page.goto('/referrals'); await loadedImage(page.locator('img[src*="referral"]'));
    await page.goto('/'); await loadedImage(page.getByTestId('welcome-banner').locator('img'));
});

// Test fixtures create isolated users through the same API as the browser.
async function sendApi(request: APIRequestContext, sender: string, recipient: string) {
    const result = await request.post('/api/friend-requests', { headers: { 'X-User-Id': sender }, data: { recipientId: recipient } });
    expect(result.status(), await result.text()).toBe(200);
    return (await result.json() as { id: string }).id;
}
async function decideApi(request: APIRequestContext, actor: string, id: string, decision: 'accept' | 'reject' | 'cancel') {
    const result = await request.post(`/api/friend-requests/${encodeURIComponent(id)}/${decision}`, { headers: { 'X-User-Id': actor } });
    expect(result.status(), await result.text()).toBe(200);
}
async function friendApi(request: APIRequestContext, a: string, b: string) {
    await decideApi(request, b, await sendApi(request, a, b), 'accept');
}
const searchField = (page: Page) => page.getByRole('textbox', { name: 'Поиск по логину или ID', exact: true });
async function searchFor(page: Page, term: string) { await searchField(page).fill(term); }
async function chooseStatus(page: Page, label: string) {
    // MUI Select includes the current selected value in its accessible name.
    // Match the field label and allow the selected value to change.
    const status = page.getByRole('combobox', { name: /^Статус(?:\s|$)/ });
    await status.click();
    await page.getByRole('option', { name: label, exact: true }).click();
    await expect(status).toHaveText(label);
}
async function removeFriend(page: Page, login: string) {
    await userRow(page, login).getByRole('button', { name: `Действия ${login}`, exact: true }).click();
    await page.getByRole('menuitem', { name: 'Удалить друга', exact: true }).click();
    await confirm(page, 'Удалить');
}

test('E2E-08 unknown referral code prevents registration', async ({ page, request }) => {
    const name = unique('bad_ref');
    // A random valid-format code, expected to be absent from the isolated test database.
    const invalid = randomUUID().replaceAll('-', '').slice(0, 8).toUpperCase();
    let registrationCalls = 0;
    page.on('request', r => { if (new URL(r.url()).pathname === '/api/users' && r.method() === 'POST') registrationCalls++; });
    await page.goto('/join?ref=' + invalid);
    const button = page.getByRole('button', { name: 'Зарегистрироваться', exact: true });
    await expect(page.getByText('Некорректный реферальный код.', { exact: true })).toBeVisible();
    await expect(button).toBeDisabled();
    await loginField(page).fill(name);
    const field = page.getByRole('textbox', { name: 'Реферальный код', exact: true });
    await field.fill('');
    await expect(button).toBeEnabled();
    await field.fill(invalid);
    await expect(button).toBeDisabled();
    await expect(page.getByText('Некорректный реферальный код.', { exact: true })).toBeVisible();
    expect(registrationCalls).toBe(0);
    expect((await request.post('/api/login', { data: { login: name } })).status()).toBe(404);
    // The server remains authoritative even when the UI is bypassed.
    expect((await request.post('/api/users', { data: { login: name, referralCode: invalid } })).status()).toBe(400);
});

test('E2E-09 validates login and referral format before sending', async ({ page }) => {
    await page.goto('/register');
    let registrationCalls = 0;
    page.on('request', r => { if (new URL(r.url()).pathname === '/api/users' && r.method() === 'POST') registrationCalls++; });
    await loginField(page).fill(' '.repeat(3));
    const button = page.getByRole('button', { name: 'Зарегистрироваться', exact: true });
    await button.click();
    await expect(page.getByText(/Укажите логин: от 1 до 255/)).toBeVisible();
    await loginField(page).fill('a'.repeat(256));
    await button.click();
    await expect(page.getByText(/Укажите логин: от 1 до 255/)).toBeVisible();
    await loginField(page).fill(unique('valid'));
    await page.getByRole('textbox', { name: 'Реферальный код', exact: true }).fill('bad');
    await expect(page.getByText('Некорректный реферальный код.', { exact: true })).toBeVisible();
    await expect(button).toBeDisabled();
    await page.goto('/join?ref=bad');
    await expect(page.getByText('Некорректный реферальный код.', { exact: true })).toBeVisible();
    await expect(button).toBeDisabled();
    expect(registrationCalls).toBe(0);
});

test('referral check fails closed, retries and checks edited codes', async ({ page, request }) => {
    const inviter = await makeUser(request);
    await page.route('**/api/referrals/validate?*', async route => {
        await route.fulfill({ status: 503, contentType: 'application/json', body: '{}' });
    });
    await page.goto('/join?ref=' + inviter.referralCode);
    const button = page.getByRole('button', { name: 'Зарегистрироваться', exact: true });
    await expect(page.getByText('Не удалось проверить реферальный код.', { exact: true })).toBeVisible();
    await expect(button).toBeDisabled();
    await page.unroute('**/api/referrals/validate?*');
    await page.getByRole('button', { name: 'Повторить проверку' }).click();
    await expect(page.getByText('Реферальный код действителен.', { exact: true })).toBeVisible();
    await expect(button).toBeEnabled();
    const field = page.getByRole('textbox', { name: 'Реферальный код', exact: true });
    await field.fill('ZZZZ9999');
    await expect(button).toBeDisabled();
    await expect(page.getByText('Некорректный реферальный код.', { exact: true })).toBeVisible();
    await field.fill(inviter.referralCode);
    await expect(button).toBeEnabled();
});

test('E2E-10 friendship deletion preserves referral history', async ({ page, request }) => {
    const inviter = await makeUser(request);
    const invitee = await makeUser(request, unique('invitee'), inviter.referralCode);
    await friendApi(request, inviter.id, invitee.id);
    await signIn(page, inviter.login);
    await page.goto('/friends');
    await removeFriend(page, invitee.login);
    await expect(page.getByText('У вас пока нет друзей', { exact: true })).toBeVisible();
    await page.goto('/referrals');
    await expect(userRow(page, invitee.login)).toBeVisible();
    await expect(page.getByText('Приглашённые пользователи остаются в этом списке, даже если вы удалите их из друзей.', { exact: true })).toBeVisible();
    await signOut(page);
    await signIn(page, invitee.login);
    await page.goto('/profile');
    await expect(page.getByText(inviter.login, { exact: true })).toBeVisible();
});

test('E2E-11 repeated and reciprocal requests are handled correctly', async ({ page, request }) => {
    const a = await makeUser(request), b = await makeUser(request);
    const first = await sendApi(request, a.id, b.id);
    // Preserve direct API contract coverage even though the UI now prevents these requests.
    const repeated = await request.post('/api/friend-requests', { headers: { 'X-User-Id': a.id }, data: { recipientId: b.id } });
    expect(repeated.status()).toBe(200);
    expect(await repeated.json()).toMatchObject({ id: first, status: 'pending' });
    const conflict = await request.post('/api/friend-requests', { headers: { 'X-User-Id': b.id }, data: { recipientId: a.id } });
    expect(conflict.status()).toBe(409);

    let posts = 0;
    page.on('request', r => { if (new URL(r.url()).pathname === '/api/friend-requests' && r.method() === 'POST') posts++; });
    await signIn(page, a.login);
    let dialog = await findFriend(page, b.login);
    await expect(dialog.getByRole('button', { name: 'Заявка отправлена', exact: true })).toBeDisabled();
    await expect(dialog.getByRole('button', { name: 'Отправить заявку', exact: true })).toHaveCount(0);
    await dialog.getByRole('button', { name: 'Закрыть', exact: true }).click();
    await page.goto('/requests?tab=outgoing');
    await expect(userRow(page, b.login)).toHaveCount(1);
    await signOut(page); await signIn(page, b.login);
    dialog = await findFriend(page, a.id);
    await expect(dialog.getByRole('button', { name: 'Есть входящая заявка', exact: true })).toBeDisabled();
    await expect(dialog.getByRole('button', { name: 'Отправить заявку', exact: true })).toHaveCount(0);
    await dialog.getByRole('button', { name: 'Закрыть', exact: true }).click();
    await page.goto('/requests');
    await expect(userRow(page, a.login)).toHaveCount(1);
    expect(posts).toBe(0);
});

async function findFriend(page: Page, term: string) {
    await page.goto('/friends');
    await page.getByRole('button', { name: 'Добавить друга', exact: true }).first().click();
    const dialog = page.getByRole('dialog');
    await dialog.getByRole('textbox', { name: 'Логин или ID', exact: true }).fill(term);
    await dialog.getByRole('button', { name: 'Найти', exact: true }).click();
    return dialog;
}

test('existing friends cannot receive another request; removal makes a new request available', async ({ page, request }) => {
    const actor = await makeUser(request), friend = await makeUser(request);
    await friendApi(request, actor.id, friend.id);
    await signIn(page, actor.login);
    let posts = 0;
    page.on('request', r => { if (new URL(r.url()).pathname === '/api/friend-requests' && r.method() === 'POST') posts++; });
    const dialog = await findFriend(page, friend.login);
    await expect(dialog.getByRole('button', { name: 'Уже в друзьях', exact: true })).toBeDisabled();
    await expect(dialog.getByRole('button', { name: 'Отправить заявку', exact: true })).toHaveCount(0);
    // Re-search by ID in the same dialog.
    await dialog.getByRole('textbox', { name: 'Логин или ID', exact: true }).fill(friend.id);
    await dialog.getByRole('button', { name: 'Найти', exact: true }).click();
    await expect(dialog.getByRole('button', { name: 'Уже в друзьях', exact: true })).toBeDisabled();
    expect(posts).toBe(0);
    await dialog.getByRole('button', { name: 'Закрыть', exact: true }).click();
    await removeFriend(page, friend.login);
    await expect(userRow(page, friend.login)).toHaveCount(0);
    const again = await findFriend(page, friend.id);
    await expect(again.getByRole('button', { name: 'Отправить заявку', exact: true })).toBeEnabled();
    await again.getByRole('button', { name: 'Отправить заявку', exact: true }).click();
    await expect(again.getByRole('button', { name: 'Заявка отправлена', exact: true })).toBeDisabled();
    expect(posts).toBe(1);
});

test('friend eligibility waits for all pages and fails closed until retry', async ({ page, request }) => {
    const actor = await makeUser(request), friend = await makeUser(request);
    await friendApi(request, actor.id, friend.id);
    await signIn(page, actor.login);
    await page.goto('/friends');
    const rows = Array.from({ length: 100 }, (_, i) => ({ id: `fixture-${i}`, login: `fixture-${i}` }));
    let fail = true;
    let secondPageCalls = 0;
    await page.route('**/api/me/friends?**', async route => {
        const params = new URL(route.request().url()).searchParams;
        if (params.get('size') !== '100') return route.continue();
        const index = Number(params.get('page'));
        if (index === 1) {
            secondPageCalls++;
            if (fail) return route.fulfill({ status: 503, json: { detail: 'Unavailable' } });
        }
        return route.fulfill({ status: 200, json: { items: index === 0 ? rows : [{ id: friend.id, login: friend.login }], total: 101, page: index, size: 100 } });
    });
    let posts = 0;
    page.on('request', r => { if (new URL(r.url()).pathname === '/api/friend-requests' && r.method() === 'POST') posts++; });
    await page.getByRole('button', { name: 'Добавить друга', exact: true }).first().click();
    const dialog = page.getByRole('dialog');
    await dialog.getByRole('textbox', { name: 'Логин или ID', exact: true }).fill(friend.login);
    await dialog.getByRole('button', { name: 'Найти', exact: true }).click();
    await expect(dialog.getByRole('button', { name: 'Не удалось проверить', exact: true })).toBeDisabled();
    await expect(dialog.getByRole('button', { name: 'Отправить заявку', exact: true })).toHaveCount(0);
    expect(secondPageCalls).toBeGreaterThan(0);
    fail = false;
    await dialog.getByRole('button', { name: 'Повторить', exact: true }).click();
    await expect(dialog.getByRole('button', { name: 'Уже в друзьях', exact: true })).toBeDisabled();
    expect(secondPageCalls).toBeGreaterThan(1);
    expect(posts).toBe(0);
});

test('E2E-12 outgoing filters cover all four statuses', async ({ page, request }) => {
    const actor = await makeUser(request);
    const labels = ['Ожидает решения', 'Принята', 'Отклонена', 'Отменена'];
    const decisions = [undefined, 'accept', 'reject', 'cancel'] as const;
    const targets = [];
    for (const decision of decisions) {
        const target = await makeUser(request); targets.push(target);
        const id = await sendApi(request, actor.id, target.id);
        if (decision) await decideApi(request, decision === 'cancel' ? actor.id : target.id, id, decision);
    }
    await signIn(page, actor.login); await page.goto('/requests?tab=outgoing');
    await expect(list(page).getByRole('row')).toHaveCount(5);
    for (let i = 0; i < labels.length; i++) {
        await chooseStatus(page, labels[i]);
        await expect(userRow(page, targets[i].login)).toContainText(labels[i]);
        await expect(list(page).getByRole('row')).toHaveCount(2);
    }
    await chooseStatus(page, 'Все заявки');
    await expect(list(page).getByRole('row')).toHaveCount(5);
});

test('E2E-13 dashboard and lists show consistent counts', async ({ page, request }) => {
    const actor = await makeUser(request);
    const a = await makeUser(request, unique('invited'), actor.referralCode);
    const b = await makeUser(request), c = await makeUser(request);
    await friendApi(request, actor.id, a.id);
    await sendApi(request, b.id, actor.id);
    await sendApi(request, actor.id, c.id);
    await signIn(page, actor.login);
    const main = page.getByRole('main');
    for (const label of ['Мои друзья', 'Входящие заявки', 'Исходящие заявки', 'Приглашённые']) {
        const metric = main.getByRole('link').filter({ has: page.getByText(label, { exact: true }) });
        await expect(metric.getByText('1', { exact: true })).toBeVisible();
    }
    await page.goto('/friends'); await expect(page.getByText('Всего друзей: 1', { exact: true })).toBeVisible();
    await page.goto('/requests'); await expect(page.getByRole('tab', { name: 'Входящие (1)' })).toBeVisible();
    await expect(page.getByRole('tab', { name: 'Исходящие (1)' })).toBeVisible();
    await page.goto('/referrals'); await expect(userRow(page, a.login)).toBeVisible();
    await expect(page.getByText('1–1 из 1', { exact: true })).toBeVisible();
});

test('E2E-14 friend search finds login and ID outside first page', async ({ page, request }) => {
    const actor = await makeUser(request);
    const friends = [];
    for (let i = 0; i < 21; i++) {
        const u = await makeUser(request); friends.push(u); await friendApi(request, actor.id, u.id);
    }
    await signIn(page, actor.login); await page.goto('/friends');
    await expect(page.getByText('1–20 из 21', { exact: true })).toBeVisible();
    // Pick the actual item missing from the first page, independent of the server's sort order.
    const firstPage = await list(page).innerText();
    const target = friends.find(u => !firstPage.includes(u.login))!;
    expect(target).toBeTruthy();
    await page.getByRole('button', { name: 'Следующая страница', exact: true }).click();
    await expect(userRow(page, target.login)).toBeVisible();
    let fullListRequests = 0;
    page.on('request', r => { const url = new URL(r.url()); if (url.pathname === '/api/me/friends' && url.searchParams.get('size') === '100') fullListRequests++; });
    await searchFor(page, ` ${target.login.toUpperCase()} `);
    await expect(userRow(page, target.login)).toBeVisible();
    await expect(page.getByText('1–1 из 1', { exact: true })).toBeVisible();
    await searchFor(page, unique('no_match'));
    await expect(page.getByText('Ничего не найдено', { exact: true })).toBeVisible();
    await searchFor(page, target.id);
    await expect(userRow(page, target.login)).toBeVisible();
    expect(fullListRequests).toBe(1);
});

test('E2E-15 referral search covers other pages and ignores case', async ({ page, request }) => {
    const actor = await makeUser(request);
    const users = [];
    for (let i = 0; i < 21; i++) users.push(await makeUser(request, unique('ref_search'), actor.referralCode));
    await signIn(page, actor.login); await page.goto('/referrals');
    await expect(page.getByText('1–20 из 21', { exact: true })).toBeVisible();
    const first = await list(page).innerText();
    const target = users.find(u => !first.includes(u.login))!;
    expect(target).toBeTruthy();
    await searchFor(page, target.login.toUpperCase());
    await expect(userRow(page, target.login)).toBeVisible();
    await expect(page.getByText('1–1 из 1', { exact: true })).toBeVisible();
});

test('E2E-16 request search respects direction and selected status', async ({ page, request }) => {
    const actor = await makeUser(request), a = await makeUser(request), b = await makeUser(request);
    await sendApi(request, a.id, actor.id);
    for (let i = 0; i < 10; i++) { const extra = await makeUser(request); await sendApi(request, extra.id, actor.id); }
    await decideApi(request, b.id, await sendApi(request, actor.id, b.id), 'reject');
    await signIn(page, actor.login); await page.goto('/requests');
    await expect(page.getByText('1–11 из 11', { exact: true })).toBeVisible();
    await page.getByRole('combobox').click(); await page.getByRole('option', { name: '10', exact: true }).click();
    await page.getByRole('button', { name: 'Следующая страница', exact: true }).click();
    await expect(page.getByText('11–11 из 11', { exact: true })).toBeVisible();
    await searchFor(page, a.login.toUpperCase()); await expect(userRow(page, a.login)).toBeVisible();
    await page.getByRole('tab', { name: /Исходящие/ }).click();
    await searchFor(page, b.login); await chooseStatus(page, 'Отклонена');
    await expect(userRow(page, b.login)).toContainText('Отклонена');
    await chooseStatus(page, 'Ожидает решения'); await expect(page.getByText('Ничего не найдено', { exact: true })).toBeVisible();
});

test('E2E-17 empty search and clearing restores normal list', async ({ page, request }) => {
    const actor = await makeUser(request), friend = await makeUser(request);
    await friendApi(request, actor.id, friend.id);
    await signIn(page, actor.login); await page.goto('/friends'); await expect(userRow(page, friend.login)).toBeVisible();
    await searchFor(page, unique('not_found')); await expect(page.getByText('Ничего не найдено', { exact: true })).toBeVisible();
    await loadedImage(page.locator('img[src*="search-empty"]'));
    await page.getByRole('button', { name: 'Очистить поиск', exact: true }).click();
    await expect(searchField(page)).toHaveValue(''); await expect(userRow(page, friend.login)).toBeVisible();
});

test('E2E-18 search cache updates after mutations', async ({ page, request }) => {
    const actor = await makeUser(request), a = await makeUser(request), b = await makeUser(request);
    await friendApi(request, actor.id, a.id); await sendApi(request, b.id, actor.id);
    await signIn(page, actor.login); await page.goto('/friends');
    const friendsLoaded = page.waitForResponse(r => new URL(r.url()).pathname === '/api/me/friends' && new URL(r.url()).searchParams.get('size') === '100' && r.ok());
    await searchFor(page, a.login); await friendsLoaded; await expect(userRow(page, a.login)).toBeVisible();
    await removeFriend(page, a.login); await expect(page.getByText('Ничего не найдено', { exact: true })).toBeVisible();
    await page.goto('/requests');
    const incomingLoaded = page.waitForResponse(r => new URL(r.url()).pathname === '/api/me/friend-requests/incoming' && new URL(r.url()).searchParams.get('size') === '100' && r.ok());
    await searchFor(page, b.login); await incomingLoaded;
    await userRow(page, b.login).getByRole('button', { name: 'Принять', exact: true }).click();
    await expect(page.getByText('Ничего не найдено', { exact: true })).toBeVisible();
    await page.goto('/friends'); await searchFor(page, b.login); await expect(userRow(page, b.login)).toBeVisible();
});

test('E2E-19 data and search cache are isolated by account', async ({ page, request }) => {
    const a = await makeUser(request), b = await makeUser(request), friend = await makeUser(request);
    await friendApi(request, a.id, friend.id);
    await signIn(page, a.login); await page.goto('/friends'); await searchFor(page, friend.login);
    await expect(userRow(page, friend.login)).toBeVisible();
    await signOut(page); await signIn(page, b.login); await page.goto('/friends');
    await expect(page.getByText('У вас пока нет друзей', { exact: true })).toBeVisible();
    await searchFor(page, friend.login); await expect(page.getByText('Ничего не найдено', { exact: true })).toBeVisible();
    await signOut(page); await signIn(page, a.login); await page.goto('/friends'); await expect(userRow(page, friend.login)).toBeVisible();
});

test('E2E-20 protected routes redirect guests to login', async ({ page }) => {
    for (const route of ['/', '/friends', '/requests', '/referrals', '/profile']) {
        await page.goto(route); await expect(page).toHaveURL(/\/login$/);
        await expect(heading(page, 'Вход в ConnectHub')).toBeVisible();
    }
    await page.goto('/about'); await expect(heading(page, 'О сервисе')).toBeVisible();
});

test('E2E-21 API failure is visible and retry recovers', async ({ page, request }) => {
    const actor = await makeUser(request), friend = await makeUser(request);
    await friendApi(request, actor.id, friend.id);
    await signIn(page, actor.login);
    const pattern = '**/api/me/friends?**';
    const fail = async (route: import('@playwright/test').Route) => route.fulfill({ status: 503, contentType: 'application/json', body: JSON.stringify({ detail: 'private internal details' }) });
    await page.route(pattern, fail);
    await page.goto('/friends');
    await expect(page.getByText('Сервис временно недоступен. Попробуйте ещё раз.', { exact: true })).toBeVisible();
    await expect(page.getByText('private internal details')).toHaveCount(0);
    await page.unroute(pattern, fail);
    await page.getByRole('button', { name: 'Повторить', exact: true }).click();
    await expect(userRow(page, friend.login)).toBeVisible();
});

test('E2E-22 copy referral code, link and user ID', async ({ page, request, context }) => {
    const user = await makeUser(request);
    await context.grantPermissions(['clipboard-read', 'clipboard-write']);
    await signIn(page, user.login); await page.goto('/referrals');
    await page.getByRole('button', { name: 'Копировать код', exact: true }).click();
    await expect.poll(() => page.evaluate(() => navigator.clipboard.readText())).toBe(user.referralCode);
    const link = await page.getByRole('textbox', { name: 'Персональная ссылка', exact: true }).inputValue();
    await page.getByRole('button', { name: 'Копировать ссылку', exact: true }).click();
    await expect.poll(() => page.evaluate(() => navigator.clipboard.readText())).toBe(link);
    await page.goto('/profile'); await page.getByRole('button', { name: 'Копировать ID', exact: true }).click();
    await expect.poll(() => page.evaluate(() => navigator.clipboard.readText())).toBe(user.id);
});
