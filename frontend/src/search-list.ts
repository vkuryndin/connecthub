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
export const fullListKey = (id: string, kind: string, status?: string) => ['user', id, kind, 'search-all', status ?? 'all'] as const;
// Offset pagination cannot provide a snapshot. Detect observable inconsistencies,
// retry once, and never return a partial or known-inconsistent search result.
export const MAX_SEARCH_PAGES = 1000;
export const MAX_SEARCH_MS = 60000;
import { ApiError } from './api/client';
export class ListChangedError extends ApiError {
    constructor() { super(409, 'Список изменился во время поиска. Повторите поиск.'); this.name = 'ListChangedError'; }
}
function checkAbort(signal: AbortSignal) {
    if (signal.aborted)
        throw signal.reason ?? new DOMException('Aborted', 'AbortError');
}
export async function fetchWholeList<T extends {
    id: string;
}>(fetchPage: FetchPage<T>, signal: AbortSignal): Promise<Page<T>> {
    const started = Date.now();
    for (let attempt = 0; attempt < 2; attempt++) {
        const items: T[] = [];
        const seen = new Set<string>();
        let total: number | undefined;
        let inconsistent = false;
        for (let page = 0; page < MAX_SEARCH_PAGES; page++) {
            checkAbort(signal);
            if (Date.now() - started > MAX_SEARCH_MS)
                throw new ApiError(504, 'Загрузка списка заняла слишком много времени. Повторите поиск.');
            const result = await fetchPage(page, SEARCH_PAGE_SIZE, signal);
            checkAbort(signal);
            total ??= result.total;
            const expectedLength = Math.min(SEARCH_PAGE_SIZE, Math.max(0, total - page * SEARCH_PAGE_SIZE));
            if (result.total !== total || result.page !== page || result.size !== SEARCH_PAGE_SIZE || result.items.length !== expectedLength) {
                inconsistent = true;
                break;
            }
            for (const item of result.items) {
                if (seen.has(item.id)) {
                    inconsistent = true;
                    break;
                }
                seen.add(item.id);
                items.push(item);
            }
            if (inconsistent)
                break;
            if (items.length === total)
                return { items, total, page: 0, size: SEARCH_PAGE_SIZE };
        }
        if (!inconsistent)
            throw new ApiError(400, 'Список слишком большой для поиска в браузере.');
    }
    throw new ListChangedError();
}
export function filterList<T>(items: readonly T[], term: string, user: (row: T) => User): T[] {
    const normalized = normalizeSearch(term);
    return items.filter(row => {
        const { id, login } = user(row);
        return normalizeSearch(login).includes(normalized) || normalizeSearch(id).includes(normalized);
    });
}
export function searchPage<T>(data: Page<T>, term: string, page: number, size: number, user: (row: T) => User): Page<T> & {
    sourceTotal: number;
} {
    const found = filterList(data.items, term, user);
    const current = Math.min(page, Math.max(0, Math.ceil(found.length / size) - 1));
    return { items: found.slice(current * size, (current + 1) * size), total: found.length, page: current, size, sourceTotal: data.total };
}
