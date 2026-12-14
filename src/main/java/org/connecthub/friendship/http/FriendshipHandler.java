package org.connecthub.friendship.http;

import io.javalin.http.BadRequestResponse;
import io.javalin.http.Context;
import org.connecthub.config.OpenApiConfig;
import org.connecthub.common.IdentifierRules;
import org.connecthub.config.RequestValidator;
import org.connecthub.friendship.connection.Friendships;
import org.connecthub.friendship.dto.FriendRequestInput;
import org.connecthub.friendship.dto.RequestDecision;
import org.connecthub.friendship.request.Requests;
import org.connecthub.user.http.CurrentUser;

import java.util.Map;
import java.util.Objects;

/** HTTP-адаптер: идентификация и валидация запроса, бизнес-правила остаются в сервисах. */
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
        String actorId = currentUser.requireId(ctx);
        // Отправитель определяется заголовком, а не данными из тела запроса.
        var request = validator.readBody(ctx, FriendRequestInput.class);
        var result = requests.send(actorId, request);
        ctx.status(200).json(result);
    }

    // GET /api/me/friend-requests/incoming
    public void incoming(Context ctx) {
        String actorId = currentUser.requireId(ctx);
        var page = org.connecthub.common.PageRequest.parse(ctx.queryParam("page"), ctx.queryParam("size"));
        ctx.json(page == null ? requests.incoming(actorId) : requests.incoming(actorId, page));
    }

    // GET /api/me/friend-requests/outgoing
    public void outgoing(Context ctx) {
        String actorId = currentUser.requireId(ctx);
        var page = org.connecthub.common.PageRequest.parse(ctx.queryParam("page"), ctx.queryParam("size"));
        String status = ctx.queryParam("status");
        if (page == null && status != null) page = new org.connecthub.common.PageRequest(0, 20);
        ctx.json(page == null ? requests.outgoing(actorId) : requests.outgoing(actorId, page, status));
    }

    // POST /api/friend-requests/{requestId}/accept
    public void accept(Context ctx) {
        String actorId = currentUser.requireId(ctx);
        // Сервис проверяет получателя, состояние заявки и повторное решение.
        requests.accept(actorId, pathId(ctx, "requestId"));
        ctx.json(new RequestDecision(RequestDecision.Status.ACCEPTED));
    }

    // POST /api/friend-requests/{requestId}/reject
    public void reject(Context ctx) {
        String actorId = currentUser.requireId(ctx);
        requests.reject(actorId, pathId(ctx, "requestId"));
        ctx.json(new RequestDecision(RequestDecision.Status.REJECTED));
    }

    // POST /api/friend-requests/{requestId}/cancel
    public void cancel(Context ctx) {
        String actorId = currentUser.requireId(ctx);
        requests.cancel(actorId, pathId(ctx, "requestId"));
        ctx.json(new RequestDecision(RequestDecision.Status.CANCELLED));
    }

    // GET /api/me/friends
    public void friends(Context ctx) {
        String actorId = currentUser.requireId(ctx);
        var page = org.connecthub.common.PageRequest.parse(ctx.queryParam("page"), ctx.queryParam("size"));
        ctx.json(page == null ? friendships.friends(actorId) : friendships.friends(actorId, page));
    }

    // DELETE /api/me/friends/{friendId}
    public void remove(Context ctx) {
        String actorId = currentUser.requireId(ctx);
        // Удаление и его повтор используют один сервисный контракт; успешный ответ не содержит тела.
        friendships.remove(actorId, pathId(ctx, "friendId"));
        ctx.status(204);
    }

    // ID остаётся непрозрачной строкой; проверяем только допустимый текст и длину.
    private static String pathId(Context ctx, String name) {
        String id = ctx.pathParam(name);
        if (!IdentifierRules.valid(id)) {
            throw new BadRequestResponse("Укажите корректный ID.");
        }
        return id;
    }

    /** Описания готовых операций из общего контракта API. */
    public static Map<String, Map<String, Object>> openApiPaths() {
        return OpenApiConfig.contractOperations(Map.of(
                "/api/friend-requests", "post",
                "/api/me/friend-requests/incoming", "get",
                "/api/me/friend-requests/outgoing", "get",
                "/api/friend-requests/{requestId}/accept", "post",
                "/api/friend-requests/{requestId}/reject", "post",
                "/api/friend-requests/{requestId}/cancel", "post",
                "/api/me/friends", "get",
                "/api/me/friends/{friendId}", "delete"));
    }
}
