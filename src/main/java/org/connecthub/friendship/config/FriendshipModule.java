package org.connecthub.friendship.config;

import io.javalin.config.JavalinConfig;
import org.connecthub.common.TransactionManager;
import org.connecthub.config.ApplicationModule;
import org.connecthub.config.RequestValidator;
import org.connecthub.friendship.connection.FriendshipService;
import org.connecthub.friendship.connection.persistence.FriendshipEntity;
import org.connecthub.friendship.connection.persistence.FriendshipRepository;
import org.connecthub.friendship.http.FriendshipHandler;
import org.connecthub.friendship.request.RequestService;
import org.connecthub.friendship.request.persistence.FriendRequestEntity;
import org.connecthub.friendship.request.persistence.RequestRepository;
import org.connecthub.user.config.UserComponents;

import java.util.List;
import java.util.Map;

/** Заявки в друзья, их принятие и отклонение, список друзей. */
public final class FriendshipModule implements ApplicationModule {
    private final UserComponents users;

    public FriendshipModule(UserComponents users) { this.users = users; }

    @Override
    public List<Class<?>> entities() {
        return List.of(FriendRequestEntity.class, FriendshipEntity.class);
    }

    @Override
    public void registerRoutes(JavalinConfig config, TransactionManager transactions, RequestValidator validator) {
        var friendshipRepository = new FriendshipRepository();
        var requests = new RequestService(transactions, new RequestRepository(), friendshipRepository);
        var friendships = new FriendshipService(transactions, friendshipRepository);
        var handler = new FriendshipHandler(requests, friendships, users.currentUser(transactions), validator);
        config.routes.post("/api/friend-requests", handler::send);
        config.routes.get("/api/me/friend-requests/incoming", handler::incoming);
        config.routes.get("/api/me/friend-requests/outgoing", handler::outgoing);
        config.routes.post("/api/friend-requests/{requestId}/accept", handler::accept);
        config.routes.post("/api/friend-requests/{requestId}/reject", handler::reject);
        config.routes.post("/api/friend-requests/{requestId}/cancel", handler::cancel);
        config.routes.get("/api/me/friends", handler::friends);
        config.routes.delete("/api/me/friends/{friendId}", handler::remove);
    }

    @Override
    public Map<String, Map<String, Object>> openApiPaths() {
        return FriendshipHandler.openApiPaths();
    }
}
