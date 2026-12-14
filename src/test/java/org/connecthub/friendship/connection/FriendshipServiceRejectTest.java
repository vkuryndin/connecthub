package org.connecthub.friendship.connection;

import org.connecthub.TestDatabase;
import org.connecthub.common.TransactionManager;
import org.connecthub.common.exception.ServiceFailure;
import org.connecthub.config.DatabaseConfig;
import org.connecthub.friendship.connection.persistence.FriendshipEntity;
import org.connecthub.friendship.connection.persistence.FriendshipRepository;
import org.connecthub.friendship.FriendRequestStatus;
import org.connecthub.friendship.request.RequestService;
import org.connecthub.friendship.request.persistence.RequestRepository;
import org.connecthub.friendship.request.persistence.FriendRequestEntity;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.sql.SQLException;
import java.util.List;

import static org.connecthub.friendship.FriendRequestStatus.PENDING;
import static org.connecthub.friendship.FriendRequestStatus.REJECTED;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "RUN_INTEGRATION_TESTS", matches = "true")
class FriendshipServiceRejectTest {
    private static TestDatabase database;
    private static DatabaseConfig config;
    private static TransactionManager transactions;
    private static RequestService service;

    @BeforeAll
    static void start() throws Exception {
        database = TestDatabase.open();
        config = new DatabaseConfig(database.settings(), List.of(FriendRequestEntity.class, FriendshipEntity.class));
        transactions = new TransactionManager(config.sessionFactory());
        service = new RequestService(transactions, new RequestRepository(), new FriendshipRepository());
    }

    @AfterAll
    static void stop() throws Exception {
        try {
            if (config != null) {
                config.close();
            }
        } finally {
            if (database != null) {
                database.close();
            }
        }
    }

    @Test
    @DisplayName("Получатель отклоняет открытую заявку, дружба не создаётся")
    void rejectsPendingRequest() throws SQLException {
        // Given — открытая заявка от U2 к U3.
        String requestId = insertRequest("U2", "U3", PENDING);

        // When — получатель отклоняет заявку.
        service.reject("U3", requestId);

        // Then — статус сохранён, таблица дружбы пуста.
        assertState(requestId, REJECTED);
    }

    @Test
    @DisplayName("Повторное отклонение уже отклонённой заявки завершается успешно")
    void rejectsAgain() throws SQLException {
        // Given — ранее отклонённая заявка от U2 к U3.
        String requestId = insertRequest("U2", "U3", REJECTED);

        // When — получатель повторяет отклонение.
        assertDoesNotThrow(() -> service.reject("U3", requestId));

        // Then — статус сохранён, дружба не создана.
        assertState(requestId, REJECTED);
    }

    @Test
    @DisplayName("Отправитель и посторонний пользователь не могут отклонить заявку")
    void rejectsDecisionFromNonRecipients() throws SQLException {
        // Given — открытая заявка от U4 к U5.
        String requestId = insertRequest("U4", "U5", PENDING);

        // When — отправитель и посторонний пытаются отклонить заявку.
        var senderFailure = assertThrows(ServiceFailure.class, () -> service.reject("U4", requestId));
        var otherFailure = assertThrows(ServiceFailure.class, () -> service.reject("U1", requestId));

        // Then — обоим отказано, заявка остаётся открытой.
        assertEquals(ServiceFailure.Reason.FORBIDDEN, senderFailure.reason());
        assertEquals(ServiceFailure.Reason.FORBIDDEN, otherFailure.reason());
        assertState(requestId, PENDING);
    }

    @Test
    @DisplayName("Отклонение отсутствующей заявки возвращает ошибку NOT_FOUND")
    void cannotRejectMissingRequest() {
        // Given — заявки с указанным ID нет.
        String requestId = "missing-request";

        // When — пользователь пытается отклонить заявку.
        var failure = assertThrows(ServiceFailure.class, () -> service.reject("U3", requestId));

        // Then — сервис сообщает, что заявка не найдена.
        assertEquals(ServiceFailure.Reason.NOT_FOUND, failure.reason());
    }

    @ParameterizedTest(name = "Получатель не может отклонить заявку со статусом {0}")
    @EnumSource(value = FriendRequestStatus.class, names = {"ACCEPTED", "CANCELLED"})
    void cannotRejectClosedRequest(FriendRequestStatus status) throws SQLException {
        // Given — принятая или отменённая заявка от U1 к U2.
        String requestId = insertRequest("U1", "U2", status);

        // When — получатель пытается отклонить заявку.
        var failure = assertThrows(ServiceFailure.class, () -> service.reject("U2", requestId));

        // Then — сервис сообщает о конфликте и сохраняет исходный статус.
        assertEquals(ServiceFailure.Reason.CONFLICT, failure.reason());
        assertState(requestId, status);
    }

    private static String insertRequest(String senderId, String recipientId, FriendRequestStatus status)
            throws SQLException {
        try (var connection = config.dataSource().getConnection();
             var statement = connection.prepareStatement("""
                     INSERT INTO friend_requests (sender_id, recipient_id, status)
                     VALUES (?, ?, ?) RETURNING id
                     """)) {
            statement.setString(1, senderId);
            statement.setString(2, recipientId);
            statement.setString(3, status.value());
            try (var result = statement.executeQuery()) {
                assertTrue(result.next());
                return result.getString("id");
            }
        }
    }

    private static void assertState(String requestId, FriendRequestStatus status) {
        transactions.execute(session -> {
            assertEquals(status.value(), session.find(FriendRequestEntity.class, requestId).getStatus());
            assertEquals(0L, session.createSelectionQuery("select count(*) from FriendshipEntity", Long.class)
                    .getSingleResult());
            return null;
        });
    }
}
