package org.connecthub.common.exception;

/** Ожидаемая ошибка бизнес-операции. Сообщение попадёт в JSON-ответ клиенту. */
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
