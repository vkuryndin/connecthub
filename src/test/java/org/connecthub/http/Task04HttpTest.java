package org.connecthub.http;

import io.javalin.Javalin;
import org.connecthub.common.exception.GlobalExceptionHandler;
import org.connecthub.common.exception.ServiceFailure;
import org.connecthub.common.logging.HttpRequestLogging;
import org.connecthub.config.BuildInfo;
import org.connecthub.config.OpenApiConfig;
import org.connecthub.config.RequestValidator;
import org.connecthub.friendship.connection.Friendships;
import org.connecthub.friendship.dto.FriendRequestInput;
import org.connecthub.friendship.dto.IncomingRequest;
import org.connecthub.friendship.dto.OutgoingRequest;
import org.connecthub.friendship.dto.SentRequest;
import org.connecthub.friendship.http.FriendshipHandler;
import org.connecthub.friendship.request.Requests;
import org.connecthub.user.Accounts;
import org.connecthub.user.UserLookup;
import org.connecthub.user.dto.LoginRequest;
import org.connecthub.user.dto.RegisteredUser;
import org.connecthub.user.dto.RegistrationRequest;
import org.connecthub.user.dto.UserSummary;
import org.connecthub.user.http.HeaderCurrentUser;
import org.connecthub.user.http.UserHandler;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.dataformat.yaml.YAMLMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** HTTP-контракт регистрации и дружбы с настоящим Javalin и подменой бизнес-сервисов. */
class Task04HttpTest {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static final Accounts ACCOUNTS = mock(Accounts.class);
    private static final UserLookup USERS = mock(UserLookup.class);
    private static final Requests REQUESTS = mock(Requests.class);
    private static final Friendships FRIENDSHIPS = mock(Friendships.class);
    private static Javalin server;
    private static RequestValidator validator;

    private enum Route {
        REGISTER("POST", "/api/users", "{\"login\":\"user6\"}"),
        SEND("POST", "/api/friend-requests", "{\"recipientId\":\"U3\"}"),
        INCOMING("GET", "/api/me/friend-requests/incoming", null),
        OUTGOING("GET", "/api/me/friend-requests/outgoing", null),
        CANCEL("POST", "/api/friend-requests/request-42/cancel", null),
        ACCEPT("POST", "/api/friend-requests/request-42/accept", null),
        REJECT("POST", "/api/friend-requests/request-42/reject", null),
        FRIENDS("GET", "/api/me/friends", null),
        REMOVE("DELETE", "/api/me/friends/user-42", null);

        final String method;
        final String path;
        final String body;

        Route(String method, String path, String body) {
            this.method = method;
            this.path = path;
            this.body = body;
        }
    }

    @BeforeAll
    static void start() {
        validator = new RequestValidator();
        var user = new UserHandler(ACCOUNTS, validator);
        var friendship = new FriendshipHandler(REQUESTS, FRIENDSHIPS, new HeaderCurrentUser(USERS), validator);
        Map<String, Map<String, Object>> paths = new LinkedHashMap<>(UserHandler.openApiPaths());
        paths.putAll(FriendshipHandler.openApiPaths());
        server = Javalin.create(config -> {
            config.http.prefer405over404 = true;
            config.jsonMapper(RequestValidator.apiJsonMapper());
            HttpRequestLogging.register(config);
            new GlobalExceptionHandler().register(config);
            OpenApiConfig.register(config, BuildInfo.load(), paths);
            config.routes.post("/api/users", user::register);
            config.routes.post("/api/login", user::login);
            config.routes.get("/api/me", user::profile);
            config.routes.get("/api/users/search", user::search);
            config.routes.get("/api/referrals/validate", user::validateReferral);
            config.routes.post("/api/friend-requests", friendship::send);
            config.routes.get("/api/me/friend-requests/incoming", friendship::incoming);
            config.routes.get("/api/me/friend-requests/outgoing", friendship::outgoing);
            config.routes.post("/api/friend-requests/{requestId}/accept", friendship::accept);
            config.routes.post("/api/friend-requests/{requestId}/reject", friendship::reject);
            config.routes.post("/api/friend-requests/{requestId}/cancel", friendship::cancel);
            config.routes.get("/api/me/friends", friendship::friends);
            config.routes.delete("/api/me/friends/{friendId}", friendship::remove);
        });
        // ОС выделяет свободный порт, чтобы тест не зависел от запущенного приложения.
        server.start(0);
    }

