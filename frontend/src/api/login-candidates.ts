import { api } from './endpoints';
import { ApiError } from './client';
import type { User } from './types';
import { validId } from '../utils/format';

export async function loginCandidates(value: string): Promise<User[]> {
    // X-User-Id is an HTTP header; avoid changing the entered value or sending Unicode logins as headers.
    const canBeId = validId(value) && /^[\x20-\x7e]+$/.test(value) && value.trim() === value;
    const [byLogin, byId] = await Promise.all([
        api.login(value).catch(error => {
            if (error instanceof ApiError && error.status === 404) return null;
            throw error;
        }),
        canBeId ? api.me(value).catch(error => {
            if (error instanceof ApiError && (error.status === 401 || error.status === 404)) return null;
            throw error;
        }) : Promise.resolve(null),
    ]);
    const candidates: User[] = [];
    if (byLogin) candidates.push(byLogin);
    if (byId && byId.id !== byLogin?.id) candidates.push(byId);
    return candidates;
}
