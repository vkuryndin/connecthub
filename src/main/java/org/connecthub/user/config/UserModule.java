package org.connecthub.user.config;

import io.javalin.config.JavalinConfig;
import org.connecthub.common.TransactionManager;
import org.connecthub.config.ApplicationModule;
import org.connecthub.config.RequestValidator;
import org.connecthub.user.http.UserHandler;
import org.connecthub.user.persistence.UserEntity;

import java.util.List;
import java.util.Map;

/** Регистрация пользователей и подключение сущности для таблицы users. */
public final class UserModule implements ApplicationModule {
    private final UserComponents users;

    public UserModule(UserComponents users) { this.users = users; }

    @Override
    public List<Class<?>> entities() {
        return List.of(UserEntity.class);
    }

    @Override
    public void registerRoutes(JavalinConfig config, TransactionManager transactions, RequestValidator validator) {
        var handler = new UserHandler(users.accounts(transactions), validator, users.currentUser(transactions));
        config.routes.post("/api/users", handler::register);
        config.routes.post("/api/login", handler::login);
        config.routes.get("/api/me", handler::profile);
        config.routes.get("/api/users/search", handler::search);
        config.routes.get("/api/referrals/validate", handler::validateReferral);
    }

    @Override
    public Map<String, Map<String, Object>> openApiPaths() {
        return UserHandler.openApiPaths();
    }
}