    @AfterAll
    static void stop() {
        try { if (server != null) server.stop(); }
        finally { if (validator != null) validator.close(); }
    }

    @BeforeEach
    void resetServices() {
        // Каждый сценарий независим от вызовов и настроек заглушек в предыдущих тестах.
        reset(ACCOUNTS, USERS, REQUESTS, FRIENDSHIPS);
        when(USERS.exists("U2")).thenReturn(true);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "unknown")
    void registersWithoutReferralEvenWithoutKnownActor(String header) throws Exception {
        var input = new RegistrationRequest("user6", null);
        when(ACCOUNTS.register(input)).thenReturn(new RegisteredUser("U6", "DEMO0006", null));
        assertObject(call(Route.REGISTER, header), "{\"id\":\"U6\",\"referralCode\":\"DEMO0006\"}");
        verify(ACCOUNTS).register(input);
        verifyNoMoreInteractions(ACCOUNTS);
        verifyNoInteractions(USERS, REQUESTS, FRIENDSHIPS);
    }

    @Test
    void logsInWithoutActorHeader() throws Exception {
        var input = new LoginRequest("Анна");
        when(ACCOUNTS.login(input)).thenReturn(new UserSummary("U6", "Анна"));
        assertObject(loginRequest("{\"login\":\"Анна\"}"), "{\"id\":\"U6\",\"login\":\"Анна\"}");
        verify(ACCOUNTS).login(input);
        verifyNoMoreInteractions(ACCOUNTS);
        verifyNoInteractions(USERS, REQUESTS, FRIENDSHIPS);
    }

    @Test
    void rejectsUnknownLogin() throws Exception {
        when(ACCOUNTS.login(new LoginRequest("missing")))
                .thenThrow(new ServiceFailure(ServiceFailure.Reason.NOT_FOUND, "User not found"));
        assertEquals("User not found", assertProblem(loginRequest("{\"login\":\"missing\"}"), 404, "Not Found").getString("detail"));
    }

