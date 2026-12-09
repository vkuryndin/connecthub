package org.connecthub.user.http;

import io.javalin.http.Context;

/** Возвращает ID текущего пользователя для защищённых маршрутов. В тесте можно подставить {@code ctx -> "U1"}. */
@FunctionalInterface
public interface CurrentUser {
    String requireId(Context ctx);
}
