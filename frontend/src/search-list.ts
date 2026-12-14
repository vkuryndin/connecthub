import type { Page, User } from './api';

export const SEARCH_DELAY = 300;
export const SEARCH_PAGE_SIZE = 100;
export type FetchPage<T> = (page: number, size: number, signal: AbortSignal) => Promise<Page<T>>;
export const normalizeSearch = (value: string) => value.trim().normalize('NFC').toLowerCase();

export function debounceSearch(value: string, apply: (value: string) => void) {
    const timer = setTimeout(() => apply(normalizeSearch(value)), SEARCH_DELAY);
    return () => clearTimeout(timer);
}

// One cache entry per actor, list and status; independent of search term and display page.
export const fullListKey = (id: string, kind: string, status?: string) =>
    ['user', id, kind, 'search-all', status ?? 'all'] as const;

export async function fetchWholeList<T>(fetchPage: FetchPage<T>, signal: AbortSignal): Promise<Page<T>> {
    const items: T[] = [];
    for (let page = 0; ; page++) {
        signal.throwIfAborted();
        const result = await fetchPage(page, SEARCH_PAGE_SIZE, signal);
        signal.throwIfAborted();
        items.push(...result.items);
        if (items.length >= result.total || result.items.length < SEARCH_PAGE_SIZE) {
            return { items, total: items.length, page: 0, size: SEARCH_PAGE_SIZE };
        }
    }
}

export function filterList<T>(items: readonly T[], term: string, user: (row: T) => User): T[] {
    const normalized = normalizeSearch(term);
    return items.filter(row => {
        const { id, login } = user(row);
        return normalizeSearch(login).includes(normalized) || normalizeSearch(id).includes(normalized);
    });
}

export function searchPage<T>(data: Page<T>, term: string, page: number, size: number, user: (row: T) => User): Page<T> & { sourceTotal: number } {
    const found = filterList(data.items, term, user);
    const current = Math.min(page, Math.max(0, Math.ceil(found.length / size) - 1));
    return { items: found.slice(current * size, (current + 1) * size), total: found.length, page: current, size, sourceTotal: data.total };
}
