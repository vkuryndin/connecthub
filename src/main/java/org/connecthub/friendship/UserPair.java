package org.connecthub.friendship;

/** Canonical ordering of generated ASCII user identifiers (PostgreSQL COLLATE "C"). */
public record UserPair(String low, String high) {
    public static UserPair of(String first, String second) {
        return first.compareTo(second) < 0 ? new UserPair(first, second) : new UserPair(second, first);
    }
}
