package org.connecthub.user;

import io.javalin.config.JavalinConfig;
import org.connecthub.common.TransactionManager;
import org.connecthub.config.ApplicationModule;
import org.connecthub.config.RequestValidator;
import org.connecthub.user.persistence.UserEntity;

import java.util.List;
import java.util.Map;

/** Регистрация пользователей и подключение сущности для таблицы users. */
public final class UserModule implements ApplicationModule {
    @Override
    public List<Class<?>> entities() {
        return List.of(UserEntity.class);
    }

    @Override
    public void registerRoutes(JavalinConfig config, TransactionManager transactions, RequestValidator validator) {
        // Подключите обработчик здесь, когда будет готов соответствующий сервис.
    }

    @Override
    public Map<String, Map<String, Object>> openApiPaths() {
        return Map.of();
    }
}
