package org.connecthub.user;

/** Проверка существования пользователя по ID для защищённых HTTP-маршрутов. */
@FunctionalInterface
public interface UserLookup {
    /** Возвращает {@code true}, если пользователь с таким ID зарегистрирован. */
    boolean exists(String userId);
}
