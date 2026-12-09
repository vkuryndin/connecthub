package org.connecthub.friendship.http;

import io.javalin.http.Context;
import org.connecthub.config.RequestValidator;
import org.connecthub.friendship.connection.Friendships;
import org.connecthub.friendship.request.Requests;
import org.connecthub.user.http.CurrentUser;

import java.util.Map;
import java.util.Objects;

public final class FriendshipHandler {
    private final Requests requests;
    private final Friendships friendships;
    private final CurrentUser currentUser;
    private final RequestValidator validator;

    public FriendshipHandler(Requests requests, Friendships friendships,
            CurrentUser currentUser, RequestValidator validator) {
        this.requests = Objects.requireNonNull(requests);
        this.friendships = Objects.requireNonNull(friendships);
        this.currentUser = Objects.requireNonNull(currentUser);
        this.validator = Objects.requireNonNull(validator);
    }

    // POST /api/friend-requests
    public void send(Context ctx) {
        throw new UnsupportedOperationException("FriendshipHandler.send");
    }

    // GET /api/me/friend-requests/incoming
    public void incoming(Context ctx) {
        throw new UnsupportedOperationException("FriendshipHandler.incoming");
    }

    // POST /api/friend-requests/{requestId}/accept
    public void accept(Context ctx) {
        throw new UnsupportedOperationException("FriendshipHandler.accept");
    }

    // POST /api/friend-requests/{requestId}/reject
    public void reject(Context ctx) {
        throw new UnsupportedOperationException("FriendshipHandler.reject");
    }

    // GET /api/me/friends
    public void friends(Context ctx) {
        throw new UnsupportedOperationException("FriendshipHandler.friends");
    }

    // DELETE /api/me/friends/{friendId}
    public void remove(Context ctx) {
        throw new UnsupportedOperationException("FriendshipHandler.remove");
    }

    /** Верните описания OpenAPI для тех операций, которые готовы к подключению. */
    public static Map<String, Map<String, Object>> openApiPaths() {
        return Map.of();
    }
}
