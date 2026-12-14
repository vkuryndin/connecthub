package org.connecthub.friendship.http;

import io.javalin.http.BadRequestResponse;
import io.javalin.http.Context;
import org.connecthub.config.RequestValidator;
import org.connecthub.friendship.connection.Friendships;
import org.connecthub.friendship.request.Requests;
import org.connecthub.user.http.CurrentUser;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FriendshipHandlerTest {
    @ParameterizedTest
    @ValueSource(strings = {"accept", "reject", "cancel", "remove"})
    void rejectsEmptyPathIdBeforeCallingBusinessService(String operation) {
        var context = mock(Context.class);
        var requests = mock(Requests.class);
        var friendships = mock(Friendships.class);
        var currentUser = mock(CurrentUser.class);
        try (var validator = new RequestValidator()) {
            var handler = new FriendshipHandler(requests, friendships, currentUser, validator);
            String parameter = "remove".equals(operation) ? "friendId" : "requestId";
            when(currentUser.requireId(context)).thenReturn("U2");
            when(context.pathParam(parameter)).thenReturn("");
            assertThrows(BadRequestResponse.class, () -> {
                switch (operation) {
                    case "accept" -> handler.accept(context);
                    case "reject" -> handler.reject(context);
                    case "cancel" -> handler.cancel(context);
                    case "remove" -> handler.remove(context);
                    default -> throw new AssertionError(operation);
                }
            });
            var order = inOrder(currentUser, context);
            order.verify(currentUser).requireId(context);
            order.verify(context).pathParam(parameter);
            verifyNoInteractions(requests, friendships);
        }
    }
}
