import { afterEach, describe, expect, it, vi } from 'vitest';
import { QueryClient } from '@tanstack/react-query';
import { debounceSearch, fetchWholeList, filterList, fullListKey, normalizeSearch, searchPage, SEARCH_DELAY } from '../src/search-list';
import type { Page, User } from '../src/api';

const rows: User[] = Array.from({ length: 205 }, (_, i) => ({ id: `U${i + 1}`, login: `user_${i + 1}` }));
const pageOf = (page: number, size: number): Page<User> => ({ items: rows.slice(page * size, (page + 1) * size), total: rows.length, page, size });
afterEach(() => vi.useRealTimers());

describe('list search', () => {
    it('normalizes whitespace, Unicode and case, matches login and opaque ID', () => {
        expect(normalizeSearch('  ЙО  ')).toBe('йо');
        expect(filterList([{ id: 'X-123', login: 'Владимир' }], ' ЛАД ', x => x)).toHaveLength(1);
        expect(filterList(rows, 'u205', x => x)).toEqual([rows[204]]);
        expect(filterList(rows, 'missing', x => x)).toEqual([]);
    });
    it('searches beyond the first API page and requests at most 100 rows per call', async () => {
        const fetchPage = vi.fn(async (page: number, size: number, _signal: AbortSignal) => pageOf(page, size));
        const signal = new AbortController().signal;
        const data = await fetchWholeList(fetchPage, signal);
        expect(data.items).toEqual(rows);
        expect(fetchPage.mock.calls.map(([page, size]) => [page, size])).toEqual([[0, 100], [1, 100], [2, 100]]);
        expect(searchPage(data, 'USER_205', 0, 20, x => x).items).toEqual([rows[204]]);
    });
    it('stops at the last page and handles an empty list', async () => {
        const fetchPage = vi.fn(async () => ({ items: [], total: 0, page: 0, size: 100 }));
        expect((await fetchWholeList(fetchPage, new AbortController().signal)).total).toBe(0);
        expect(fetchPage).toHaveBeenCalledTimes(1);
    });
    it('paginates matched items and clamps an invalid page after a mutation', () => {
        const data = { items: rows, total: rows.length, page: 0, size: 100 };
        const result = searchPage(data, 'user_', 1, 20, x => x);
        expect(result.items).toEqual(rows.slice(20, 40));
        expect(result.total).toBe(205);
        expect(searchPage(data, 'u205', 8, 20, x => x)).toMatchObject({ page: 0, total: 1, sourceTotal: 205 });
    });
    it('debounces consecutive edits and cancels an obsolete callback', () => {
        vi.useFakeTimers();
        const apply = vi.fn();
        const cancel = debounceSearch('a', apply);
        vi.advanceTimersByTime(100);
        cancel();
        debounceSearch('  AB ', apply);
        vi.advanceTimersByTime(SEARCH_DELAY - 1);
        expect(apply).not.toHaveBeenCalled();
        vi.advanceTimersByTime(1);
        expect(apply).toHaveBeenCalledExactlyOnceWith('ab');
    });
    it('passes the abort signal and stops fetching obsolete pages', async () => {
        const controller = new AbortController();
        const fetchPage = vi.fn(async (_page: number, _size: number, signal: AbortSignal) => {
            expect(signal).toBe(controller.signal);
            controller.abort();
            return pageOf(0, 100);
        });
        await expect(fetchWholeList(fetchPage, controller.signal)).rejects.toMatchObject({ name: 'AbortError' });
        expect(fetchPage).toHaveBeenCalledTimes(1);
    });
    it('reuses cached full lists across terms and invalidates them after changes', async () => {
        const client = new QueryClient({ defaultOptions: { queries: { retry: false, staleTime: 60_000 } } });
        const key = fullListKey('A', 'friends');
        const fetcher = vi.fn(async () => pageOf(0, 100));
        try {
            const first = await client.fetchQuery({ queryKey: key, queryFn: fetcher });
            const second = await client.fetchQuery({ queryKey: key, queryFn: fetcher });
            expect(searchPage(first, 'user_1', 0, 20, x => x).total).toBeGreaterThan(0);
            expect(searchPage(second, 'user_2', 0, 20, x => x).total).toBeGreaterThan(0);
            expect(fetcher).toHaveBeenCalledTimes(1);
            await client.invalidateQueries({ queryKey: ['user', 'A', 'friends'] });
            await client.fetchQuery({ queryKey: key, queryFn: fetcher });
            expect(fetcher).toHaveBeenCalledTimes(2);
        } finally { client.clear(); }
    });
    it('isolates full list caches by account, list and status', () => {
        const client = new QueryClient();
        try {
            client.setQueryData(fullListKey('A', 'outgoing', 'pending'), [rows[0]]);
            expect(client.getQueryData(fullListKey('B', 'outgoing', 'pending'))).toBeUndefined();
            expect(client.getQueryData(fullListKey('A', 'outgoing', 'accepted'))).toBeUndefined();
            expect(client.getQueryData(fullListKey('A', 'incoming'))).toBeUndefined();
            client.clear();
            expect(client.getQueryData(fullListKey('A', 'outgoing', 'pending'))).toBeUndefined();
        } finally { client.clear(); }
    });
});
