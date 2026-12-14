package org.connecthub.user.http;

import io.javalin.http.Context;
import io.javalin.http.UnauthorizedResponse;
import org.connecthub.user.UserLookup;
import org.connecthub.common.IdentifierRules;

import java.util.Objects;

/** Читает ID из заголовка X-User-Id и проверяет через UserLookup, есть ли такой пользователь. */
public final class HeaderCurrentUser implements CurrentUser {
    private final UserLookup users;

    public HeaderCurrentUser(UserLookup users) {
        this.users = Objects.requireNonNull(users);
    }

    @Override
    public String requireId(Context ctx) {
        // Заголовок имитирует личность пользователя в учебном прототипе, но не аутентифицирует его.
        String userId = ctx.header("X-User-Id");
        if (!IdentifierRules.valid(userId) || !users.exists(userId)) {
            throw new UnauthorizedResponse("Передайте ID зарегистрированного пользователя в заголовке X-User-Id.");
        }
        // Права на конкретную заявку или дружескую связь проверяет бизнес-сервис.
        return userId;
    }
}
