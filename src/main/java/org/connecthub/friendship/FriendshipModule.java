package org.connecthub.friendship;

import io.javalin.config.JavalinConfig;
import org.connecthub.common.TransactionManager;
import org.connecthub.config.ApplicationModule;
import org.connecthub.config.RequestValidator;
import org.connecthub.friendship.connection.persistence.FriendshipEntity;
import org.connecthub.friendship.request.persistence.FriendRequestEntity;

import java.util.List;
import java.util.Map;

/** Заявки в друзья, их принятие и отклонение, список друзей. */
public final class FriendshipModule implements ApplicationModule {
    @Override
    public List<Class<?>> entities() {
        return List.of(FriendRequestEntity.class, FriendshipEntity.class);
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
