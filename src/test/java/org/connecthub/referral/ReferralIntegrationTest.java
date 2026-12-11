package org.connecthub.referral;

import io.javalin.config.JavalinConfig;
import org.connecthub.ConnectHubApplication;
import org.connecthub.TestDatabase;
import org.connecthub.common.TransactionManager;
import org.connecthub.common.exception.ServiceFailure;
import org.connecthub.config.ApplicationModule;
import org.connecthub.config.RequestValidator;
import org.connecthub.referral.dto.InvitedUsers;
import org.connecthub.referral.dto.ReferralCode;
import org.connecthub.referral.persistence.ReferralRepository;
import org.connecthub.user.dto.UserSummary;
import org.connecthub.user.persistence.UserEntity;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Интеграционные тесты реферального репозитория и сервиса.
 *
 * Проверяет работу с PostgresSQL, неизменность реферальных данных
 * и независимость реферальных связей от дружеских отношений.
 * Использует изолированную тестовую схему базы данных.
 */
@EnabledIfEnvironmentVariable(
        named = "RUN_INTEGRATION_TESTS",
        matches = "true")
class ReferralIntegrationTest {

    private static TestDatabase database;
    private static ConnectHubApplication app;
    private static TransactionManager transactions;
    private static ReferralRepository repository;
    private static ReferralService service;

    @BeforeAll
    static void start() throws Exception {
        database = TestDatabase.open();
        app = ConnectHubApplication.start(
                database.settings(),
                List.of(new ReferralTestModule()));

        transactions = app.database().transactions();
        repository = new ReferralRepository();
        service = new ReferralService(transactions, repository);

        prepareTestData();
    }

