package org.connecthub.user;

import io.javalin.config.JavalinConfig;
import org.connecthub.common.TransactionManager;
import org.connecthub.config.ApplicationModule;
import org.connecthub.config.RequestValidator;
import org.connecthub.user.http.CurrentUser;
import org.connecthub.user.http.HeaderCurrentUser;
import org.connecthub.user.http.UserHandler;
import org.connecthub.user.persistence.UserEntity;
import org.connecthub.user.persistence.UserRepository;

import java.util.List;
import java.util.Map;

/** Регистрация пользователей и подключение сущности для таблицы users. */
public final class UserModule implements ApplicationModule {
    private static Accounts accounts(TransactionManager transactions) {
        return new AccountService(transactions, new UserRepository());
    }

    public static CurrentUser currentUser(TransactionManager transactions) {
        return new HeaderCurrentUser(accounts(transactions));
    }

    @Override
    public List<Class<?>> entities() {
        return List.of(UserEntity.class);
    }

    @Override
    public void registerRoutes(JavalinConfig config, TransactionManager transactions, RequestValidator validator) {
        var handler = new UserHandler(accounts(transactions), validator);
        config.routes.post("/api/users", handler::register);
    }

    @Override
    public Map<String, Map<String, Object>> openApiPaths() {
        return UserHandler.openApiPaths();
    }
}
