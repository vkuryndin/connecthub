import { afterEach, describe, expect, it, vi } from 'vitest';
import { api, ApiError, keys, pageUrl, referralLink, request, uptimeText, validId, validLogin, validReferral } from '../src/api';
afterEach(() => vi.unstubAllGlobals());
describe('API client', () => {
    it('uses relative URLs, zero-based pagination and status filter', () => { expect(pageUrl('/api/me/friend-requests/outgoing', 0, 20, 'pending')).toBe('/api/me/friend-requests/outgoing?page=0&size=20&status=pending'); });
    it('adds the current actor, handles JSON and omits unnecessary body headers', async () => { const fetch = vi.fn().mockResolvedValue(new Response('{"id":"U1","login":"user1"}', { status: 200 })); vi.stubGlobal('fetch', fetch); expect(await api.me('U1')).toEqual({ id: 'U1', login: 'user1' }); const [url, opts] = fetch.mock.calls[0]; expect(url).toBe('/api/me'); expect(opts.headers.get('X-User-Id')).toBe('U1'); expect(opts.headers.has('Content-Type')).toBe(false); });
    it('logs in by exact login without an actor header', async () => { const fetch = vi.fn().mockResolvedValue(new Response('{"id":"U1","login":"Анна"}', { status: 200 })); vi.stubGlobal('fetch', fetch); expect(await api.login('Анна')).toEqual({ id: 'U1', login: 'Анна' }); const [url, opts] = fetch.mock.calls[0]; expect(url).toBe('/api/login'); expect(opts.method).toBe('POST'); expect(opts.headers.has('X-User-Id')).toBe(false); expect(opts.headers.get('Content-Type')).toBe('application/json'); expect(JSON.parse(opts.body)).toEqual({ login: 'Анна' }); });
    it('reports an unknown login in Russian', async () => { vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('{"detail":"User not found"}', { status: 404 }))); await expect(api.login('missing')).rejects.toMatchObject({ status: 404, message: 'Пользователь не найден. Проверьте логин.' }); });
    it('registration does not send an actor or a blank referral code', async () => { const fetch = vi.fn().mockResolvedValue(new Response('{"id":"U8","referralCode":"ABCD1234"}', { status: 200 })); vi.stubGlobal('fetch', fetch); await api.register('alice'); const opts = fetch.mock.calls[0][1]; expect(opts.headers.has('X-User-Id')).toBe(false); expect(opts.headers.get('Content-Type')).toBe('application/json'); expect(JSON.parse(opts.body)).toEqual({ login: 'alice' }); });
    it('checks referral existence without registering or sending an actor', async () => {
        const fetch = vi.fn().mockResolvedValueOnce(new Response('{"valid":true}')).mockResolvedValueOnce(new Response('{"valid":false}'));
        vi.stubGlobal('fetch', fetch);
        await expect(api.validateReferral('DEMO0001')).resolves.toEqual({ valid: true });
        await expect(api.validateReferral('ZZZZ9999')).resolves.toEqual({ valid: false });
        const [url, options] = fetch.mock.calls[0];
        expect(url).toBe('/api/referrals/validate?code=DEMO0001');
        expect(options.method ?? 'GET').toBe('GET');
        expect(options.headers.has('X-User-Id')).toBe(false);
        expect(options.body).toBeUndefined();
    });
    it('rejects malformed referral-check responses and server failures', async () => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValueOnce(new Response('{"valid":"true"}')).mockResolvedValueOnce(new Response('{}', { status: 503 })));
        await expect(api.validateReferral('DEMO0001')).rejects.toMatchObject({ status: 502 });
        await expect(api.validateReferral('DEMO0001')).rejects.toMatchObject({ status: 503 });
    });
    it('does not parse a 204 response as JSON', async () => { vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(null, { status: 204 }))); await expect(api.remove('U1', 'U2')).resolves.toBeUndefined(); });
    it('maps 409 registration errors', async () => { vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('{"detail":"Login is already registered"}', { status: 409 }))); await expect(api.register('alice')).rejects.toMatchObject({ status: 409, message: 'Учётная запись с таким логином уже существует.' }); });
    it.each(['Unknown referral code', 'Invalid referral code format'])('uses the same public referral error for %s', async detail => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify({ detail }), { status: 400 })));
        await expect(api.register('alice', 'BADCODE1')).rejects.toMatchObject({ status: 400, message: 'Некорректный реферальный код.' });
    });
    it('does not expose backend internal error details', async () => { vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('{"detail":"private SQL"}', { status: 500 }))); await expect(request('/api/me', 'U1')).rejects.toMatchObject({ status: 500, message: 'Сервис временно недоступен. Попробуйте ещё раз.' }); });
    it('distinguishes a valid health DOWN response from a proxy failure', async () => { vi.stubGlobal('fetch', vi.fn().mockResolvedValueOnce(new Response('{"status":"DOWN"}', { status: 503 })).mockResolvedValueOnce(new Response('<html lang="en">502</html>', { status: 502 }))); await expect(request('/actuator/health/environment', undefined, {}, true)).resolves.toEqual({ status: 'DOWN' }); await expect(request('/actuator/health/environment', undefined, {}, true)).rejects.toBeInstanceOf(ApiError); });
    it('encodes exact search and path parameters', async () => { const fetch = vi.fn().mockImplementation(async () => new Response('[]')); vi.stubGlobal('fetch', fetch); await api.search('U1', 'a+b & c'); expect(fetch.mock.calls[0][0]).toBe('/api/users/search?q=a%2Bb+%26+c&includeRelationship=true'); await api.decide('U1', 'R/1', 'accept'); expect(fetch.mock.calls[1][0]).toBe('/api/friend-requests/R%2F1/accept'); });
    it('isolates cached data by actor and separates outgoing filters', () => { expect(keys.friends('U1', 0, 20)).not.toEqual(keys.friends('U2', 0, 20)); expect(keys.outgoing('U1', 0, 20, 'pending')).not.toEqual(keys.outgoing('U1', 0, 20)); expect(keys.user('U1')).toEqual(keys.friends('U1', 0, 20).slice(0, 2)); });
});
describe('validation and display', () => {
    it('validates login including Unicode and controls', () => { expect(validLogin('Владимир')).toBe(true); expect(validLogin('   ')).toBe(false); expect(validLogin('a\u0000b')).toBe(false); expect(validLogin('x'.repeat(256))).toBe(false); });
    it('validates opaque IDs and referral codes', () => { expect(validId('U1')).toBe(true); expect(validId('x'.repeat(129))).toBe(false); expect(validReferral('DEMO0001')).toBe(true); expect(validReferral('demo0001')).toBe(false); });
    it('creates a link with the external port', () => expect(referralLink('DEMO0001', 'http://example.test:8082')).toBe('http://example.test:8082/join?ref=DEMO0001'));
    it('formats uptime across day boundaries', () => expect(uptimeText(93661000)).toBe('1 д. 2 ч. 1 мин. 1 сек.'));
});
