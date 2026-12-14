import { useQuery } from '@tanstack/react-query';
import { api, keys, type Incoming, type Outgoing, type User } from '../api';
import { useSession } from '../context';
export function useActorId() {
    const { actor } = useSession();
    if (!actor)
        throw new Error('No active session');
    return actor;
}
export function useReferralCode(id: string) { return useQuery({ queryKey: keys.code(id), queryFn: ({ signal }) => api.code(id, signal) }); }
export function useProfile(id: string) { return useQuery({ queryKey: keys.me(id), queryFn: ({ signal }) => api.me(id, signal) }); }
export function useCounts(id: string) { const friends = useQuery({ queryKey: keys.friends(id, 0, 1), queryFn: ({ signal }) => api.friends(id, 0, 1, signal) }); const incoming = useQuery({ queryKey: keys.incoming(id, 0, 5), queryFn: ({ signal }) => api.incoming(id, 0, 5, signal) }); const outgoing = useQuery({ queryKey: keys.outgoing(id, 0, 1, 'pending'), queryFn: ({ signal }) => api.outgoing(id, 0, 1, 'pending', signal) }); const referrals = useQuery({ queryKey: keys.referrals(id, 0, 1), queryFn: ({ signal }) => api.referrals(id, 0, 1, signal) }); return { friends, incoming, outgoing, referrals }; }
export const asUser = (user: User) => user;
export const incomingUser = (r: Incoming): User => ({ id: r.senderId, login: r.senderLogin });
export const outgoingUser = (r: Outgoing): User => ({ id: r.recipientId, login: r.recipientLogin });
