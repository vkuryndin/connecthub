package org.connecthub.friendship.connection;

import org.connecthub.TestDatabase;
import org.connecthub.common.TransactionManager;
import org.connecthub.config.DatabaseConfig;
import org.connecthub.friendship.connection.persistence.FriendshipEntity;
import org.connecthub.friendship.connection.persistence.FriendshipRepository;
import org.connecthub.friendship.request.persistence.FriendRequestEntity;
import org.connecthub.user.dto.UserSummary;
import org.connecthub.user.persistence.UserEntity;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "RUN_INTEGRATION_TESTS", matches = "true")
class FriendshipRepositoryFriendsTest {
    private static TestDatabase database;
    private static DatabaseConfig config;
    private static TransactionManager transactions;
    private static FriendshipRepository repository;

    @BeforeAll
    static void start() throws Exception {
        database = TestDatabase.open();
        config = new DatabaseConfig(database.settings(), List.of(FriendRequestEntity.class, FriendshipEntity.class, UserEntity.class));
        transactions = new TransactionManager(config.sessionFactory());
        repository = new FriendshipRepository();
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
    @DisplayName("Список друзей учитывает обе стороны записи о дружбе")
    void returnsFriendsFromBothSides() {
        // Given — U2 дружит с U1 и U3.
        transactions.execute(session -> {
            repository.insert(session, "U1", "U2");
            repository.insert(session, "U2", "U3");
            return null;
        });

        // When — каждый из трёх пользователей запрашивает список друзей.
        var friendsOfU1 = listFriends("U1");
        var friendsOfU2 = listFriends("U2");
        var friendsOfU3 = listFriends("U3");

        // Then — связи видны с обеих сторон, в ответе есть ID и логины.
        assertEquals(List.of(new UserSummary("U2", "user2")), friendsOfU1);
        assertEquals(List.of(new UserSummary("U1", "user1"),
                new UserSummary("U3", "user3")), friendsOfU2);
        assertEquals(List.of(new UserSummary("U2", "user2")), friendsOfU3);
    }

    @Test
    @DisplayName("Пользователь без друзей получает пустой список")
    void returnsEmptyListForUserWithoutFriends() {
        // Given — у пользователя U5 нет записей о дружбе.
        String userId = "U5";

        // When — пользователь запрашивает список друзей.
        var friends = listFriends(userId);

        // Then — список пуст.
        assertTrue(friends.isEmpty());
    }

    @Test
    @DisplayName("Принятая заявка без действующей дружбы не попадает в список друзей")
    void excludesAcceptedRequestWithoutFriendship() {
        // Given — заявка от U4 к U5 принята, записи о дружбе нет.
        transactions.execute(session -> {
            session.createNativeMutationQuery("""
                    INSERT INTO friend_requests (sender_id, recipient_id, status)
                    VALUES ('U4', 'U5', 'accepted')
                    """).executeUpdate();
            return null;
        });

        // When — оба пользователя запрашивают списки друзей.
        var friendsOfU4 = listFriends("U4");
        var friendsOfU5 = listFriends("U5");

        // Then — оба списка пусты.
        assertTrue(friendsOfU4.isEmpty());
        assertTrue(friendsOfU5.isEmpty());
    }

    private List<UserSummary> listFriends(String userId) {
        return transactions.execute(session -> repository.friends(session, userId));
    }
}
