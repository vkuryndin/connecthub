package org.connecthub.user;

import org.connecthub.common.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.http.MediaType;

import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

class UserControllerTest {

    private final UserService users = mock(UserService.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new UserController(users))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void returnsProfileWithoutPrivateFields() throws Exception {
        when(users.getProfile(42L))
                .thenReturn(new UserProfile(42L, "alice", "Alice", "Hello"));

        mvc.perform(get("/api/users/42").principal(() -> "bob"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void returnsNotFoundForUnknownUser() throws Exception {
        when(users.getProfile(99L)).thenThrow(
                new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        mvc.perform(get("/api/users/99").principal(() -> "bob"))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsRequestWithoutAuthenticatedUser() throws Exception {
        mvc.perform(get("/api/users/42"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(users);
    }

    @Test
    void updatesProfileOfAuthenticatedUser() throws Exception {
        var request = new ProfileUpdateRequest("Dana Smith", "Hello!");
        when(users.updateOwnProfile("dana", request))
                .thenReturn(new UserProfile(42L, "dana", "Dana Smith", "Hello!"));

        mvc.perform(put("/api/users/me")
                        .principal(() -> "dana")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"displayName":"Dana Smith","bio":"Hello!"}
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Dana Smith"))
                .andExpect(jsonPath("$.bio").value("Hello!"));

        verify(users).updateOwnProfile("dana", request);
    }

    @Test
    void returnsProfileOfAuthenticatedUser() throws Exception {
        when(users.getOwnProfile("dana"))
                .thenReturn(new UserProfile(42L, "dana", "Dana Smith", "Hello!"));

        mvc.perform(get("/api/users/me").principal(() -> "dana"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.username").value("dana"));
    }
}