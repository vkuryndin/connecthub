package org.connecthub.friendship;

import io.javalin.config.JavalinConfig;
import org.connecthub.common.TransactionManager;
import org.connecthub.config.ApplicationModule;
import org.connecthub.config.OpenApiConfig;
import org.connecthub.config.RequestValidator;
import org.connecthub.friendship.connection.FriendshipService;
import org.connecthub.friendship.connection.persistence.FriendshipEntity;
import org.connecthub.friendship.connection.persistence.FriendshipRepository;
import org.connecthub.friendship.http.FriendshipHandler;
import org.connecthub.friendship.request.RequestService;
import org.connecthub.friendship.request.persistence.FriendRequestEntity;
import org.connecthub.friendship.request.persistence.RequestRepository;
import org.connecthub.user.UserLookup;
import org.connecthub.user.http.HeaderCurrentUser;
import org.connecthub.user.persistence.UserEntity;

import java.util.List;
import java.util.Map;

/** Заявки в друзья, их принятие и отклонение, список друзей. */
public final class FriendshipModule implements ApplicationModule {
    private static final String ACCEPT_PATH = "/api/friend-requests/{requestId}/accept";

    @Override
    public List<Class<?>> entities() {
        return List.of(FriendRequestEntity.class, FriendshipEntity.class);
    }

    /**
     * Подключает маршрут принятия заявки и проверку пользователя по заголовку X-User-Id.
     */
    @Override
    public void registerRoutes(JavalinConfig config, TransactionManager transactions, RequestValidator validator) {
        var friendships = new FriendshipService(transactions, new FriendshipRepository());
        var requests = new RequestService(transactions, new RequestRepository());

        // Проверяем пользователя в базе, пока AccountService.exists не реализован.
        UserLookup users = userId -> transactions.execute(
                session -> session.find(UserEntity.class, userId) != null);

        var handler = new FriendshipHandler(requests, friendships, new HeaderCurrentUser(users), validator);
        config.routes.post(ACCEPT_PATH, handler::accept);
    }

    /**
     * Возвращает описание маршрута принятия заявки для Swagger.
     */
    @Override
    public Map<String, Map<String, Object>> openApiPaths() {
        return OpenApiConfig.contractOperations(Map.of(ACCEPT_PATH, "post"));
    }
}
