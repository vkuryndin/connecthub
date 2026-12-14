package org.connecthub;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

/** Обязательные сценарии из раздела 6.2 кейса. Каждый стартует с отдельной БД или схемой и демоданными. */
@EnabledIfEnvironmentVariable(named = "RUN_INTEGRATION_TESTS", matches = "true")
class ConnectHubAcceptanceTest {
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final String INVITED = "{\"login\":\"user6\",\"referralCode\":\"DEMO0001\"}";
    private TestDatabase database;
    private ConnectHubApplication app;

    @BeforeEach
    void start() throws Exception {
        database = TestDatabase.open();
        app = ConnectHubApplication.start(database.settings());
    }

    @AfterEach
    void stop() throws Exception {
        try {
            if (app != null) app.close();
        } finally {
            if (database != null) database.close();
        }
    }

    @Test
    void publishedOpenApiMatchesAllElevenContractOperations() throws Exception {
        var jsonMapper = new tools.jackson.databind.json.JsonMapper();
        var yamlMapper = new tools.jackson.dataformat.yaml.YAMLMapper();
        var actual = jsonMapper.readValue(request("GET", "/v3/api-docs", null, null, 200), java.util.Map.class);
        var yaml = yamlMapper.readValue(request("GET", "/v3/api-docs.yaml", null, null, 200), java.util.Map.class);
        var contract = yamlMapper.readValue(request("GET", "/v3/api-docs/contract.yaml", null, null, 200), java.util.Map.class);
        assertEquals(actual, yaml);
        assertEquals(contract.get("paths"), actual.get("paths"));
        assertEquals(11, ((java.util.Map<?, ?>) actual.get("paths")).size());
        assertEquals(contract.get("components"), actual.get("components"));
        assertEquals(contract.get("security"), actual.get("security"));
    }

    @Test
    void disabledDiagnosticsExposeOnlyHealthStatus() throws Exception {
        app.close();
        var settings = database.settings();
        app = ConnectHubApplication.start(new org.connecthub.config.ApplicationConfig(
                settings.databaseUrl(), settings.databaseUsername(), settings.databasePassword(),
                settings.environment(), settings.port(), settings.migrationLocations(), false));
        var body = new JSONObject(request("GET", "/actuator/health/environment", null, null, 200));
        assertEquals(java.util.Set.of("status"), body.keySet());
        assertEquals("UP", body.getString("status"));
    }

    @Test
    void appliesLookupIndexesAndPooledConnectionTimeouts() throws Exception {
        assertCount(4, """
                SELECT count(*) FROM pg_indexes WHERE schemaname = current_schema()
                AND indexname IN ('idx_users_inviter_id', 'idx_friend_requests_recipient_pending',
                    'idx_friend_requests_sender_id', 'idx_friendships_user_high_id')
                """);
        // Держим оба соединения одновременно, чтобы проверить разные сессии PostgreSQL.
        try (var first = app.database().dataSource().getConnection();
             var second = app.database().dataSource().getConnection()) {
            for (var connection : java.util.List.of(first, second)) {
                try (var statement = connection.createStatement(); var rows = statement.executeQuery("""
                        SELECT current_setting('statement_timeout'), current_setting('lock_timeout'),
                               current_setting('idle_in_transaction_session_timeout')
                        """)) {
                    assertTrue(rows.next());
                    assertEquals("10s", rows.getString(1));
                    assertEquals("5s", rows.getString(2));
                    assertEquals("15s", rows.getString(3));
                }
            }
        }
    }

    @Test
    @DisplayName("01. Повторный запрос возвращает тот же код")
    void stableCode() throws Exception {
        assertEquals("DEMO0001", code("U1"));
        assertEquals("DEMO0001", code("U1"));
        assertCount(1, "SELECT count(*) FROM users WHERE id='U1' AND referral_code='DEMO0001'");
    }

