package org.connecthub.friendship.request;

import org.connecthub.TestDatabase;
import org.connecthub.friendship.connection.persistence.FriendshipRepository;
import org.connecthub.common.exception.ServiceFailure;
import org.connecthub.config.DatabaseConfig;
import org.connecthub.friendship.connection.persistence.FriendshipEntity;
import org.connecthub.friendship.dto.FriendRequestInput;
import org.connecthub.friendship.dto.IncomingRequest;
import org.connecthub.friendship.dto.OutgoingRequest;
import org.connecthub.friendship.request.persistence.FriendRequestEntity;
import org.connecthub.friendship.request.persistence.RequestRepository;
import org.connecthub.user.persistence.UserEntity;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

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
        requests = new RequestService(database.transactions(), new RequestRepository(), new FriendshipRepository());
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
    void simultaneousAcceptsCreateExactlyOneFriendship() throws Exception {
        String id = requests.send("U2", new FriendRequestInput("U3")).id();
        assertEquals(List.of("accepted", "accepted"), decideTogether(id, "accept", "accept"));
        assertEquals(1L, friendshipCount());
        assertEquals("accepted", storedRequests().get(0).status());
    }

    @Test
    void concurrentAcceptAndRejectHaveOneWinner() throws Exception {
        assertCompetingDecisions("reject", "rejected");
    }

    @Test
    void concurrentAcceptAndCancelHaveOneWinner() throws Exception {
        assertCompetingDecisions("cancel", "cancelled");
    }

    private void assertCompetingDecisions(String operation, String finalStatus) throws Exception {
        String id = requests.send("U2", new FriendRequestInput("U3")).id();
        var outcomes = decideTogether(id, "accept", operation);
        assertEquals(1L, outcomes.stream().filter("conflict"::equals).count(), outcomes.toString());
        String stored = storedRequests().get(0).status();
        assertTrue(stored.equals("accepted") || stored.equals(finalStatus));
        assertTrue(outcomes.contains(stored));
        assertEquals(stored.equals("accepted") ? 1L : 0L, friendshipCount());
    }

    private List<String> decideTogether(String id, String first, String second) throws Exception {
        var gate = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var left = executor.submit(() -> decide(gate, first, id));
            var right = executor.submit(() -> decide(gate, second, id));
            return List.of(left.get(20, TimeUnit.SECONDS), right.get(20, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }
    }

    private String decide(CyclicBarrier gate, String action, String id) throws Exception {
        gate.await(5, TimeUnit.SECONDS);
        try {
            return switch (action) {
                case "accept" -> { requests.accept("U3", id); yield "accepted"; }
                case "reject" -> { requests.reject("U3", id); yield "rejected"; }
                case "cancel" -> { requests.cancel("U2", id); yield "cancelled"; }
                default -> throw new AssertionError(action);
            };
        } catch (ServiceFailure failure) {
            assertEquals(ServiceFailure.Reason.CONFLICT, failure.reason());
            return "conflict";
        }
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
    void simultaneousRetriesReturnTheSamePendingId() throws Exception {
        var responses = sendTogether("U2", "U3");
        var saved = storedRequests();
        assertEquals(1, saved.size());
        assertEquals(List.of(saved.get(0).id(), saved.get(0).id()), responses);
    }

    @Test
    void simultaneousOppositeRequestsCreateOnePendingAndOneConflict() throws Exception {
        var responses = sendTogether("U3", "U2");
        var saved = storedRequests();
        assertEquals(1, saved.size());
        var pending = saved.get(0);
        assertEquals("pending", pending.status());
        var expected = pending.senderId().equals("U2")
                ? List.of(pending.id(), "CONFLICT")
                : List.of("CONFLICT", pending.id());
        assertEquals(expected, responses);
    }

    private List<String> sendTogether(String secondSender, String secondRecipient) throws Exception {
        var start = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var first = pool.submit(() -> sendAfterBarrier(start, "U2", "U3"));
            var second = pool.submit(() -> sendAfterBarrier(start, secondSender, secondRecipient));
            return List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }

    private String sendAfterBarrier(CyclicBarrier start, String sender, String recipient) throws Exception {
        start.await(5, TimeUnit.SECONDS);
        try {
            return requests.send(sender, new FriendRequestInput(recipient)).id();
        } catch (ServiceFailure failure) {
            return failure.reason().name();
        }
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

    @Test
    void listsOnlyOwnOutgoingRequestsWithTheirCurrentStatuses() {
        var pending = requests.send("U2", new FriendRequestInput("U3"));
        requests.send("U4", new FriendRequestInput("U2"));

        String rejectedId = database.transactions().execute(session -> {
            var rejected = new FriendRequestEntity("U2", "U5", "rejected");
            session.persist(rejected);
            session.flush();
            return rejected.getId();
        });

        var outgoing = requests.outgoing("U2");
        assertEquals(2, outgoing.size());
        assertTrue(outgoing.contains(new OutgoingRequest(pending.id(), "U3", "pending")));
        assertTrue(outgoing.contains(new OutgoingRequest(rejectedId, "U5", "rejected")));
        assertTrue(requests.outgoing("U1").isEmpty());
    }
}
