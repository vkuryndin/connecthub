package org.connecthub.common;

import org.connecthub.common.exception.ServiceFailure;

public record PageRequest(int page, int size) {
    public PageRequest {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw invalid();
        }
    }
    public int offset() { return page * size; }
    public static PageRequest parse(String page, String size) {
        if (page == null && size == null) return null;
        try {
            if ((page != null && !page.matches("[0-9]+")) || (size != null && !size.matches("[0-9]+"))) throw invalid();
            return new PageRequest(page == null ? 0 : Integer.parseInt(page), size == null ? 20 : Integer.parseInt(size));
        } catch (NumberFormatException ex) { throw invalid(); }
    }
    private static ServiceFailure invalid() {
        return new ServiceFailure(ServiceFailure.Reason.INVALID_INPUT, "Invalid page or size (1–100)");
    }
    public <T> Page<T> result(java.util.List<T> items, long total) { return new Page<>(items, total, page, size); }
}
