package org.connecthub.user.http;

import io.javalin.http.Context;
import org.connecthub.config.OpenApiConfig;
import org.connecthub.config.RequestValidator;
import org.connecthub.user.Accounts;
import org.connecthub.user.dto.RegistrationRequest;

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
        // Регистрация открыта: наличие X-User-Id не требуется.
        var request = validator.readBody(ctx, RegistrationRequest.class);
        var result = accounts.register(request);
        // Успешный ответ формируется после завершения сервисной операции.
        ctx.status(200).json(result);
    }

    /** Описание готовой операции из общего контракта API. */
    public static Map<String, Map<String, Object>> openApiPaths() {
        return OpenApiConfig.contractOperations(Map.of("/api/users", "post"));
    }
}
