package org.connecthub.referral;

import io.javalin.config.JavalinConfig;
import org.connecthub.ConnectHubApplication;
import org.connecthub.TestDatabase;
import org.connecthub.common.TransactionManager;
import org.connecthub.config.ApplicationModule;
import org.connecthub.config.RequestValidator;
import org.connecthub.referral.http.ReferralHandler;
import org.connecthub.referral.persistence.ReferralRepository;
import org.connecthub.user.http.HeaderCurrentUser;
import org.connecthub.user.persistence.UserEntity;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Интеграционные тесты HTTP-обработчиков реферального модуля.
 *
 * Проверяют контракт API, идентификацию текущего пользователя,
 * изоляцию пользовательских данных, конкурентный доступ
 * и сериализацию JSON-ответов.
 * Маршруты регистрируются в отдельном тестовом приложении.
 */
@EnabledIfEnvironmentVariable(
        named = "RUN_INTEGRATION_TESTS",
        matches = "true")
class ReferralHttpTest {

    private static final HttpClient HTTP = HttpClient.newHttpClient();

    private static final String CODE_PATH = "/api/me/referral-code";
    private static final String REFERRALS_PATH = "/api/me/referrals";

    private static TestDatabase database;
    private static ConnectHubApplication app;
    private static String invitedUserId;

    @BeforeAll
    static void start() throws Exception {
        database = TestDatabase.open();

        app = ConnectHubApplication.start(
                database.settings(),
                List.of(new ReferralHttpTestModule()));

        invitedUserId = app.database().transactions().execute(session -> {
            var user = new UserEntity(
                    "http-referral-first", "HTTP0001", "U1");
            session.persist(user);
            session.flush();
            return user.getId();
        });

        app.database().transactions().execute(session -> {
            session.persist(new UserEntity(
                    "http-referral-other", "HTTP0002", "U2"));
            return null;
        });
    }

    @AfterAll
    static void stop() throws Exception {
        try {
            if (app != null) {
                app.close();
            }
        } finally {
            if (database != null) {
                database.close();
            }
        }
    }

