import type { Incoming, Outgoing, Page, Profile, Registered, Status, User, UserSearchResult } from './types';
export const isObject = (value: unknown): value is Record<string, unknown> => typeof value === 'object' && value !== null && !Array.isArray(value);
export const isString = (value: unknown): value is string => typeof value === 'string';
export const isNonEmptyString = (value: unknown): value is string => isString(value) && /\S/u.test(value);
export const isFiniteNumber = (value: unknown): value is number => typeof value === 'number' && Number.isFinite(value);
export const isNonNegativeInteger = (value: unknown): value is number => isFiniteNumber(value) && Number.isSafeInteger(value) && value >= 0;
const optionalString = (value: unknown) => value == null || isString(value);
const hasCode = (v: Record<string, unknown>) => isString(v.referralCode) && /^[A-Z0-9]{8}$/.test(v.referralCode);
export const isStatus = (v: unknown): v is Status => v === 'pending' || v === 'accepted' || v === 'rejected' || v === 'cancelled';
export const isUser = (v: unknown): v is User => isObject(v) && isNonEmptyString(v.id) && isNonEmptyString(v.login);
export const isProfile = (v: unknown): v is Profile => isObject(v) && optionalString(v.inviterId) && optionalString(v.inviterLogin) && isUser(v);
export const isRegistered = (v: unknown): v is Registered => isObject(v) && isNonEmptyString(v.id) && hasCode(v) && optionalString(v.inviterId);
export const isCode = (v: unknown): v is {
    referralCode: string;
} => isObject(v) && hasCode(v);
export const isIncoming = (v: unknown): v is Incoming => isObject(v) && isNonEmptyString(v.id) && isNonEmptyString(v.senderId) && isNonEmptyString(v.senderLogin) && v.status === 'pending';
export const isOutgoing = (v: unknown): v is Outgoing => isObject(v) && isNonEmptyString(v.id) && isNonEmptyString(v.recipientId) && isNonEmptyString(v.recipientLogin) && isStatus(v.status);
export const isSent = (v: unknown): v is {
    id: string;
    status: Status;
} => isObject(v) && isNonEmptyString(v.id) && isStatus(v.status);
export const isSearchResults = (v: unknown): v is UserSearchResult[] =>
    Array.isArray(v) && v.length <= 2 && v.every(item => isUser(item) && 'relationship' in item &&
        (item.relationship === 'friend' || item.relationship === 'incoming' ||
         item.relationship === 'outgoing' || item.relationship === 'available'));
export function pageValidator<T>(item: (v: unknown) => v is T, page: number, size: number) {
    return (v: unknown): v is Page<T> => isObject(v) && Array.isArray(v.items) && v.items.every(item)
        && isNonNegativeInteger(v.total) && v.page === page && v.size === size && v.items.length <= size;
}
