import type { Status } from './types';
export const keys = {
    user: (id: string) => ['user', id] as const,
    me: (id: string) => ['user', id, 'me'] as const,
    code: (id: string) => ['user', id, 'code'] as const,
    friends: (id: string, page: number, size: number) => ['user', id, 'friends', page, size] as const,
    incoming: (id: string, page: number, size: number) => ['user', id, 'incoming', page, size] as const,
    outgoing: (id: string, page: number, size: number, status?: Status) => ['user', id, 'outgoing', page, size, status ?? 'all'] as const,
    referrals: (id: string, page: number, size: number) => ['user', id, 'referrals', page, size] as const,
    search: (id: string, q: string) => ['user', id, 'friends', 'search', q] as const,
};
