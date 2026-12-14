import { describe, expect, it } from 'vitest';
import { AVATAR_COUNT, avatarIndex } from '../src/avatar-index';

describe('stable user avatars', () => {
    it('uses the same slot for an opaque ID on every call', () => {
        for (const id of ['u-123', 'long-id-with-hyphens', 'пользователь-1', '😀']) {
            expect(avatarIndex(id)).toBe(avatarIndex(id));
            expect(avatarIndex(id)).toBeGreaterThanOrEqual(0);
            expect(avatarIndex(id)).toBeLessThan(AVATAR_COUNT);
        }
    });
    it('uses all 32 slots across a thousand demo IDs', () => {
        const slots = new Set(Array.from({ length: 1000 }, (_, i) => avatarIndex(`demo-${i}`)));
        expect(slots.size).toBe(AVATAR_COUNT);
    });
});
