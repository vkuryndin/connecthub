export const AVATAR_COUNT = 32;

/** Stable, unsigned hash of the opaque user ID; no server-side profile changes. */
export function avatarIndex(id: string): number {
    let hash = 2166136261;
    for (let i = 0; i < id.length; i++) {
        hash = Math.imul(hash ^ id.charCodeAt(i), 16777619);
    }
    hash ^= hash >>> 16;
    return (hash >>> 0) % AVATAR_COUNT;
}
