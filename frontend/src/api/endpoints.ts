import { request } from './client';
import type { User, Profile, Registered, Page, Incoming, Outgoing, Status, UserSearchResult } from './types';
import { isObject, isUser, isProfile, isRegistered, isCode, isIncoming, isOutgoing, isSent, isSearchResults, pageValidator } from './validation';
export function pageUrl(path: string, page: number, size: number, status?: Status) {
    const p = new URLSearchParams({ page: String(page), size: String(size) });
    if (status)
        p.set('status', status);
    return `${path}?${p}`;
}
export const api = {
    login: (login: string) => request<User>('/api/login', undefined, { method: 'POST', body: JSON.stringify({ login }) }, false, isUser),
    me: (id: string, signal?: AbortSignal) => request<Profile>('/api/me', id, { signal }, false, isProfile),
    register: (login: string, referralCode?: string) => request<Registered>('/api/users', undefined, { method: 'POST', body: JSON.stringify({ login, ...(referralCode ? { referralCode } : {}) }) }, false, isRegistered),
    validateReferral: (code: string, signal?: AbortSignal) => request<{ valid: boolean }>(
        '/api/referrals/validate?' + new URLSearchParams({ code }), undefined, { signal }, false,
        (value): value is { valid: boolean } => isObject(value) && typeof value.valid === 'boolean'),
    code: (id: string, signal?: AbortSignal) => request<{
        referralCode: string;
    }>('/api/me/referral-code', id, { signal }, false, isCode),
    friends: (id: string, page: number, size: number, signal?: AbortSignal) => request<Page<User>>(pageUrl('/api/me/friends', page, size), id, { signal }, false, pageValidator(isUser, page, size)),
    incoming: (id: string, page: number, size: number, signal?: AbortSignal) => request<Page<Incoming>>(pageUrl('/api/me/friend-requests/incoming', page, size), id, { signal }, false, pageValidator(isIncoming, page, size)),
    outgoing: (id: string, page: number, size: number, status?: Status, signal?: AbortSignal) => request<Page<Outgoing>>(pageUrl('/api/me/friend-requests/outgoing', page, size, status), id, { signal }, false, pageValidator(isOutgoing, page, size)),
    referrals: (id: string, page: number, size: number, signal?: AbortSignal) => request<Page<User>>(pageUrl('/api/me/referrals', page, size), id, { signal }, false, pageValidator(isUser, page, size)),
    search: (id: string, q: string, signal?: AbortSignal) => request<UserSearchResult[]>(
        '/api/users/search?' + new URLSearchParams({ q, includeRelationship: 'true' }), id, { signal }, false, isSearchResults),
    send: (id: string, recipientId: string) => request<{
        id: string;
        status: Status;
    }>('/api/friend-requests', id, { method: 'POST', body: JSON.stringify({ recipientId }) }, false, isSent),
    decide: (id: string, requestId: string, decision: 'accept' | 'reject' | 'cancel') => request(`/api/friend-requests/${encodeURIComponent(requestId)}/${decision}`, id, { method: 'POST' }),
    remove: (id: string, friendId: string) => request<void>(`/api/me/friends/${encodeURIComponent(friendId)}`, id, { method: 'DELETE' }),
};
