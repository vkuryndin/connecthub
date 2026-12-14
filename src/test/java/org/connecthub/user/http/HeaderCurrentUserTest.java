package org.connecthub.user.http;

import io.javalin.http.Context;
import io.javalin.http.UnauthorizedResponse;
import org.connecthub.user.UserLookup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HeaderCurrentUserTest {
    private final Context context = mock(Context.class);
    private final UserLookup users = mock(UserLookup.class);
    private final CurrentUser currentUser = new HeaderCurrentUser(users);

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void rejectsBlankHeaderWithoutLookup(String header) {
        when(context.header("X-User-Id")).thenReturn(header);
        assertThrows(UnauthorizedResponse.class, () -> currentUser.requireId(context));
        verifyNoInteractions(users);
    }

    @Test
    void rejectsOverlongAndControlCharacterIdsWithoutLookup() {
        for (String id : new String[]{"x".repeat(129), "U1\0", "U1\n"}) {
            when(context.header("X-User-Id")).thenReturn(id);
            assertThrows(UnauthorizedResponse.class, () -> currentUser.requireId(context));
        }
        verifyNoInteractions(users);
    }

    @Test
    void rejectsUnknownId() {
        when(context.header("X-User-Id")).thenReturn("unknown");
        assertThrows(UnauthorizedResponse.class, () -> currentUser.requireId(context));
        verify(users).exists("unknown");
        verifyNoMoreInteractions(users);
    }

    @Test
    void returnsExactRegisteredStringId() {
        when(context.header("X-User-Id")).thenReturn("user-42");
        when(users.exists("user-42")).thenReturn(true);
        assertEquals("user-42", currentUser.requireId(context));
        verify(users).exists("user-42");
        verifyNoMoreInteractions(users);
    }

    @Test
    void propagatesLookupFailure() {
        when(context.header("X-User-Id")).thenReturn("U2");
        var failure = new IllegalStateException("Lookup failed");
        when(users.exists("U2")).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> currentUser.requireId(context)));
    }
}