    /**
     * Выполняет HTTP-запрос с необязательным заголовком пользователя.
     */
    private HttpResponse<String> get(String path, String userId)
            throws Exception {

        var request = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + app.port() + path))
                .timeout(Duration.ofSeconds(15))
                .GET();

        if (userId != null) {
            request.header("X-User-Id", userId);
        }

        return HTTP.send(
                request.build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void returnsReferralCodeForCurrentUser() throws Exception {
        var response = get(CODE_PATH, "U1");

        assertEquals(200, response.statusCode());
        assertTrue(response.headers()
                .firstValue("Content-Type")
                .orElse("")
                .startsWith("application/json"));

        var body = new JSONObject(response.body());

        assertEquals("DEMO0001", body.getString("referralCode"));
        assertEquals(1, body.length());
    }

    @Test
    void returnsCodeOfRequestedUser() throws Exception {
        var first = get(CODE_PATH, "U1");
        var second = get(CODE_PATH, "U2");

        assertEquals(200, first.statusCode());
        assertEquals(200, second.statusCode());

        assertEquals("DEMO0001",
                new JSONObject(first.body()).getString("referralCode"));

        assertEquals("DEMO0002",
                new JSONObject(second.body()).getString("referralCode"));
    }

    @Test
    void returnsSameCodeOnRepeatedRequests() throws Exception {
        var first = get(CODE_PATH, "U1");
        var second = get(CODE_PATH, "U1");

        assertEquals(200, first.statusCode());
        assertEquals(200, second.statusCode());

        assertTrue(new JSONObject(first.body())
                .similar(new JSONObject(second.body())));
    }

    @Test
    void returnsOnlyOwnInvitedUsers() throws Exception {
        var response = get(REFERRALS_PATH, "U1");

        assertEquals(200, response.statusCode());

        var body = new JSONObject(response.body());
        var users = body.getJSONArray("users");

        assertEquals(2, body.length());
        assertEquals(1, body.getInt("total"));
        assertEquals(1, users.length());

        var user = users.getJSONObject(0);

        assertEquals(invitedUserId, user.getString("id"));
        assertEquals("http-referral-first", user.getString("login"));
        assertEquals(2, user.length());
    }

    @Test
    void isolatesInvitationsBetweenUsers() throws Exception {
        var response = get(REFERRALS_PATH, "U2");

        assertEquals(200, response.statusCode());

        var body = new JSONObject(response.body());
        var users = body.getJSONArray("users");

        assertEquals(1, body.getInt("total"));
        assertEquals(1, users.length());

        assertEquals("http-referral-other",
                users.getJSONObject(0).getString("login"));
    }

    @Test
    void returnsEmptyInvitations() throws Exception {
        var response = get(REFERRALS_PATH, "U3");

        assertEquals(200, response.statusCode());

        var body = new JSONObject(response.body());

        assertEquals(0, body.getInt("total"));
        assertEquals(0, body.getJSONArray("users").length());
        assertEquals(2, body.length());
    }

    @Test
    void rejectsMissingUserHeader() throws Exception {
        for (String path : List.of(CODE_PATH, REFERRALS_PATH)) {
            assertEquals(401, get(path, null).statusCode(), path);
        }
    }

    @Test
    void rejectsEmptyUserHeader() throws Exception {
        for (String path : List.of(CODE_PATH, REFERRALS_PATH)) {
            assertEquals(401, get(path, "").statusCode(), path);
        }
    }

    @Test
    void rejectsUnknownUser() throws Exception {
        for (String path : List.of(CODE_PATH, REFERRALS_PATH)) {
            assertEquals(401,
                    get(path, "unknown-user").statusCode(), path);
        }
    }

    @Test
    void rejectsInjectionAttempt() throws Exception {
        for (String path : List.of(CODE_PATH, REFERRALS_PATH)) {
            assertEquals(401,
                    get(path, "U1' OR '1'='1").statusCode(), path);
        }
    }

    @Test
    void exposesReferralOperationsInOpenApi() throws Exception {
        var response = get("/v3/api-docs", null);

        assertEquals(200, response.statusCode());

        var paths = new JSONObject(response.body())
                .getJSONObject("paths");

        assertEquals(2, paths.length());

        for (String path : List.of(CODE_PATH, REFERRALS_PATH)) {
            var operation = paths.getJSONObject(path)
                    .getJSONObject("get");

            var responses = operation.getJSONObject("responses");

            assertTrue(responses.has("200"), path);
            assertTrue(responses.has("401"), path);
        }
    }

    @Test
    void concurrentRequestsReturnSameReferralCode() throws Exception {
        var executor = Executors.newFixedThreadPool(8);

        try {
            var requests = new ArrayList<Callable<HttpResponse<String>>>();

            for (int i = 0; i < 32; i++) {
                requests.add(() -> get(CODE_PATH, "U1"));
            }

            var responses = executor.invokeAll(
                    requests, 60, TimeUnit.SECONDS);

            for (var future : responses) {
                assertFalse(future.isCancelled());

                var response = future.get();

                assertEquals(200, response.statusCode());
                assertEquals("DEMO0001",
                        new JSONObject(response.body())
                                .getString("referralCode"));
            }
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void concurrentRequestsKeepUserDataIsolated() throws Exception {
        var executor = Executors.newFixedThreadPool(8);

        try {
            var requests = new ArrayList<Callable<Void>>();

            for (int i = 0; i < 32; i++) {
                String userId = i % 2 == 0 ? "U1" : "U2";

                String expectedLogin = userId.equals("U1")
                        ? "http-referral-first"
                        : "http-referral-other";

                requests.add(() -> {
                    var response = get(REFERRALS_PATH, userId);

                    assertEquals(200, response.statusCode());

                    var body = new JSONObject(response.body());
                    var users = body.getJSONArray("users");

                    assertEquals(1, body.getInt("total"));
                    assertEquals(1, users.length());

                    assertEquals(expectedLogin,
                            users.getJSONObject(0).getString("login"));

                    return null;
                });
            }

            var results = executor.invokeAll(
                    requests, 60, TimeUnit.SECONDS);

            for (var future : results) {
                assertFalse(future.isCancelled());
                future.get();
            }
        } finally {
            executor.shutdownNow();
        }
    }

    /**
     * Подключает реферальные обработчики только в тестовом приложении.
     */
    private static final class ReferralHttpTestModule
            implements ApplicationModule {

        @Override
        public List<Class<?>> entities() {
            return List.of(UserEntity.class);
        }

        @Override
        public void registerRoutes(
                JavalinConfig config,
                TransactionManager transactions,
                RequestValidator validator) {

            var repository = new ReferralRepository();
            var service = new ReferralService(transactions, repository);

            var currentUser = new HeaderCurrentUser(userId ->
                    transactions.execute(session ->
                            session.find(UserEntity.class, userId) != null));

            var handler = new ReferralHandler(service, currentUser);

            config.routes.get(CODE_PATH, handler::referralCode);
            config.routes.get(REFERRALS_PATH, handler::referrals);
        }

        @Override
        public Map<String, Map<String, Object>> openApiPaths() {
            return ReferralHandler.openApiPaths();
        }
    }
}