    @Test
    @DisplayName("02. Регистрация по коду создаёт приглашение без дружбы")
    void invitedRegistration() throws Exception {
        var user = register(INVITED);
        assertEquals("U6", user.getString("id"));
        assertEquals("U1", user.getString("inviterId"));
        String ownCode = user.getString("referralCode");
        assertTrue(ownCode.matches("[A-Z0-9]{8}"));
        assertNotEquals("DEMO0001", ownCode);
        assertEquals(ownCode, code("U6"));
        assertCount(1, "SELECT count(*) FROM users WHERE id='U6' AND inviter_id='U1' AND referral_code=?", ownCode);
        assertInvitedUser();
        assertNoFriends("U1", "U6");
    }

    @Test
    @DisplayName("03. Незнакомый код не занимает логин и не создаёт приглашений")
    void unknownCode() throws Exception {
        request("POST", "/api/users", null, "{\"login\":\"user6\",\"referralCode\":\"ZZZZ9999\"}", 400);
        assertCount(5, "SELECT count(*) FROM users");
        assertCount(0, "SELECT count(*) FROM users WHERE inviter_id IS NOT NULL");
        assertEquals(0, referrals("U1").getInt("total"));
        register("{\"login\":\"user6\"}");
    }

    @Test
    @DisplayName("04. Отправка создаёт одну открытую заявку без дружбы")
    void pendingRequest() throws Exception {
        String id = send("U2", "U3");
        assertPending(id);
        assertNoFriends("U2", "U3");
    }

    @Test
    @DisplayName("05. Входящая заявка видна только получателю")
    void incomingRequests() throws Exception {
        String id = send("U2", "U3");
        assertIncoming("U3", id, "U2");
        assertTrue(incoming("U2").isEmpty());
    }

    @Test
    @DisplayName("Исходящие заявки видны отправителю и показывают текущий статус")
    void outgoingRequests() throws Exception {
        String path = "/api/me/friend-requests/outgoing";

        request("GET", path, null, null, 401);
        request("GET", path, "U999999", null, 401);

        String id = send("U2", "U3");
        send("U4", "U2");

        var outgoing = new JSONArray(request("GET", path, "U2", null, 200));
        assertEquals(1, outgoing.length());
        var item = outgoing.getJSONObject(0);
        assertEquals(id, item.getString("id"));
        assertEquals("U3", item.getString("recipientId"));
        assertEquals("pending", item.getString("status"));

        assertTrue(new JSONArray(request("GET", path, "U3", null, 200)).isEmpty());

        accept("U3", id);

        var afterAccept = new JSONArray(request("GET", path, "U2", null, 200));
        assertEquals(1, afterAccept.length());
        assertEquals(id, afterAccept.getJSONObject(0).getString("id"));
        assertEquals("accepted", afterAccept.getJSONObject(0).getString("status"));
    }

    @Test
    @DisplayName("06. Принятая заявка создаёт одну взаимную дружбу")
    void acceptedRequest() throws Exception {
        String id = send("U2", "U3");
        accept("U3", id);
        assertCount(1, "SELECT count(*) FROM friend_requests WHERE id=? AND status='accepted'", id);
        assertCount(1, "SELECT count(*) FROM friendships");
        assertTrue(incoming("U3").isEmpty());
        assertFriends();
    }

    @Test
    @DisplayName("07. После отказа можно отправить новую заявку")
    void rejectedRequest() throws Exception {
        String id = send("U2", "U3");
        var result = request("POST", "/api/friend-requests/" + id + "/reject", "U3", null, 200);
        assertEquals("rejected", new JSONObject(result).getString("status"));
        assertCount(1, "SELECT count(*) FROM friend_requests WHERE id=? AND status='rejected'", id);
        assertNoFriends("U2", "U3");
        String next = send("U2", "U3");
        assertNotEquals(id, next);
        assertIncoming("U3", next, "U2");
    }