    /**
     * Создаёт тестовые данные в изолированной схеме PostgreSQL.
     * Не зависит от реализации сервиса регистрации.
     */
    private static void prepareTestData() {
        transactions.execute(session -> {
            session.persist(new UserEntity(
                    "referral-test-first", "TEST0001", "U1"));

            session.persist(new UserEntity(
                    "referral-test-second", "TEST0002", "U1"));

            session.persist(new UserEntity(
                    "referral-test-other", "TEST0003", "U2"));

            session.persist(new UserEntity(
                    "referral-test-independent", "TEST0004", null));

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

    @Test
    void returnsExistingReferralCode() {
        assertEquals(
                new ReferralCode("DEMO0001"),
                service.referralCode("U1"));
    }

    @Test
    void returnsSameCodeOnRepeatedRequests() {
        var first = service.referralCode("U1");
        var second = service.referralCode("U1");

        assertEquals(first, second);
        assertEquals("DEMO0001", second.referralCode());
    }

    @Test
    void returnsEmptyOptionalForUnknownUser() {
        Optional<String> result = transactions.execute(session ->
                repository.findCode(session, "unknown-user"));

        assertTrue(result.isEmpty());
    }

    @Test
    void rejectsUnknownUserWhenReadingCode() {
        var failure = assertThrows(ServiceFailure.class,
                () -> service.referralCode("unknown-user"));

        assertEquals(
                ServiceFailure.Reason.NOT_FOUND,
                failure.reason());
    }

    @Test
    void returnsOnlyOwnInvitedUsers() {
        InvitedUsers result = service.referrals("U1");

        assertEquals(2, result.total());

        assertEquals(
                List.of("referral-test-first", "referral-test-second"),
                result.users().stream()
                        .map(UserSummary::login)
                        .sorted()
                        .toList());

        assertTrue(result.users().stream()
                .allMatch(user ->
                        user.id() != null && !user.id().isBlank()));
    }

    @Test
    void isolatesInvitationsBetweenUsers() {
        InvitedUsers result = service.referrals("U2");

        assertEquals(1, result.total());

        assertEquals(
                "referral-test-other",
                result.users().get(0).login());
    }

    @Test
    void returnsEmptyListWhenUserHasNoInvitations() {
        InvitedUsers result = service.referrals("U3");

        assertTrue(result.users().isEmpty());
        assertEquals(0, result.total());
    }

    @Test
    void totalMatchesReturnedUsers() {
        InvitedUsers result = service.referrals("U1");

        assertEquals(result.users().size(), result.total());
    }

    @Test
    void treatsInjectionAttemptAsParameter() {
        String maliciousId = "U1' OR '1'='1";

        Optional<String> code = transactions.execute(session ->
                repository.findCode(session, maliciousId));

        List<UserSummary> users = transactions.execute(session ->
                repository.findInvitedUsers(session, maliciousId));

        assertTrue(code.isEmpty());
        assertTrue(users.isEmpty());
    }

    @Test
    void returnsOnlyDirectInvitations() {
        String inviterId = transactions.execute(session -> {
            var user = new UserEntity(
                    "referral-chain-root", "CHAIN001", null);
            session.persist(user);
            session.flush();
            return user.getId();
        });

        String invitedId = transactions.execute(session -> {
            var user = new UserEntity(
                    "referral-chain-child", "CHAIN002", inviterId);
            session.persist(user);
            session.flush();
            return user.getId();
        });

        transactions.execute(session -> {
            session.persist(new UserEntity(
                    "referral-chain-grandchild", "CHAIN003", invitedId));
            return null;
        });

        InvitedUsers result = service.referrals(inviterId);

        assertEquals(1, result.total());
        assertEquals(
                List.of(new UserSummary(invitedId, "referral-chain-child")),
                result.users());
    }

    @Test
    void readingReferralsDoesNotModifyUserData() {
        var before = transactions.execute(session ->
                session.createSelectionQuery("""
                        SELECT u.id, u.login, u.referralCode, u.inviterId
                        FROM UserEntity u
                        ORDER BY u.id
                        """, Object[].class).getResultList());

        service.referralCode("U1");
        service.referrals("U1");

        var after = transactions.execute(session ->
                session.createSelectionQuery("""
                        SELECT u.id, u.login, u.referralCode, u.inviterId
                        FROM UserEntity u
                        ORDER BY u.id
                        """, Object[].class).getResultList());

        assertEquals(before.size(), after.size());

        for (int i = 0; i < before.size(); i++) {
            assertArrayEquals(before.get(i), after.get(i));
        }
    }

    @Test
    void friendshipChangesDoNotAffectReferrals() {
        String inviterId = transactions.execute(session -> {
            var user = new UserEntity(
                    "referral-friend-root", "FRND0001", null);
            session.persist(user);
            session.flush();
            return user.getId();
        });

        String invitedId = transactions.execute(session -> {
            var user = new UserEntity(
                    "referral-friend-child", "FRND0002", inviterId);
            session.persist(user);
            session.flush();
            return user.getId();
        });

        String low = inviterId.compareTo(invitedId) < 0
                ? inviterId : invitedId;
        String high = inviterId.compareTo(invitedId) < 0
                ? invitedId : inviterId;

        InvitedUsers before = service.referrals(inviterId);
        ReferralCode codeBefore = service.referralCode(inviterId);

        assertEquals(1, before.total());

        transactions.execute(session -> {
            int inserted = session.createNativeMutationQuery("""
                            INSERT INTO friendships (user_low_id, user_high_id)
                            VALUES (:low, :high)
                            """)
                    .setParameter("low", low)
                    .setParameter("high", high)
                    .executeUpdate();

            assertEquals(1, inserted);
            return null;
        });

        assertEquals(before, service.referrals(inviterId));
        assertEquals(codeBefore, service.referralCode(inviterId));

        transactions.execute(session -> {
            int deleted = session.createNativeMutationQuery("""
                            DELETE FROM friendships
                            WHERE user_low_id = :low AND user_high_id = :high
                            """)
                    .setParameter("low", low)
                    .setParameter("high", high)
                    .executeUpdate();

            assertEquals(1, deleted);
            return null;
        });

        assertEquals(before, service.referrals(inviterId));
        assertEquals(codeBefore, service.referralCode(inviterId));
    }

    /**
     * Тестовый модуль регистрирует только необходимую сущность.
     * Не подключается к основному приложению.
     */
    private static final class ReferralTestModule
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
            // HTTP-маршруты проверяются отдельными тестами.
        }

        @Override
        public Map<String, Map<String, Object>> openApiPaths() {
            return Map.of();
        }
    }
}
