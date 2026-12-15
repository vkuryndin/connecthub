import { afterEach, describe, expect, it, vi } from 'vitest';
import { api } from '../src/api/endpoints';
import { friendButtonLabels } from '../src/features/friend-eligibility';

afterEach(() => vi.unstubAllGlobals());

describe('add friend eligibility', () => {
    it.each([
        ['available', 'Отправить заявку'],
        ['friend', 'Уже в друзьях'],
        ['outgoing', 'Заявка отправлена'],
        ['incoming', 'Есть входящая заявка'],
    ])('uses the %s status returned by the exact search', async (relationship, label) => {
        const match = { id: 'U2', login: 'user2', relationship };
        const fetch = vi.fn().mockResolvedValue(Response.json([match]));
        vi.stubGlobal('fetch', fetch);
        const [user] = await api.search('U1', 'user2');
        expect(friendButtonLabels[user.relationship]).toBe(label);
        expect(fetch).toHaveBeenCalledTimes(1);
        expect(fetch.mock.calls[0][0]).toBe('/api/users/search?q=user2&includeRelationship=true');
        expect(fetch.mock.calls[0][1].headers.get('X-User-Id')).toBe('U1');
    });

    it.each([undefined, null, 'accepted', 'pending', 'unknown'])('rejects a missing or invalid relationship (%s)', async relationship => {
        const user = { id: 'U2', login: 'user2', relationship };
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue(Response.json([user])));
        await expect(api.search('U1', 'user2')).rejects.toMatchObject({ status: 502 });
    });
});
