package org.connecthub.user.http;

import io.javalin.http.Context;
import org.connecthub.config.RequestValidator;
import org.connecthub.user.Accounts;

import java.util.Map;
import java.util.Objects;

public final class UserHandler {
    private final Accounts accounts;
    private final RequestValidator validator;

    public UserHandler(Accounts accounts, RequestValidator validator) {
        this.accounts = Objects.requireNonNull(accounts);
        this.validator = Objects.requireNonNull(validator);
    }

    // POST /api/users
    public void register(Context ctx) {
        throw new UnsupportedOperationException("UserHandler.register");
    }

    /** Верните описания OpenAPI для тех операций, которые готовы к подключению. */
    public static Map<String, Map<String, Object>> openApiPaths() {
        return Map.of();
    }
}
