package org.connecthub.friendship.connection;

import org.connecthub.TestDatabase;
import org.connecthub.common.TransactionManager;
import org.connecthub.config.DatabaseConfig;
import org.connecthub.friendship.connection.persistence.FriendshipEntity;
import org.connecthub.friendship.connection.persistence.FriendshipRepository;
import org.connecthub.friendship.FriendRequestStatus;
import org.connecthub.friendship.request.RequestService;
import org.connecthub.friendship.request.persistence.RequestRepository;
import org.connecthub.friendship.request.persistence.FriendRequestEntity;
import org.connecthub.user.dto.UserSummary;
import org.connecthub.user.persistence.UserEntity;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "RUN_INTEGRATION_TESTS", matches = "true")
class FriendshipServiceFriendsTest {
    private static TestDatabase database;
    private static DatabaseConfig config;
    private static TransactionManager transactions;
    private static FriendshipService service;

    @BeforeAll
    static void start() throws Exception {
        database = TestDatabase.open();
        config = new DatabaseConfig(database.settings(),
                List.of(FriendRequestEntity.class, FriendshipEntity.class, UserEntity.class));
        transactions = new TransactionManager(config.sessionFactory());
        service = new FriendshipService(transactions, new FriendshipRepository());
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
    @DisplayName("Друзья видят ID и логин друг друга, у пользователя без друзей список пуст")
    void returnsFriendsForEachParticipant() {
        // Given — U5 и U6 дружат, у U4 нет друзей.
        transactions.execute(session -> {
            session.createNativeMutationQuery("""
                    INSERT INTO users (id, login, referral_code) VALUES ('U6', 'user6', 'DEMO0006')
                    """).executeUpdate();
            session.persist(new FriendshipEntity(new FriendshipEntity.Key("U5", "U6")));
            return null;
        });

        // When — пользователи запрашивают свои списки.
        var friendsOfU5 = service.friends("U5");
        var friendsOfU6 = service.friends("U6");
        var friendsOfU4 = service.friends("U4");

        // Then — дружба видна с обеих сторон, список U4 пуст.
        assertEquals(List.of(new UserSummary("U6", "user6")), friendsOfU5);
        assertEquals(List.of(new UserSummary("U5", "user5")), friendsOfU6);
        assertTrue(friendsOfU4.isEmpty());
    }

    @ParameterizedTest(name = "{0} удаляет {1} из друзей, история сохраняется")
    @CsvSource({"U3, U4", "U2, U1"})
    void removesFriendshipFromEitherSide(String actorId, String friendId) {
        // Given — друзья связаны принятой заявкой и приглашением.
        String requestId = transactions.execute(session -> {
            String id = "accepted-" + actorId;
            session.createNativeMutationQuery("""
                    INSERT INTO friend_requests (id, sender_id, recipient_id, status)
                    VALUES (:id, :sender, :recipient, 'accepted')
                    """)
                    .setParameter("id", id)
                    .setParameter("sender", friendId)
                    .setParameter("recipient", actorId)
                    .executeUpdate();
            session.createNativeMutationQuery("UPDATE users SET inviter_id = :friend WHERE id = :actor")
                    .setParameter("friend", friendId)
                    .setParameter("actor", actorId)
                    .executeUpdate();
            String lowId = actorId.compareTo(friendId) < 0 ? actorId : friendId;
            String highId = lowId.equals(actorId) ? friendId : actorId;
            session.persist(new FriendshipEntity(new FriendshipEntity.Key(lowId, highId)));
            return id;
        });

        // When — участник удаляет друга.
        service.remove(actorId, friendId);

        // Then — дружба исчезает из обоих списков.
        assertTrue(service.friends(actorId).isEmpty());
        assertTrue(service.friends(friendId).isEmpty());

        // When — участник повторяет удаление и снова принимает старую заявку.
        service.remove(actorId, friendId);
        new RequestService(transactions, new RequestRepository(), new FriendshipRepository()).accept(actorId, requestId);

        // Then — дружба не восстановлена, заявка и приглашение сохранены.
        assertTrue(service.friends(actorId).isEmpty());
        assertTrue(service.friends(friendId).isEmpty());
        transactions.execute(session -> {
            assertEquals(FriendRequestStatus.ACCEPTED.value(),
                    session.find(FriendRequestEntity.class, requestId).getStatus());
            assertEquals(friendId, session.find(UserEntity.class, actorId).getInviterId());
            return null;
        });
    }
}
