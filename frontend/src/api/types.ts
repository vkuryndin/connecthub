export interface User {
    id: string;
    login: string;
}
export interface UserSearchResult extends User {
    relationship: 'friend' | 'incoming' | 'outgoing' | 'available';
}
export interface Profile extends User {
    inviterId?: string | null;
    inviterLogin?: string | null;
}
export interface Registered {
    id: string;
    referralCode: string;
    inviterId?: string | null;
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
