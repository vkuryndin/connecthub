import { afterEach, describe, expect, it, vi } from 'vitest';
import { api, request } from '../src/api';
import { isHealth, isInfo } from '../src/api/diagnostics';
import { fetchWholeList, ListChangedError } from '../src/search-list';
import type { User } from '../src/api';

afterEach(() => { vi.unstubAllGlobals(); vi.useRealTimers(); });
const json = (value: unknown) => new Response(JSON.stringify(value), { status: 200 });
const actor = { id: 'U1', login: 'alice' };

describe('validated HTTP responses', () => {
    it.each([null, {}, { id: 'U1', login: 42 }])('rejects malformed user %j', async value => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue(json(value)));
        await expect(api.me('U1')).rejects.toMatchObject({ status: 502 });
    });
    it.each([{ items: null, total: 1, page: 0, size: 20 }, { items: [actor], total: 1, page: 1, size: 20 },
        { items: [{ id: 'U1' }], total: 1, page: 0, size: 20 }, { items: [], total: -1, page: 0, size: 20 }])('rejects malformed pagination %j', async value => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue(json(value)));
        await expect(api.friends('U1', 0, 20)).rejects.toMatchObject({ status: 502 });
    });
    it('accepts valid pagination and nullable optional inviter fields', async () => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValueOnce(json({ ...actor, inviterId: null, inviterLogin: null }))
            .mockResolvedValueOnce(json({ items: [actor], total: 1, page: 0, size: 20 })));
        await expect(api.me('U1')).resolves.toMatchObject(actor);
        await expect(api.friends('U1', 0, 20)).resolves.toMatchObject({ items: [actor], total: 1 });
    });
    it('rejects an unknown outgoing status', async () => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue(json({ items: [{ id: 'R1', recipientId: 'U2', recipientLogin: 'bob', status: 'unknown' }], total: 1, page: 0, size: 20 })));
        await expect(api.outgoing('U1', 0, 20)).rejects.toMatchObject({ status: 502 });
    });
    it('reports non-JSON success as a protocol error', async () => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('<html></html>', { status: 200 })));
        await expect(api.me('U1')).rejects.toMatchObject({ status: 502 });
    });
    it('accepts restricted health and rejects invalid extended diagnostics', () => {
        expect(isHealth({ status: 'UP' })).toBe(true);
        expect(isHealth({ status: 'DOWN' })).toBe(true);
        expect(isHealth({ status: 'UP', components: {} })).toBe(false);
        expect(isHealth({ status: 'UP', components: { runtimeInfo: { details: { version: '0.5.0', runtime: { ipAddresses: 7 }, database: { status: 'UP' } } } } })).toBe(false);
        expect(isInfo({ build: { version: '0.5.0' }, runtime: { uptimeMs: 0 } })).toBe(true);
        expect(isInfo({ build: null })).toBe(false);
    });
});

describe('cancellation without modern AbortSignal helpers', () => {
    function pendingFetch() {
        return vi.fn((_url: string, options: RequestInit) => new Promise<Response>((_resolve, reject) => {
            options.signal?.addEventListener('abort', () => reject(new DOMException('Aborted', 'AbortError')), { once: true });
        }));
    }
    it('forwards caller cancellation', async () => {
        const fetcher = pendingFetch(); vi.stubGlobal('fetch', fetcher);
        const c = new AbortController(); const pending = request('/api/me', 'U1', { signal: c.signal });
        const rejection = expect(pending).rejects.toMatchObject({ name: 'AbortError' });
        c.abort(); await rejection;
    });
    it('does not issue an already cancelled request', async () => {
        const fetcher = pendingFetch(); vi.stubGlobal('fetch', fetcher);
        const c = new AbortController(); c.abort();
        await expect(request('/api/me', 'U1', { signal: c.signal })).rejects.toMatchObject({ name: 'AbortError' });
        expect(fetcher).not.toHaveBeenCalled();
    });
    it('times out an unresponsive server and clears timers', async () => {
        vi.useFakeTimers(); vi.stubGlobal('fetch', pendingFetch());
        const pending = request('/api/me', 'U1');
        const rejection = expect(pending).rejects.toMatchObject({ status: 504 });
        await vi.advanceTimersByTimeAsync(15_000); await rejection;
        expect(vi.getTimerCount()).toBe(0);
    });
});

describe('search over mutable offset pages', () => {
    const rows: User[] = Array.from({ length: 205 }, (_, i) => ({ id: `U${i}`, login: `u${i}` }));
    const pageOf = (data: User[], page: number, size: number) => ({ items: data.slice(page * size, (page + 1) * size), total: data.length, page, size });
    it('restarts when the total changes between pages', async () => {
        let calls = 0; const changed = rows.slice(1);
        const data = await fetchWholeList(async (page, size) => pageOf(++calls === 1 ? rows : changed, page, size), new AbortController().signal);
        expect(data.items).toEqual(changed); expect(calls).toBe(5);
    });
    it('detects duplicate records even when total does not change', async () => {
        let calls = 0; const shifted = [rows[0], ...rows.slice(0, -1)];
        const result = await fetchWholeList(async (page, size) => pageOf(++calls === 2 ? shifted : rows, page, size), new AbortController().signal);
        expect(result.items).toEqual(rows); expect(calls).toBe(5);
    });
    it('reports persistent inconsistency instead of returning partial results', async () => {
        const fetcher = vi.fn(async (page: number, size: number) => pageOf(page === 0 ? rows : rows.slice(1), page, size));
        await expect(fetchWholeList(fetcher, new AbortController().signal)).rejects.toBeInstanceOf(ListChangedError);
        expect(fetcher).toHaveBeenCalledTimes(4);
    });
});
