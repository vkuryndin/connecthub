import { afterEach, describe, expect, it, vi } from 'vitest';
import { loginCandidates } from '../src/api/login-candidates';
import { ApiError } from '../src/api/client';

const byId = { id: 'U1', login: 'user1' };
const byLogin = { id: 'U2', login: 'U1' };
const response = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status });
function mockLookup(login: () => Response, me: () => Response) {
    const fetch = vi.fn(async (url: string, options: RequestInit) => {
        if (url === '/api/login') {
            expect(options.method).toBe('POST');
            expect(new Headers(options.headers).has('X-User-Id')).toBe(false);
            return login();
        }
        expect(url).toBe('/api/me');
        expect(new Headers(options.headers).get('X-User-Id')).toBeTruthy();
        return me();
    });
    vi.stubGlobal('fetch', fetch);
    return fetch;
}
afterEach(() => vi.unstubAllGlobals());
describe('login or ID using existing endpoints', () => {
    it('finds an exact login without creating a session for a missing ID', async () => {
        const fetch = mockLookup(() => response(byId), () => response({}, 401));
        expect(await loginCandidates('user1')).toEqual([byId]);
        expect(JSON.parse(String(fetch.mock.calls[0][1].body))).toEqual({ login: 'user1' });
    });
    it('finds an ID through the existing profile endpoint', async () => {
        const fetch = mockLookup(() => response({}, 404), () => response(byId));
        expect(await loginCandidates('U1')).toEqual([byId]);
        expect(new Headers(fetch.mock.calls[1][1].headers).get('X-User-Id')).toBe('U1');
    });
    it('returns both distinct accounts on an ID/login collision', async () => {
        mockLookup(() => response(byLogin), () => response(byId));
        expect(await loginCandidates('U1')).toEqual([byLogin, byId]);
    });
    it('deduplicates matches for the same account', async () => {
        const same = { id: 'U1', login: 'U1' };
        mockLookup(() => response(same), () => response(same));
        expect(await loginCandidates('U1')).toEqual([same]);
    });
    it('returns no matches for an unknown login or ID', async () => {
        mockLookup(() => response({}, 404), () => response({}, 401));
        expect(await loginCandidates('unknown')).toEqual([]);
    });
    it.each(['Анна', ' user1 ', 'x'.repeat(129)])('keeps exact login %s and skips an incompatible ID header', async value => {
        const user = { id: 'U1', login: value };
        const fetch = mockLookup(() => response(user), () => { throw new Error('Unexpected ID lookup'); });
        expect(await loginCandidates(value)).toEqual([user]);
        expect(fetch).toHaveBeenCalledTimes(1);
        expect(JSON.parse(String(fetch.mock.calls[0][1].body))).toEqual({ login: value });
    });
    it('does not select an account when the other lookup fails with a service error', async () => {
        mockLookup(() => response(byLogin), () => response({}, 503));
        await expect(loginCandidates('U1')).rejects.toMatchObject({ status: 503 });
    });
    it('does not interpret a login service failure as a missing login', async () => {
        mockLookup(() => response({}, 500), () => response(byId));
        await expect(loginCandidates('U1')).rejects.toBeInstanceOf(ApiError);
    });
});
