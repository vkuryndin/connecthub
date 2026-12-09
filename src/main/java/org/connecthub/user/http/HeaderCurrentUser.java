package org.connecthub.user.http;

import io.javalin.http.Context;
import org.connecthub.user.UserLookup;

import java.util.Objects;

/** Читает ID из заголовка X-User-Id и проверяет через UserLookup, есть ли такой пользователь. */
public final class HeaderCurrentUser implements CurrentUser {
    private final UserLookup users;

    public HeaderCurrentUser(UserLookup users) {
        this.users = Objects.requireNonNull(users);
    }

    @Override
    public String requireId(Context ctx) {
        throw new UnsupportedOperationException("HeaderCurrentUser.requireId");
    }
}
