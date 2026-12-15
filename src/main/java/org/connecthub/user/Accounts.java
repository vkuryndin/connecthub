package org.connecthub.user;

import org.connecthub.user.dto.LoginRequest;
import org.connecthub.user.dto.UserSummary;
import org.connecthub.user.dto.UserSearchResult;
import org.connecthub.user.dto.RegistrationRequest;
import org.connecthub.user.dto.RegisteredUser;

/** Регистрация проверяет логин и код приглашения и сохраняет пользователя в одной транзакции. */
public interface Accounts extends UserLookup {
    RegisteredUser register(RegistrationRequest request);
    UserSummary login(LoginRequest request);
    boolean referralCodeExists(String code);

    org.connecthub.user.dto.UserProfile profile(String actorId);
    java.util.List<UserSearchResult> search(String actorId, String query, boolean includeRelationship);
}
