package org.connecthub.user;

import org.connecthub.user.dto.RegistrationRequest;
import org.connecthub.user.dto.RegisteredUser;

/** Регистрация проверяет логин и код приглашения и сохраняет пользователя в одной транзакции. */
public interface Accounts extends UserLookup {
    RegisteredUser register(RegistrationRequest request);
}