    @ParameterizedTest
    @MethodSource("invalidLogins")
    void rejectsInvalidLoginBeforeLookup(String login) throws Exception {
        assertProblem(loginRequest(new JSONObject().put("login", login).toString()), 400, "Bad Request");
        verifyNoInteractions(ACCOUNTS);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"login\":null}", "{\"login\":42}", "{\"login\":\"user1\",\"password\":\"x\"}"})
    void rejectsMalformedLoginPayload(String body) throws Exception {
        assertProblem(loginRequest(body), 400, "Bad Request");
        verifyNoInteractions(ACCOUNTS);
    }

    private static HttpResponse<String> loginRequest(String body) throws Exception {
        return execute(HttpRequest.newBuilder(uri("/api/login")).timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build());
    }

    @Test
    void acceptsLoginWith255UnicodeCharacters() throws Exception {
        String login = "я".repeat(254) + "🚀";
        var input = new RegistrationRequest(login, null);
        when(ACCOUNTS.register(input)).thenReturn(new RegisteredUser("U6", "DEMO0006", null));
        String body = new JSONObject().put("login", login).toString();
        assertObject(call(Route.REGISTER, null, body, "application/json"),
                "{\"id\":\"U6\",\"referralCode\":\"DEMO0006\"}");
        verify(ACCOUNTS).register(input);
    }

    @ParameterizedTest(name = "Недопустимый логин, случай {index}")
    @MethodSource("invalidLogins")
    void rejectsBlankOrOverlongLoginBeforeRegistration(String login) throws Exception {
        var body = new JSONObject().put("login", login).put("referralCode", "DEMO0001");
        var error = assertProblem(call(Route.REGISTER, null, body.toString(), "application/json"),
                400, "Bad Request");
        assertEquals("login", error.getJSONArray("errors").getJSONObject(0).getString("field"));
        verifyNoInteractions(ACCOUNTS);
    }

    private static Stream<String> invalidLogins() {
        return Stream.of("   ", "\t\n", "\u00a0", "a".repeat(256), "a".repeat(4096), "a\0b", "a\u0085b", "a\u007fb");
    }

    @Test
    void acceptsExplicitNullReferral() throws Exception {
        var input = new RegistrationRequest("user6", null);
        when(ACCOUNTS.register(input)).thenReturn(new RegisteredUser("U6", "DEMO0006", null));
        assertObject(call(Route.REGISTER, null, "{\"login\":\"user6\",\"referralCode\":null}", "application/json"),
                "{\"id\":\"U6\",\"referralCode\":\"DEMO0006\"}");
        verify(ACCOUNTS).register(input);
    }

    @Test
    void registersWithReferral() throws Exception {
        var input = new RegistrationRequest("Анна", "DEMO0001");
        when(ACCOUNTS.register(input)).thenReturn(new RegisteredUser("U6", "DEMO0006", "U1"));
        assertObject(call(Route.REGISTER, null, "{\"login\":\"Анна\",\"referralCode\":\"DEMO0001\"}",
                        "application/json; charset=UTF-8"),
                "{\"id\":\"U6\",\"referralCode\":\"DEMO0006\",\"inviterId\":\"U1\"}");
        verify(ACCOUNTS).register(input);
        verifyNoInteractions(USERS, REQUESTS, FRIENDSHIPS);
    }

    @Test
    void sendsRequestAfterCheckingCurrentUser() throws Exception {
        var input = new FriendRequestInput("U3");
        when(REQUESTS.send("U2", input)).thenReturn(new SentRequest("request-42"));
        assertObject(call(Route.SEND, "U2"), "{\"id\":\"request-42\",\"status\":\"pending\"}");
        var order = inOrder(USERS, REQUESTS);
        order.verify(USERS).exists("U2");
        order.verify(REQUESTS).send("U2", input);
        verifyNoMoreInteractions(USERS, REQUESTS);
        verifyNoInteractions(ACCOUNTS, FRIENDSHIPS);
    }

    @Test
    void returnsIncomingRequestsWithExactFields() throws Exception {
        when(REQUESTS.incoming("U2")).thenReturn(List.of(new IncomingRequest("R1", "U3"), new IncomingRequest("R2", "U4")));
        assertArray(call(Route.INCOMING, "U2"), """
                [{"id":"R1","senderId":"U3","status":"pending"},
                 {"id":"R2","senderId":"U4","status":"pending"}]
                """);
        var order = inOrder(USERS, REQUESTS);
        order.verify(USERS).exists("U2");
        order.verify(REQUESTS).incoming("U2");
        verifyNoMoreInteractions(USERS, REQUESTS);
    }

    @Test
    void acceptsRequestAndReturnsAccepted() throws Exception {
        assertObject(call(Route.ACCEPT, "U2"), "{\"status\":\"accepted\"}");
        var order = inOrder(USERS, REQUESTS);
        order.verify(USERS).exists("U2");
        order.verify(REQUESTS).accept("U2", "request-42");
        verifyNoMoreInteractions(USERS, REQUESTS);
        verifyNoInteractions(ACCOUNTS, FRIENDSHIPS);
    }

    @Test
    void rejectsRequestAndReturnsRejected() throws Exception {
        assertObject(call(Route.REJECT, "U2"), "{\"status\":\"rejected\"}");
        var order = inOrder(USERS, REQUESTS);
        order.verify(USERS).exists("U2");
        order.verify(REQUESTS).reject("U2", "request-42");
        verifyNoMoreInteractions(USERS, REQUESTS);
        verifyNoInteractions(ACCOUNTS, FRIENDSHIPS);
    }

    @Test
    void returnsOutgoingRequestsWithExactFields() throws Exception {
        when(REQUESTS.outgoing("U2")).thenReturn(List.of(new OutgoingRequest("R1", "U3", "cancelled")));
        assertArray(call(Route.OUTGOING, "U2"), "[{\"id\":\"R1\",\"recipientId\":\"U3\",\"status\":\"cancelled\"}]");
        var order = inOrder(USERS, REQUESTS);
        order.verify(USERS).exists("U2");
        order.verify(REQUESTS).outgoing("U2");
        verifyNoMoreInteractions(USERS, REQUESTS);
        verifyNoInteractions(ACCOUNTS, FRIENDSHIPS);
    }

    @Test
    void cancelsOwnRequestAndReturnsCancelled() throws Exception {
        assertObject(call(Route.CANCEL, "U2"), "{\"status\":\"cancelled\"}");
        var order = inOrder(USERS, REQUESTS);
        order.verify(USERS).exists("U2");
        order.verify(REQUESTS).cancel("U2", "request-42");
        verifyNoMoreInteractions(USERS, REQUESTS);
        verifyNoInteractions(ACCOUNTS, FRIENDSHIPS);
    }

    @Test
    void rejectsMalformedIdsBeforeBusinessOperation() throws Exception {
        assertProblem(call(Route.SEND, "U2", new JSONObject().put("recipientId", "x".repeat(129)).toString(), "application/json"), 400, "Bad Request");
        assertProblem(call(Route.SEND, "U2", "{\"recipientId\":\"  \"}", "application/json"), 400, "Bad Request");
        assertProblem(call(Route.FRIENDS, "x".repeat(129)), 401, "Unauthorized");
        verifyNoInteractions(ACCOUNTS, REQUESTS, FRIENDSHIPS);
        verify(USERS, times(2)).exists("U2");
        verifyNoMoreInteractions(USERS);
    }

    @Test
    void returnsFriendsWithExactFields() throws Exception {
        when(FRIENDSHIPS.friends("U2")).thenReturn(List.of(new UserSummary("U3", "user3"), new UserSummary("U4", "user4")));
        assertArray(call(Route.FRIENDS, "U2"), "[{\"id\":\"U3\",\"login\":\"user3\"},{\"id\":\"U4\",\"login\":\"user4\"}]");
        var order = inOrder(USERS, FRIENDSHIPS);
        order.verify(USERS).exists("U2");
        order.verify(FRIENDSHIPS).friends("U2");
        verifyNoMoreInteractions(USERS, FRIENDSHIPS);
    }

    @Test
    void returnsEmptyArrays() throws Exception {
        when(REQUESTS.incoming("U2")).thenReturn(List.of());
        when(FRIENDSHIPS.friends("U2")).thenReturn(List.of());
        assertArray(call(Route.INCOMING, "U2"), "[]");
        assertArray(call(Route.FRIENDS, "U2"), "[]");
        verify(REQUESTS).incoming("U2");
        verify(FRIENDSHIPS).friends("U2");
    }

    @Test
    void removesFriendAndReturnsNoContentOnRepeat() throws Exception {
        // Здесь проверяем HTTP-ответ и повторное делегирование; состояние БД проверяет сервисный тест.
        for (int i = 0; i < 2; i++) {
            var response = call(Route.REMOVE, "U2");
            assertEquals(204, response.statusCode());
            assertEquals("", response.body());
        }
        var order = inOrder(USERS, FRIENDSHIPS);
        order.verify(USERS).exists("U2");
        order.verify(FRIENDSHIPS).remove("U2", "user-42");
        order.verify(USERS).exists("U2");
        order.verify(FRIENDSHIPS).remove("U2", "user-42");
        verifyNoMoreInteractions(USERS, FRIENDSHIPS);
        verifyNoInteractions(ACCOUNTS, REQUESTS);
    }

    static Stream<Arguments> unauthorizedRoutes() {
        return Stream.of(Route.values()).filter(route -> route != Route.REGISTER)
                .flatMap(route -> Stream.of(null, "", "unknown").map(header -> Arguments.of(route, header)));
    }

    @ParameterizedTest
    @MethodSource("unauthorizedRoutes")
    void everyProtectedRouteRejectsUnknownOrMissingActor(Route route, String header) throws Exception {
        var problem = assertProblem(call(route, header), 401, "Unauthorized");
        assertEquals("Передайте ID зарегистрированного пользователя в заголовке X-User-Id.", problem.getString("detail"));
        verifyNoInteractions(ACCOUNTS, REQUESTS, FRIENDSHIPS);
        if (header == null || header.isEmpty()) {
            verifyNoInteractions(USERS);
        } else {
            verify(USERS).exists(header);
            verifyNoMoreInteractions(USERS);
        }
    }

    @Test
    void checksActorBeforeReadingInvalidBody() throws Exception {
        assertProblem(call(Route.SEND, null, "{", "text/plain"), 401, "Unauthorized");
        verifyNoInteractions(USERS, ACCOUNTS, REQUESTS, FRIENDSHIPS);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "null", "{", "[]", "{}", "{\"login\":null}", "{\"login\":\"\"}",
            "{\"login\":12}", "{\"login\":true}", "{\"login\":[]}", "{\"login\":\"u\",\"referralCode\":\"bad\"}",
            "{\"login\":\"u\",\"referralCode\":12345678}", "{\"login\":\"u\",\"extra\":1}"})
    void rejectsInvalidRegistrationJson(String body) throws Exception {
        assertProblem(call(Route.REGISTER, null, body, "application/json"), 400, "Bad Request");
        verifyNoInteractions(ACCOUNTS, USERS, REQUESTS, FRIENDSHIPS);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "null", "{", "[]", "{}", "{\"recipientId\":null}", "{\"recipientId\":\"\"}",
            "{\"recipientId\":12}", "{\"recipientId\":true}", "{\"recipientId\":[]}",
            "{\"recipientId\":\"U3\",\"senderId\":\"U4\"}"})
    void rejectsInvalidFriendRequestJson(String body) throws Exception {
        assertProblem(call(Route.SEND, "U2", body, "application/json"), 400, "Bad Request");
        verify(USERS).exists("U2");
        verifyNoInteractions(ACCOUNTS, REQUESTS, FRIENDSHIPS);
    }

    @Test
    void returnsValidationErrorFields() throws Exception {
        var registration = assertProblem(call(Route.REGISTER, null, "{}", "application/json"), 400, "Bad Request");
        assertEquals("login", registration.getJSONArray("errors").getJSONObject(0).getString("field"));
        var request = assertProblem(call(Route.SEND, "U2", "{}", "application/json"), 400, "Bad Request");
        assertEquals("recipientId", request.getJSONArray("errors").getJSONObject(0).getString("field"));
        verifyNoInteractions(ACCOUNTS, REQUESTS, FRIENDSHIPS);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"text/plain", "application/xml"})
    void rejectsMissingOrUnsupportedContentType(String contentType) throws Exception {
        assertProblem(call(Route.REGISTER, null, Route.REGISTER.body, contentType), 415, "Unsupported Media Type");
        assertProblem(call(Route.SEND, "U2", Route.SEND.body, contentType), 415, "Unsupported Media Type");
        verifyNoInteractions(ACCOUNTS, REQUESTS, FRIENDSHIPS);
    }

    @ParameterizedTest
    @CsvSource({"REGISTER,INVALID_INPUT,400,Bad Request", "REGISTER,CONFLICT,409,Conflict",
            "SEND,INVALID_INPUT,400,Bad Request", "SEND,NOT_FOUND,404,Not Found", "SEND,CONFLICT,409,Conflict",
            "ACCEPT,FORBIDDEN,403,Forbidden", "ACCEPT,NOT_FOUND,404,Not Found", "ACCEPT,CONFLICT,409,Conflict",
            "REJECT,FORBIDDEN,403,Forbidden", "REJECT,NOT_FOUND,404,Not Found", "REJECT,CONFLICT,409,Conflict",
            "CANCEL,FORBIDDEN,403,Forbidden", "CANCEL,NOT_FOUND,404,Not Found", "CANCEL,CONFLICT,409,Conflict"})
    void preservesServiceFailureStatusAndDetail(Route route, ServiceFailure.Reason reason, int status, String title) throws Exception {
        String detail = "Ожидаемый отказ операции";
        stubFailure(route, new ServiceFailure(reason, detail));
        assertEquals(detail, assertProblem(call(route, "U2"), status, title).getString("detail"));
    }

    @ParameterizedTest
    @EnumSource(Route.class)
    void hidesUnexpectedFailureDetailsOnAllRoutes(Route route) throws Exception {
        stubFailure(route, new IllegalStateException("private diagnostic details"));
        var problem = assertProblem(call(route, "U2"), 500, "Internal Server Error");
        assertEquals("Internal Server Error", problem.getString("detail"));
        assertFalse(problem.toString().contains("private diagnostic details"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"57014", "55P03"})
    void databaseTimeoutReturnsNeutral503(String sqlState) throws Exception {
        when(USERS.exists("U2")).thenThrow(new IllegalStateException(new java.sql.SQLException("private SQL", sqlState)));
        var problem = assertProblem(call(Route.FRIENDS, "U2"), 503, "Service Unavailable");
        assertEquals("Database temporarily unavailable", problem.getString("detail"));
        assertFalse(problem.toString().contains("private SQL"));
    }

    @Test
    void lookupFailureIsNotMisreportedAsUnauthorized() throws Exception {
        when(USERS.exists("U2")).thenThrow(new IllegalStateException("private database details"));
        assertProblem(call(Route.FRIENDS, "U2"), 500, "Internal Server Error");
        verifyNoInteractions(ACCOUNTS, REQUESTS, FRIENDSHIPS);
    }

    @Test
    void publishesTwelveSelectedOperationsIdenticalToTargetContract() throws Exception {
        // Проверяем опубликованные описания, а не только наличие маршрутов в целевом YAML.
        Map<String, Object> contract = new YAMLMapper().readValue(get("/v3/api-docs/contract.yaml").body(), new TypeReference<>() {});
        Map<String, Object> json = new JsonMapper().readValue(get("/v3/api-docs").body(), new TypeReference<>() {});
        Map<String, Object> yaml = new YAMLMapper().readValue(get("/v3/api-docs.yaml").body(), new TypeReference<>() {});
        assertEquals(json, yaml);
        var expected = Map.ofEntries(
                Map.entry("/api/users", "post"),
                Map.entry("/api/login", "post"),
                Map.entry("/api/me", "get"),
                Map.entry("/api/users/search", "get"),
                Map.entry("/api/referrals/validate", "get"),
                Map.entry("/api/friend-requests", "post"),
                Map.entry("/api/me/friend-requests/incoming", "get"),
                Map.entry("/api/me/friend-requests/outgoing", "get"),
                Map.entry("/api/friend-requests/{requestId}/accept", "post"),
                Map.entry("/api/friend-requests/{requestId}/reject", "post"),
                Map.entry("/api/friend-requests/{requestId}/cancel", "post"),
                Map.entry("/api/me/friends", "get"),
                Map.entry("/api/me/friends/{friendId}", "delete"));
        var actualPaths = (Map<?, ?>) json.get("paths");
        var contractPaths = (Map<?, ?>) contract.get("paths");
        assertEquals(expected.keySet(), actualPaths.keySet());
        expected.forEach((path, method) -> {
            var actualMethods = (Map<?, ?>) actualPaths.get(path);
            assertEquals(Set.of(method), actualMethods.keySet());
            assertEquals(((Map<?, ?>) contractPaths.get(path)).get(method), actualMethods.get(method), path);
        });
        assertEquals(contract.get("components"), json.get("components"));
        assertEquals(contract.get("security"), json.get("security"));
        var registration = (Map<?, ?>) ((Map<?, ?>) actualPaths.get("/api/users")).get("post");
        assertEquals(List.of(), registration.get("security"));
        var login = (Map<?, ?>) ((Map<?, ?>) actualPaths.get("/api/login")).get("post");
        assertEquals(List.of(), login.get("security"));
    }

    @Test
    void refusesUnknownContractOperations() {
        assertThrows(IllegalArgumentException.class,
                () -> OpenApiConfig.contractOperations(Map.of("/api/users", "get")));
        assertThrows(IllegalArgumentException.class,
                () -> OpenApiConfig.contractOperations(Map.of("/api/unknown", "get")));
    }

    @Test
    void selectedOperationDescriptionsAreImmutable() {
        var paths = UserHandler.openApiPaths();
        var methods = paths.get("/api/users");
        var operation = (Map<?, ?>) methods.get("post");
        assertThrows(UnsupportedOperationException.class, paths::clear);
        assertThrows(UnsupportedOperationException.class, methods::clear);
        assertThrows(UnsupportedOperationException.class, operation::clear);
        assertThrows(UnsupportedOperationException.class, ((Map<?, ?>) operation.get("responses"))::clear);
        assertThrows(UnsupportedOperationException.class, ((List<?>) operation.get("security"))::clear);
    }

    private static void stubFailure(Route route, RuntimeException failure) {
        switch (route) {
            case REGISTER -> when(ACCOUNTS.register(any())).thenThrow(failure);
            case SEND -> when(REQUESTS.send(anyString(), any())).thenThrow(failure);
            case INCOMING -> when(REQUESTS.incoming(anyString())).thenThrow(failure);
            case OUTGOING -> when(REQUESTS.outgoing(anyString())).thenThrow(failure);
            case CANCEL -> doThrow(failure).when(REQUESTS).cancel(anyString(), anyString());
            case ACCEPT -> doThrow(failure).when(REQUESTS).accept(anyString(), anyString());
            case REJECT -> doThrow(failure).when(REQUESTS).reject(anyString(), anyString());
            case FRIENDS -> when(FRIENDSHIPS.friends(anyString())).thenThrow(failure);
            case REMOVE -> doThrow(failure).when(FRIENDSHIPS).remove(anyString(), anyString());
        }
    }

    private static HttpResponse<String> call(Route route, String userId) throws Exception {
        return call(route, userId, route.body, route.body == null ? null : "application/json");
    }

    private static HttpResponse<String> call(Route route, String userId, String body, String contentType) throws Exception {
        var request = HttpRequest.newBuilder(uri(route.path)).timeout(Duration.ofSeconds(10));
        if (userId != null) request.header("X-User-Id", userId);
        if (contentType != null) request.header("Content-Type", contentType);
        request.method(route.method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        return execute(request.build());
    }

    private static HttpResponse<String> get(String path) throws Exception {
        var response = execute(HttpRequest.newBuilder(uri(path)).timeout(Duration.ofSeconds(10)).GET().build());
        assertEquals(200, response.statusCode());
        return response;
    }

    private static URI uri(String path) { return URI.create("http://127.0.0.1:" + server.port() + path); }

    private static HttpResponse<String> execute(HttpRequest request) throws Exception {
        var response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        var requestIds = response.headers().allValues(HttpRequestLogging.HEADER);
        assertEquals(1, requestIds.size());
        assertEquals(requestIds.get(0), UUID.fromString(requestIds.get(0)).toString());
        return response;
    }

    private static void assertObject(HttpResponse<String> response, String expected) {
        assertJson(response);
        assertTrue(new JSONObject(expected).similar(new JSONObject(response.body())), response.body());
    }

    private static void assertArray(HttpResponse<String> response, String expected) {
        assertJson(response);
        assertTrue(new JSONArray(expected).similar(new JSONArray(response.body())), response.body());
    }

    private static void assertJson(HttpResponse<String> response) {
        assertEquals(200, response.statusCode(), response.body());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
    }

    private static JSONObject assertProblem(HttpResponse<String> response, int status, String title) {
        assertEquals(status, response.statusCode(), response.body());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json"));
        var problem = new JSONObject(response.body());
        assertEquals("about:blank", problem.getString("type"));
        assertEquals(status, problem.getInt("status"));
        assertEquals(title, problem.getString("title"));
        assertFalse(problem.getString("detail").isBlank());
        return problem;
    }
}