    @Test
    @DisplayName("08. Чужое решение и встречная отправка не меняют исходную заявку")
    void forbiddenDecisionAndReverseRequest() throws Exception {
        String id = send("U2", "U3");
        request("POST", "/api/friend-requests/" + id + "/accept", "U4", null, 403);
        request("POST", "/api/friend-requests", "U3", "{\"recipientId\":\"U2\"}", 409);
        assertPending(id);
        assertIncoming("U3", id, "U2");
        assertNoFriends("U2", "U3");
    }

    @Test
    @DisplayName("09. Повторное чтение списков друзей возвращает те же ID и логины")
    void stableFriends() throws Exception {
        accept("U3", send("U2", "U3"));
        assertFriends();
        assertFriends();
    }

    @Test
    @DisplayName("10. Регистрация без кода и конфликт повторного логина")
    void plainRegistration() throws Exception {
        String body = "{\"login\":\"user6\"}";
        var user = register(body);
        assertEquals("U6", user.getString("id"));
        assertFalse(user.has("inviterId"));
        assertTrue(user.getString("referralCode").matches("[A-Z0-9]{8}"));
        request("POST", "/api/users", null, body, 409);
        assertCount(1, "SELECT count(*) FROM users WHERE login='user6' AND inviter_id IS NULL");
        assertEquals(user.getString("referralCode"), code("U6"));
    }

    @Test
    @DisplayName("11. Каждый пользователь видит только своих приглашённых")
    void personalReferrals() throws Exception {
        register(INVITED);
        assertInvitedUser();
        var other = referrals("U2");
        assertEquals(0, other.getInt("total"));
        assertTrue(other.getJSONArray("users").isEmpty());
    }

    @Test
    @DisplayName("12. Двойное удаление друга сохраняет приглашение")
    void removeTwice() throws Exception {
        register(INVITED);
        accept("U1", send("U6", "U1"));
        assertOnlyUser(friends("U6"), "U1", "user1");
        assertOnlyUser(friends("U1"), "U6", "user6");
        for (int i = 0; i < 2; i++) {
            assertEquals("", request("DELETE", "/api/me/friends/U1", "U6", null, 204));
            assertNoFriends("U1", "U6");
            assertInvitedUser();
        }
    }

    @Test
    @DisplayName("13. Повторы не создают дубликатов, после перезапуска данные сохраняются")
    void retriesAndRestart() throws Exception {
        String ownCode = register(INVITED).getString("referralCode");
        String id = send("U2", "U3");
        assertEquals(id, send("U2", "U3"));
        assertPending(id);
        accept("U3", id);
        accept("U3", id);
        assertCount(1, "SELECT count(*) FROM friendships");
        String pending = send("U4", "U5");

        app.close();
        app = ConnectHubApplication.start(database.settings());

        assertEquals("DEMO0001", code("U1"));
        assertEquals(ownCode, code("U6"));
        assertInvitedUser();
        assertFriends();
        assertIncoming("U5", pending, "U4");
        assertCount(2, "SELECT count(*) FROM friend_requests");
        assertCount(1, "SELECT count(*) FROM friend_requests WHERE id=? AND status='accepted'", id);
        assertCount(1, "SELECT count(*) FROM friendships");
    }

    private JSONObject register(String body) throws Exception {
        return new JSONObject(request("POST", "/api/users", null, body, 200));
    }

    private String code(String user) throws Exception {
        return new JSONObject(request("GET", "/api/me/referral-code", user, null, 200)).getString("referralCode");
    }

    private JSONObject referrals(String user) throws Exception {
        return new JSONObject(request("GET", "/api/me/referrals", user, null, 200));
    }

    private String send(String sender, String recipient) throws Exception {
        String body = new JSONObject().put("recipientId", recipient).toString();
        var result = new JSONObject(request("POST", "/api/friend-requests", sender, body, 200));
        assertEquals("pending", result.getString("status"));
        return result.getString("id");
    }

