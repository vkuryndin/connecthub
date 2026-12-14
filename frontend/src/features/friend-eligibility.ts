import { api } from '../api/endpoints';
import type { Incoming, Outgoing, User } from '../api/types';
import { fetchWholeList } from '../search-list';

export type Relationships = {
    friends: readonly User[];
    incoming: readonly Incoming[];
    outgoing: readonly Outgoing[];
};

export type FriendEligibility = 'self' | 'friend' | 'outgoing' | 'incoming' | 'available';

export const friendButtonLabels: Record<FriendEligibility, string> = {
    self: 'Нельзя добавить себя',
    friend: 'Уже в друзьях',
    outgoing: 'Заявка отправлена',
    incoming: 'Есть входящая заявка',
    available: 'Отправить заявку',
};

export function friendEligibility(actorId: string, targetId: string, relationships: Relationships): FriendEligibility {
    if (actorId === targetId) return 'self';
    if (relationships.friends.some(user => user.id === targetId)) return 'friend';
    if (relationships.outgoing.some(request => request.recipientId === targetId && request.status === 'pending')) return 'outgoing';
    if (relationships.incoming.some(request => request.senderId === targetId && request.status === 'pending')) return 'incoming';
    return 'available';
}

export async function loadRelationships(id: string, signal: AbortSignal): Promise<Relationships> {
    // The API is paginated; a user may be present on any page of any list.
    // Only pending requests prevent a new request. Accepted history alone does not imply friendship.
    const [friends, incoming, outgoing] = await Promise.all([
        fetchWholeList((page, size, signal) => api.friends(id, page, size, signal), signal),
        fetchWholeList((page, size, signal) => api.incoming(id, page, size, signal), signal),
        fetchWholeList((page, size, signal) => api.outgoing(id, page, size, 'pending', signal), signal),
    ]);
    return { friends: friends.items, incoming: incoming.items, outgoing: outgoing.items };
}
