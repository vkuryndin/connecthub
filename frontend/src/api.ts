export interface User {
    id: string;
    login: string;
}
export interface Profile extends User {
    inviterId?: string;
    inviterLogin?: string;
}
export interface Registered {
    id: string;
    referralCode: string;
    inviterId?: string;
}
export type Status = 'pending' | 'accepted' | 'rejected' | 'cancelled';
export interface Incoming {
    id: string;
    senderId: string;
    senderLogin: string;
    status: 'pending';
}
export interface Outgoing {
    id: string;
    recipientId: string;
    recipientLogin: string;
    status: Status;
}
export interface Page<T> {
    items: T[];
    total: number;
    page: number;
    size: number;
}
export const statusLabels: Record<Status, string> = { pending: 'Ожидает решения', accepted: 'Принята', rejected: 'Отклонена', cancelled: 'Отменена' };
export class ApiError extends Error {
    constructor(public status: number, message: string, public requestId?: string) { super(message); this.name = 'ApiError'; }
}
export function errorText(error: unknown): string {
    if (error instanceof ApiError)
        return error.message;
    return 'Не удалось связаться с сервисом. Попробуйте ещё раз.';
}
function httpMessage(status: number, detail?: string) {
    if (status === 401)
        return 'Пользователь не найден или не указан. Войдите снова.';
    if (status === 503 || status >= 500)
        return 'Сервис временно недоступен. Попробуйте ещё раз.';
    const known: Record<string, string> = { 'User not found': 'Пользователь не найден. Проверьте логин.', 'Login is already registered': 'Этот логин уже занят.', 'Unknown referral code': 'Реферальный код не найден.', 'Invalid page or size (1\u2013100)': 'Некорректные параметры страницы.', 'Invalid request status': 'Некорректный статус заявки.' };
    if (detail && known[detail])
        return known[detail];
    if (detail && status >= 400 && status < 500)
        return detail;
    return ({ 400: 'Проверьте введённые данные.', 403: 'Операция недоступна.', 404: 'Запись не найдена.', 409: 'Операция конфликтует с текущим состоянием.' } as Record<number, string>)[status] || `Ошибка HTTP ${status}`;
}
export async function request<T>(path: string, actor?: string, options: RequestInit = {}, allowDown = false): Promise<T> {
    const headers = new Headers(options.headers);
    headers.set('Accept', 'application/json');
    if (actor)
        headers.set('X-User-Id', actor);
    if (options.body != null)
        headers.set('Content-Type', 'application/json');
    const response = await fetch(path, { ...options, headers, cache: 'no-store', signal: options.signal ? AbortSignal.any([options.signal, AbortSignal.timeout(15000)]) : AbortSignal.timeout(15000) });
    if (response.status === 204)
        return undefined as T;
    let payload: unknown;
    try {
        payload = await response.json();
    }
    catch {
        throw new ApiError(response.status, httpMessage(response.status), response.headers.get('X-Request-Id') || undefined);
    }
    const detail = payload && typeof payload === 'object' && 'detail' in payload ? String(payload.detail) : undefined;
    if (!response.ok && !(allowDown && response.status === 503 && payload && typeof payload === 'object' && 'status' in payload && payload.status === 'DOWN')) {
        throw new ApiError(response.status, httpMessage(response.status, detail), response.headers.get('X-Request-Id') || undefined);
    }
    return payload as T;
}
export function pageUrl(path: string, page: number, size: number, status?: Status) {
    const p = new URLSearchParams({ page: String(page), size: String(size) });
    if (status)
        p.set('status', status);
    return `${path}?${p}`;
}
export const api = {
    login: (login: string) => request<User>('/api/login', undefined, { method: 'POST', body: JSON.stringify({ login }) }),
    me: (id: string, signal?: AbortSignal) => request<Profile>('/api/me', id, { signal }),
    register: (login: string, referralCode?: string) => request<Registered>('/api/users', undefined, { method: 'POST', body: JSON.stringify({ login, ...(referralCode ? { referralCode } : {}) }) }),
    code: (id: string, signal?: AbortSignal) => request<{
        referralCode: string;
    }>('/api/me/referral-code', id, { signal }),
    friends: (id: string, page: number, size: number, signal?: AbortSignal) => request<Page<User>>(pageUrl('/api/me/friends', page, size), id, { signal }),
    incoming: (id: string, page: number, size: number, signal?: AbortSignal) => request<Page<Incoming>>(pageUrl('/api/me/friend-requests/incoming', page, size), id, { signal }),
    outgoing: (id: string, page: number, size: number, status?: Status, signal?: AbortSignal) => request<Page<Outgoing>>(pageUrl('/api/me/friend-requests/outgoing', page, size, status), id, { signal }),
    referrals: (id: string, page: number, size: number, signal?: AbortSignal) => request<Page<User>>(pageUrl('/api/me/referrals', page, size), id, { signal }),
    search: (id: string, q: string, signal?: AbortSignal) => request<User[]>('/api/users/search?' + new URLSearchParams({ q }), id, { signal }),
    send: (id: string, recipientId: string) => request<{
        id: string;
        status: Status;
    }>('/api/friend-requests', id, { method: 'POST', body: JSON.stringify({ recipientId }) }),
    decide: (id: string, requestId: string, decision: 'accept' | 'reject' | 'cancel') => request(`/api/friend-requests/${encodeURIComponent(requestId)}/${decision}`, id, { method: 'POST' }),
    remove: (id: string, friendId: string) => request<void>(`/api/me/friends/${encodeURIComponent(friendId)}`, id, { method: 'DELETE' }),
};
export const keys = {
    user: (id: string) => ['user', id] as const,
    me: (id: string) => ['user', id, 'me'] as const,
    code: (id: string) => ['user', id, 'code'] as const,
    friends: (id: string, page: number, size: number) => ['user', id, 'friends', page, size] as const,
    incoming: (id: string, page: number, size: number) => ['user', id, 'incoming', page, size] as const,
    outgoing: (id: string, page: number, size: number, status?: Status) => ['user', id, 'outgoing', page, size, status ?? 'all'] as const,
    referrals: (id: string, page: number, size: number) => ['user', id, 'referrals', page, size] as const,
    search: (id: string, q: string) => ['user', id, 'search', q] as const,
};
export function referralLink(code: string, origin = window.location.origin) { return new URL('/join?' + new URLSearchParams({ ref: code }), origin).href; }
export function validLogin(login: string) { return /\S/u.test(login) && [...login].length <= 255 && !/[\p{Cc}\p{Cs}]/u.test(login); }
export function validId(id: string) { return /\S/u.test(id) && [...id].length <= 128 && !/[\p{Cc}\p{Cs}]/u.test(id); }
export function validReferral(code: string) { return /^[A-Z0-9]{8}$/.test(code); }
export function uptimeText(ms: number) { const sec = Math.max(0, Math.floor(ms / 1000)); return `${Math.floor(sec / 86400)} д. ${Math.floor(sec % 86400 / 3600)} ч. ${Math.floor(sec % 3600 / 60)} мин. ${sec % 60} сек.`; }
export async function copyText(text: string) {
    if (window.isSecureContext && navigator.clipboard) {
        try {
            await navigator.clipboard.writeText(text);
            return;
        }
        catch { /* try legacy fallback */ }
    }
    const el = document.createElement('textarea');
    el.value = text;
    el.style.position = 'fixed';
    el.style.opacity = '0';
    document.body.appendChild(el);
    el.select();
    try {
        if (!document.execCommand('copy'))
            throw new Error('Copy failed');
    }
    finally {
        el.remove();
    }
}
