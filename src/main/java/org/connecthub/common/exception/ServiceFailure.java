package org.connecthub.common.exception;

/** Expected business error. Only its public message is included in the JSON response. */
public final class ServiceFailure extends RuntimeException {
    public enum Reason {
        INVALID_INPUT, FORBIDDEN, NOT_FOUND, CONFLICT
    }

    private final Reason reason;

    public ServiceFailure(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
