package org.connecthub.user;

import org.connecthub.common.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserControllerTest {

    private final UserService users = mock(UserService.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new RegistrationController(users), new UserController(users))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void registrationReturnsOwnProfileWithoutPassword() throws Exception {
        when(users.register(any())).thenReturn(
                new UserApi.OwnProfile(1, "alice", "alice@example.test", "Alice", ""));

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"username":"Alice","email":"alice@example.test","password":"example-pass","displayName":"Alice"}
                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("alice@example.test"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void rejectsInvalidRegistrationBeforeCallingService() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"username":"a!","email":"invalid","password":"short","displayName":""}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(4));

        verifyNoInteractions(users);
    }

    @Test
    void rejectsAnonymousProfileRequests() throws Exception {
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/1")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/search").param("q", "ali")).andExpect(status().isUnauthorized());
        verifyNoInteractions(users);
    }

    @Test
    void searchReturnsPagedProfilesWithoutPrivateFields() throws Exception {
        when(users.search("ali", 0, 20)).thenReturn(new PageImpl<>(
                List.of(new UserApi.Profile(1, "alice", "Alice", "")), PageRequest.of(0, 20), 1));

        mvc.perform(get("/api/users/search").param("q", "ali").principal(() -> "bob"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].username").value("alice"))
                .andExpect(jsonPath("$.items[0].email").doesNotExist())
                .andExpect(jsonPath("$.totalElements").value(1));
    }
}
