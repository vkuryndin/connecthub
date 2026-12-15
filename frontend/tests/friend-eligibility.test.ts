import { afterEach, describe, expect, it, vi } from 'vitest';
import { api } from '../src/api/endpoints';
import type { Incoming, Outgoing, Page, User } from '../src/api/types';
import { friendEligibility, loadRelationships, type Relationships } from '../src/features/friend-eligibility';

const actor = 'actor';
const target = 'target';
const empty: Relationships = { friends: [], incoming: [], outgoing: [] };
const outgoing = (status: Outgoing['status'], recipientId = target): Outgoing => ({ id: 'r1', recipientId, recipientLogin: 'target-login', status });
const incoming = (senderId = target): Incoming => ({ id: 'r2', senderId, senderLogin: 'target-login', status: 'pending' });
function pageOf<T>(rows: T[], page: number, size: number): Page<T> {
    return { items: rows.slice(page * size, (page + 1) * size), total: rows.length, page, size };
}
afterEach(() => vi.restoreAllMocks());

describe('add friend eligibility', () => {
    it('allows a new request when there is no relationship', () => {
        expect(friendEligibility(actor, target, empty)).toBe('available');
    });
    it('blocks an existing friend and compares exact IDs, not logins', () => {
        expect(friendEligibility(actor, target, { ...empty, friends: [{ id: target, login: 'different-login' }] })).toBe('friend');
        expect(friendEligibility(actor, target, { ...empty, friends: [{ id: 'other', login: target }] })).toBe('available');
    });
    it('blocks a pending outgoing or incoming request', () => {
        expect(friendEligibility(actor, target, { ...empty, outgoing: [outgoing('pending')] })).toBe('outgoing');
        expect(friendEligibility(actor, target, { ...empty, incoming: [incoming()] })).toBe('incoming');
    });
    it.each(['accepted', 'rejected', 'cancelled'] as const)('allows a new request after %s history when no friendship remains', status => {
        expect(friendEligibility(actor, target, { ...empty, outgoing: [outgoing(status)] })).toBe('available');
    });
    it('ignores unrelated requests and blocks self', () => {
        expect(friendEligibility(actor, target, { ...empty, incoming: [incoming('other')], outgoing: [outgoing('pending', 'other')] })).toBe('available');
        expect(friendEligibility(actor, actor, empty)).toBe('self');
    });
    it('checks all pages of each list and fetches only pending outgoing requests', async () => {
        const friends: User[] = Array.from({ length: 101 }, (_, i) => ({ id: `f${i}`, login: `friend${i}` }));
        const inRows: Incoming[] = Array.from({ length: 101 }, (_, i) => ({ ...incoming(`i${i}`), id: `in${i}` }));
        const outRows: Outgoing[] = Array.from({ length: 101 }, (_, i) => ({ ...outgoing('pending', `o${i}`), id: `out${i}` }));
        const signal = new AbortController().signal;
        const f = vi.spyOn(api, 'friends').mockImplementation(async (_id, page, size) => pageOf(friends, page, size));
        const a = vi.spyOn(api, 'incoming').mockImplementation(async (_id, page, size) => pageOf(inRows, page, size));
        const b = vi.spyOn(api, 'outgoing').mockImplementation(async (_id, page, size) => pageOf(outRows, page, size));
        const data = await loadRelationships(actor, signal);
        expect(friendEligibility(actor, 'f100', data)).toBe('friend');
        expect(friendEligibility(actor, 'i100', data)).toBe('incoming');
        expect(friendEligibility(actor, 'o100', data)).toBe('outgoing');
        expect(f.mock.calls).toEqual([[actor, 0, 100, signal], [actor, 1, 100, signal]]);
        expect(a.mock.calls).toEqual([[actor, 0, 100, signal], [actor, 1, 100, signal]]);
        expect(b.mock.calls).toEqual([[actor, 0, 100, 'pending', signal], [actor, 1, 100, 'pending', signal]]);
    });
    it('does not return partial relationship data if any list fails', async () => {
        vi.spyOn(api, 'friends').mockImplementation(async (_id, page, size) => pageOf([], page, size));
        vi.spyOn(api, 'incoming').mockRejectedValue(new Error('unavailable'));
        vi.spyOn(api, 'outgoing').mockImplementation(async (_id, page, size) => pageOf([], page, size));
        await expect(loadRelationships(actor, new AbortController().signal)).rejects.toThrow('unavailable');
    });
});