    private JSONArray incoming(String user) throws Exception {
        return new JSONArray(request("GET", "/api/me/friend-requests/incoming", user, null, 200));
    }

    private void accept(String user, String id) throws Exception {
        var result = request("POST", "/api/friend-requests/" + id + "/accept", user, null, 200);
        assertEquals("accepted", new JSONObject(result).getString("status"));
    }

    private JSONArray friends(String user) throws Exception {
        return new JSONArray(request("GET", "/api/me/friends", user, null, 200));
    }

    private void assertPending(String id) throws Exception {
        assertCount(1, "SELECT count(*) FROM friend_requests");
        assertCount(1, """
                SELECT count(*) FROM friend_requests
                WHERE id=? AND sender_id='U2' AND recipient_id='U3' AND status='pending'
                """, id);
    }

    private void assertIncoming(String user, String id, String sender) throws Exception {
        var list = incoming(user);
        assertEquals(1, list.length());
        var item = list.getJSONObject(0);
        assertEquals(id, item.getString("id"));
        assertEquals(sender, item.getString("senderId"));
        assertEquals("pending", item.getString("status"));
    }

    private void assertInvitedUser() throws Exception {
        var list = referrals("U1");
        assertEquals(1, list.getInt("total"));
        assertOnlyUser(list.getJSONArray("users"), "U6", "user6");
    }

    private void assertNoFriends(String first, String second) throws Exception {
        assertTrue(friends(first).isEmpty());
        assertTrue(friends(second).isEmpty());
        assertCount(0, "SELECT count(*) FROM friendships");
    }

    private void assertFriends() throws Exception {
        assertOnlyUser(friends("U2"), "U3", "user3");
        assertOnlyUser(friends("U3"), "U2", "user2");
    }

    private static void assertOnlyUser(JSONArray list, String id, String login) {
        assertEquals(1, list.length());
        assertEquals(id, list.getJSONObject(0).getString("id"));
        assertEquals(login, list.getJSONObject(0).getString("login"));
    }

    private void assertCount(int expected, String sql, String... params) throws Exception {
        try (var connection = app.database().dataSource().getConnection();
             var statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) statement.setString(i + 1, params[i]);
            try (var rows = statement.executeQuery()) {
                assertTrue(rows.next());
                assertEquals(expected, rows.getInt(1), sql);
            }
        }
    }

    private String request(String method, String path, String user, String body, int expected) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + app.port() + path))
                .timeout(Duration.ofSeconds(15));
        if (user != null) builder.header("X-User-Id", user);
        if (body != null) builder.header("Content-Type", "application/json");
        var payload = body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body);
        var response = HTTP.send(builder.method(method, payload).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(expected, response.statusCode(), method + " " + path);
        return response.body();
    }

    @Test
    @DisplayName("Отправитель отменяет заявку и может отправить новую")
    void cancelsOutgoingRequest() throws Exception {
        String id = send("U2", "U3");
        String path = "/api/friend-requests/" + id + "/cancel";

        request("POST", path, null, null, 401);
        request("POST", path, "U3", null, 403);
        assertCount(1, "SELECT count(*) FROM friend_requests WHERE id=? AND status='pending'", id);

        var response = new JSONObject(request("POST", path, "U2", null, 200));
        assertEquals("cancelled", response.getString("status"));
        assertCount(1, "SELECT count(*) FROM friend_requests WHERE id=? AND status='cancelled'", id);
        assertTrue(incoming("U3").isEmpty());

        request("POST", path, "U2", null, 409);

        String newId = send("U2", "U3");
        assertNotEquals(id, newId);
        assertCount(2, "SELECT count(*) FROM friend_requests");
        assertCount(1, "SELECT count(*) FROM friend_requests WHERE id=? AND status='cancelled'", id);
        assertCount(1, "SELECT count(*) FROM friend_requests WHERE id=? AND status='pending'", newId);
    }
}
