package org.connecthub.user.http;

import io.javalin.http.Context;
import org.connecthub.config.OpenApiConfig;
import org.connecthub.config.RequestValidator;
import org.connecthub.user.Accounts;
import org.connecthub.user.dto.RegistrationRequest;
import org.connecthub.user.dto.LoginRequest;

import java.util.Map;
import java.util.Objects;

public final class UserHandler {
    private final Accounts accounts;
    private final RequestValidator validator;
    private final CurrentUser currentUser;

    public UserHandler(Accounts accounts, RequestValidator validator) {
        this(accounts, validator, new HeaderCurrentUser(accounts));
    }

    public UserHandler(Accounts accounts, RequestValidator validator, CurrentUser currentUser) {
        this.accounts = Objects.requireNonNull(accounts);
        this.validator = Objects.requireNonNull(validator);
        this.currentUser = Objects.requireNonNull(currentUser);
    }

    // POST /api/users
    public void register(Context ctx) {
        // Регистрация открыта: наличие X-User-Id не требуется.
        var request = validator.readBody(ctx, RegistrationRequest.class);
        var result = accounts.register(request);
        // Успешный ответ формируется после завершения сервисной операции.
        ctx.status(200).json(result);
    }

    // POST /api/login — открытая операция учебной идентификации.
    public void login(Context ctx) {
        var request = validator.readBody(ctx, LoginRequest.class);
        ctx.json(accounts.login(request));
    }

    // GET /api/referrals/validate — открытая проверка перед регистрацией.
    public void validateReferral(Context ctx) {
        ctx.header("Cache-Control", "no-store");
        ctx.json(Map.of("valid", accounts.referralCodeExists(ctx.queryParam("code"))));
    }

    /** Описание готовой операции из общего контракта API. */
    public static Map<String, Map<String, Object>> openApiPaths() {
        return OpenApiConfig.contractOperations(Map.of("/api/users", "post", "/api/login", "post", "/api/me", "get", "/api/users/search", "get", "/api/referrals/validate", "get"));
    }

    public void profile(Context ctx) {
        String id = HeaderCurrentUser.requireHeader(ctx);
        try {
            ctx.json(accounts.profile(id));
        } catch (org.connecthub.common.exception.ServiceFailure failure) {
            if (failure.reason() == org.connecthub.common.exception.ServiceFailure.Reason.NOT_FOUND) {
                throw HeaderCurrentUser.unauthorized();
            }
            throw failure;
        }
    }

    public void search(Context ctx) {
        String actorId = currentUser.requireId(ctx);
        String include = ctx.queryParam("includeRelationship");
        if (include != null && !include.equals("true") && !include.equals("false")) {
            throw new io.javalin.http.BadRequestResponse("Укажите true или false для includeRelationship.");
        }
        ctx.json(accounts.search(actorId, ctx.queryParam("q"), "true".equals(include)));
    }
}
