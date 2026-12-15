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
    void publishedOpenApiMatchesAllFifteenContractOperations() throws Exception {
        var jsonMapper = new tools.jackson.databind.json.JsonMapper();
        var yamlMapper = new tools.jackson.dataformat.yaml.YAMLMapper();
        var actual = jsonMapper.readValue(request("GET", "/v3/api-docs", null, null, 200), java.util.Map.class);
        var yaml = yamlMapper.readValue(request("GET", "/v3/api-docs.yaml", null, null, 200), java.util.Map.class);
        var contract = yamlMapper.readValue(request("GET", "/v3/api-docs/contract.yaml", null, null, 200), java.util.Map.class);
        assertEquals(actual, yaml);
        assertEquals(contract.get("paths"), actual.get("paths"));
        assertEquals(15, ((java.util.Map<?, ?>) actual.get("paths")).size());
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
    void validatesReferralCodesBeforeRegistrationWithoutChangingData() throws Exception {
        var known = new JSONObject(request("GET", "/api/referrals/validate?code=DEMO0001", null, null, 200));
        assertTrue(known.getBoolean("valid"));
        assertEquals(1, known.length());
        var unknown = new JSONObject(request("GET", "/api/referrals/validate?code=ZZZZ9999", null, null, 200));
        assertFalse(unknown.getBoolean("valid"));
        assertEquals(1, unknown.length());
        for (String query : java.util.List.of("", "?code=", "?code=ABC123", "?code=demo0001", "?code=DEMO0001%0A")) {
            request("GET", "/api/referrals/validate" + query, null, null, 400);
        }
        assertCount(5, "SELECT count(*) FROM users");
        assertCount(0, "SELECT count(*) FROM users WHERE inviter_id IS NOT NULL");
        var registered = register(INVITED);
        assertEquals("U1", registered.getString("inviterId"));
        assertTrue(new JSONObject(request("GET", "/api/referrals/validate?code=" + registered.getString("referralCode"), null, null, 200)).getBoolean("valid"));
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

    @Test
    void frontendLoginUsesExactExistingLoginWithoutChangingDatabase() throws Exception {
        var demo = new JSONObject(request("POST", "/api/login", null, "{\"login\":\"user1\"}", 200));
        assertEquals("U1", demo.getString("id"));
        assertEquals("user1", demo.getString("login"));
        assertEquals(java.util.Set.of("id", "login"), demo.keySet());
        var registered = register("{\"login\":\"Анна\"}");
        var loggedIn = new JSONObject(request("POST", "/api/login", null, "{\"login\":\"Анна\"}", 200));
        assertEquals(registered.getString("id"), loggedIn.getString("id"));
        assertEquals("Анна", loggedIn.getString("login"));
        request("GET", "/api/me", loggedIn.getString("id"), null, 200);
        request("POST", "/api/login", null, "{\"login\":\"U1\"}", 404);
        request("POST", "/api/login", null, "{\"login\":\"User1\"}", 404);
        request("POST", "/api/login", null, "{\"login\":\"missing\"}", 404);
        request("POST", "/api/login", null, "{\"login\":\"   \"}", 400);
        assertCount(6, "SELECT count(*) FROM users");
    }

    @Test
    void frontendProfileAndExactSearch() throws Exception {
        var user = register(INVITED);
        String id = user.getString("id");
        var profile = new JSONObject(request("GET", "/api/me", id, null, 200));
        assertEquals("user6", profile.getString("login"));
        assertEquals("U1", profile.getString("inviterId"));
        assertEquals("user1", profile.getString("inviterLogin"));
        var match = new JSONArray(request("GET", "/api/users/search?q=user2", id, null, 200)).getJSONObject(0);
        assertEquals("U2", match.getString("id"));
        assertEquals(java.util.Set.of("id", "login"), match.keySet());
        assertEquals(1, new JSONArray(request("GET", "/api/users/search?q=U2", id, null, 200)).length());
        assertTrue(new JSONArray(request("GET", "/api/users/search?q=user6", id, null, 200)).isEmpty());
        assertTrue(new JSONArray(request("GET", "/api/users/search?q=not_found", id, null, 200)).isEmpty());
        request("GET", "/api/users/search?q=", id, null, 400);
        request("GET", "/api/me", "unknown", null, 401);
    }

    @Test
    void searchReportsOnlyCurrentRelationshipsForEachExactMatch() throws Exception {
        String path = "/api/users/search?includeRelationship=true&q=";
        var other = register("{\"login\":\"U2\"}");
        assertTrue(new JSONArray(request("GET", path + "user1", "U1", null, 200)).isEmpty());
        request("GET", path + "user2", null, null, 401);
        request("GET", "/api/users/search?q=U2&includeRelationship=x", "U1", null, 400);
        for (String decision : java.util.List.of("reject", "cancel", "accept")) {
            assertEquals("available", relationship("U1", "user2"));
            String rid = send("U1", "U2");
            assertEquals("incoming", relationship("U2", "U1"));
            var matches = new JSONArray(request("GET", path + "U2", "U1", null, 200));
            assertEquals(2, matches.length());
            assertEquals("U2", matches.getJSONObject(0).getString("id"));
            assertEquals("outgoing", matches.getJSONObject(0).getString("relationship"));
            assertEquals(other.getString("id"), matches.getJSONObject(1).getString("id"));
            assertEquals("available", matches.getJSONObject(1).getString("relationship"));
            request("POST", "/api/friend-requests/" + rid + "/" + decision,
                    decision.equals("cancel") ? "U1" : "U2", null, 200);
        }
        assertEquals("friend", relationship("U1", "user2"));
        assertEquals("friend", relationship("U2", "U1"));
        request("DELETE", "/api/me/friends/U2", "U1", null, 204);
        assertEquals("available", relationship("U1", "user2"));
    }

    private String relationship(String actor, String query) throws Exception {
        String path = "/api/users/search?includeRelationship=true&q=" + query;
        return new JSONArray(request("GET", path, actor, null, 200)).getJSONObject(0).getString("relationship");
    }

    @Test
    void frontendPagesKeepLegacyContractsAndLimitRows() throws Exception {
        register(INVITED);
        register("{\"login\":\"user7\",\"referralCode\":\"DEMO0001\"}");
        var first = page("/api/me/referrals?page=0&size=1", "U1");
        var second = page("/api/me/referrals?page=1&size=1", "U1");
        assertEquals(2, first.getInt("total"));
        assertEquals(1, first.getJSONArray("items").length());
        assertNotEquals(first.getJSONArray("items").getJSONObject(0).getString("id"), second.getJSONArray("items").getJSONObject(0).getString("id"));
        assertEmptyPage("/api/me/referrals", "U1", 2);
        assertEquals(2, new JSONObject(request("GET", "/api/me/referrals", "U1", null, 200)).getJSONArray("users").length());
        String rid = new JSONObject(request("POST", "/api/friend-requests", "U2", "{\"recipientId\":\"U3\"}", 200)).getString("id");
        var incoming = page("/api/me/friend-requests/incoming?page=0&size=1", "U3");
        assertEquals("user2", incoming.getJSONArray("items").getJSONObject(0).getString("senderLogin"));
        assertEmptyPage("/api/me/friend-requests/incoming", "U3", 1);
        assertEmptyPage("/api/me/friend-requests/outgoing", "U2", 1);
        assertEmptyPage("/api/me/friends", "U2", 0);
        var outgoing = page("/api/me/friend-requests/outgoing?page=0&size=1&status=pending", "U2");
        assertEquals("user3", outgoing.getJSONArray("items").getJSONObject(0).getString("recipientLogin"));
        request("POST", "/api/friend-requests/" + rid + "/accept", "U3", null, 200);
        assertEquals(0, page("/api/me/friend-requests/outgoing?status=pending", "U2").getInt("total"));
        assertEquals(1, page("/api/me/friend-requests/outgoing?status=accepted", "U2").getInt("total"));
        assertEquals("U3", page("/api/me/friends?page=0&size=1", "U2").getJSONArray("items").getJSONObject(0).getString("id"));
        assertEmptyPage("/api/me/friends", "U2", 1);
        assertFalse(new JSONArray(request("GET", "/api/me/friends", "U2", null, 200)).isEmpty());
        for (String query : java.util.List.of("page=-1", "size=0", "size=101", "page=x", "page=2147483647&size=100")) {
            request("GET", "/api/me/friends?" + query, "U2", null, 400);
        }
        request("GET", "/api/me/friend-requests/outgoing?status=invalid", "U2", null, 400);
    }

    private void assertEmptyPage(String path, String user, int total) throws Exception {
        var result = page(path + "?page=" + total + "&size=1", user);
        assertEquals(total, result.getInt("total"));
        assertEquals(total, result.getInt("page"));
        assertTrue(result.getJSONArray("items").isEmpty());
    }

    private JSONObject page(String path, String user) throws Exception {
        return new JSONObject(request("GET", path, user, null, 200));
    }
}
