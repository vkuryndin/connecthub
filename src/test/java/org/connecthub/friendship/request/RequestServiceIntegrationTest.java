package org.connecthub.friendship.request;

import org.connecthub.TestDatabase;
import org.connecthub.common.exception.ServiceFailure;
import org.connecthub.config.DatabaseConfig;
import org.connecthub.friendship.connection.persistence.FriendshipEntity;
import org.connecthub.friendship.dto.FriendRequestInput;
import org.connecthub.friendship.dto.IncomingRequest;
import org.connecthub.friendship.request.persistence.FriendRequestEntity;
import org.connecthub.friendship.request.persistence.RequestRepository;
import org.connecthub.user.persistence.UserEntity;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "RUN_INTEGRATION_TESTS", matches = "true")
class RequestServiceIntegrationTest {
    private static TestDatabase testDatabase;
    private static DatabaseConfig database;
    private static RequestService requests;

    @BeforeAll
    static void start() throws Exception {
        testDatabase = TestDatabase.open();
        database = new DatabaseConfig(testDatabase.settings(),
                List.of(UserEntity.class, FriendRequestEntity.class, FriendshipEntity.class));
        requests = new RequestService(database.transactions(), new RequestRepository());
    }

    @AfterAll
    static void stop() throws Exception {
        try {
            if (database != null) {
                database.close();
            }
        } finally {
            if (testDatabase != null) {
                testDatabase.close();
            }
        }
    }

    @BeforeEach
    void clearSocialData() {
        database.transactions().execute(session -> {
            session.createMutationQuery("delete from FriendRequestEntity").executeUpdate();
            session.createMutationQuery("delete from FriendshipEntity").executeUpdate();
            return null;
        });
    }

    @Test
    void sendsPendingRequestAndReusesItsIdOnRepeat() {
        var sent = requests.send("U2", new FriendRequestInput("U3"));
        var repeated = requests.send("U2", new FriendRequestInput("U3"));

        assertNotNull(sent.id());
        assertEquals("pending", sent.status());
        assertEquals(sent, repeated);
        assertEquals(List.of(new StoredRequest(sent.id(), "U2", "U3", "pending")),
                storedRequests());
        assertEquals(0L, friendshipCount());
    }

    @Test
    void rejectsSelfRequestAndUnknownRecipientWithoutSavingAnything() {
        var selfRequest = assertThrows(ServiceFailure.class,
                () -> requests.send("U2", new FriendRequestInput("U2")));
        var unknownRecipient = assertThrows(ServiceFailure.class,
                () -> requests.send("U2", new FriendRequestInput("U999999")));

        assertEquals(ServiceFailure.Reason.INVALID_INPUT, selfRequest.reason());
        assertEquals(ServiceFailure.Reason.NOT_FOUND, unknownRecipient.reason());
        assertTrue(storedRequests().isEmpty());
    }

    @Test
    void rejectsReverseRequestAndKeepsOriginalPending() {
        var sent = requests.send("U2", new FriendRequestInput("U3"));

        var failure = assertThrows(ServiceFailure.class,
                () -> requests.send("U3", new FriendRequestInput("U2")));

        assertEquals(ServiceFailure.Reason.CONFLICT, failure.reason());
        assertEquals(List.of(new StoredRequest(sent.id(), "U2", "U3", "pending")),
                storedRequests());
    }

    @Test
    void rejectsRequestsBetweenExistingFriendsInBothDirections() {
        database.transactions().execute(session -> {
            session.persist(new FriendshipEntity(new FriendshipEntity.Key("U2", "U3")));
            return null;
        });

        var forward = assertThrows(ServiceFailure.class,
                () -> requests.send("U2", new FriendRequestInput("U3")));
        var reverse = assertThrows(ServiceFailure.class,
                () -> requests.send("U3", new FriendRequestInput("U2")));

        assertEquals(ServiceFailure.Reason.CONFLICT, forward.reason());
        assertEquals(ServiceFailure.Reason.CONFLICT, reverse.reason());
        assertTrue(storedRequests().isEmpty());
        assertEquals(1L, friendshipCount());
    }

    @Test
    void createsNewRequestAfterRejectionAndKeepsHistory() {
        var first = requests.send("U2", new FriendRequestInput("U3"));
        changeStatus(first.id(), "rejected");

        var second = requests.send("U2", new FriendRequestInput("U3"));

        assertNotEquals(first.id(), second.id());
        var saved = storedRequests();
        assertEquals(2, saved.size());
        assertTrue(saved.contains(new StoredRequest(first.id(), "U2", "U3", "rejected")));
        assertTrue(saved.contains(new StoredRequest(second.id(), "U2", "U3", "pending")));
    }

    @Test
    void returnsOnlyPendingRequestsAddressedToCurrentUser() {
        var incoming = requests.send("U2", new FriendRequestInput("U3"));
        var rejected = requests.send("U5", new FriendRequestInput("U3"));
        changeStatus(rejected.id(), "rejected");
        requests.send("U3", new FriendRequestInput("U4"));

        var result = requests.incoming("U3");

        assertEquals(List.of(new IncomingRequest(incoming.id(), "U2")), result);
        assertEquals("pending", result.get(0).status());
        assertTrue(requests.incoming("U2").isEmpty());
    }

    private void changeStatus(String requestId, String status) {
        database.transactions().execute(session -> {
            session.find(FriendRequestEntity.class, requestId).setStatus(status);
            return null;
        });
    }

    private List<StoredRequest> storedRequests() {
        return database.transactions().execute(session ->
                session.createSelectionQuery("from FriendRequestEntity", FriendRequestEntity.class)
                        .getResultList()
                        .stream()
                        .map(row -> new StoredRequest(
                                row.getId(), row.getSenderId(), row.getRecipientId(), row.getStatus()))
                        .toList());
    }

    private long friendshipCount() {
        return database.transactions().execute(session ->
                session.createSelectionQuery("select count(f) from FriendshipEntity f", Long.class)
                        .getSingleResult());
    }

    private record StoredRequest(String id, String senderId, String recipientId, String status) {
    }
}
