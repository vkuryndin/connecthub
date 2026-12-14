import { test, expect } from '@playwright/test';
import { createUser, noPageOverflow, openScreen, screens, seedLists, signIn, waitForScreenData } from './quality-fixtures';

test('browser/device compatibility: navigation, search, status filter and theme', async ({ page, request }) => {
    test.setTimeout(120_000);
    const user = await createUser(request); const { friend } = await seedLists(request, user);
    await signIn(page, user.login);
    for (const [path, title] of screens) {
        await openScreen(page, path, title); await waitForScreenData(page, path); await noPageOverflow(page);
    }
    await openScreen(page, '/friends', 'Мои друзья');
    await page.getByRole('textbox', { name: 'Поиск по логину или ID' }).fill(friend.id);
    await expect(page.getByRole('table', { name: 'Список' }).getByText(friend.login, { exact: true })).toBeVisible();
    await openScreen(page, '/requests?tab=outgoing', 'Заявки в друзья');
    const status = page.getByRole('combobox', { name: /^Статус(?:\s|$)/ });
    await status.click(); await page.getByRole('option', { name: 'Ожидает решения', exact: true }).click();
    await expect(status).toHaveText('Ожидает решения');
    await status.click(); await page.getByRole('option', { name: 'Все заявки', exact: true }).click();
    await expect(status).toHaveText('Все заявки');
    await page.getByRole('button', { name: 'Тёмная тема' }).click();
    await expect(page.getByRole('button', { name: 'Светлая тема' })).toBeVisible();
    await noPageOverflow(page);
});
