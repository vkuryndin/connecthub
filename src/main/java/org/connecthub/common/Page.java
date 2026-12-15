package org.connecthub.common;

import java.util.List;

/** Bounded result, with the total number of matching rows. */
public record Page<T>(List<T> items, long total, int page, int size) {
    public Page { items = List.copyOf(items); }
}
