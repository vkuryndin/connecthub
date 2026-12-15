package org.connecthub.friendship.request.persistence;

import org.connecthub.friendship.dto.IncomingRequestDetails;
import org.connecthub.friendship.dto.OutgoingRequestDetails;

import org.connecthub.common.Page;
import org.connecthub.common.PageQuery;
import org.connecthub.common.PageRequest;

import jakarta.persistence.LockModeType;
import org.connecthub.friendship.UserPair;
import static org.connecthub.friendship.FriendRequestStatus.PENDING;
import org.connecthub.friendship.dto.IncomingRequest;
import org.connecthub.user.persistence.UserEntity;
import org.hibernate.Session;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.connecthub.friendship.dto.OutgoingRequest;

/** Репозиторий выполняет запросы в сессии Hibernate, которую передал сервис. */
public final class RequestRepository {
    /** Блокируем участников в одном порядке для обоих направлений до проверки и вставки заявки. */
    public boolean lockParticipants(Session session, String senderId, String recipientId) {
        return session.createSelectionQuery("""
                        from UserEntity u where u.id in (:sender, :recipient) order by u.id
                        """, UserEntity.class)
                .setParameter("sender", senderId)
                .setParameter("recipient", recipientId)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList().size() == 2;
    }

    /**
     * Ищет заявку по идентификатору и блокирует найденную строку до конца транзакции.
     */
    public Optional<FriendRequestEntity> findRequestForDecision(Session session, String requestId) {
        return Optional.ofNullable(
                session.find(FriendRequestEntity.class, requestId, LockModeType.PESSIMISTIC_WRITE));
    }

    public Optional<FriendRequestEntity> findPendingBetween(
            Session session, String firstUserId, String secondUserId) {
        var pair = UserPair.of(firstUserId, secondUserId);
        return session.createSelectionQuery("""
                        from FriendRequestEntity r
                        where r.status = '%s'
                          and least(r.senderId, r.recipientId) = :lowId
                          and greatest(r.senderId, r.recipientId) = :highId
                        """.formatted(PENDING.value()), FriendRequestEntity.class)
                .setParameter("lowId", pair.low())
                .setParameter("highId", pair.high())
                .uniqueResultOptional();
    }

    public FriendRequestEntity insertPending(Session session, String senderId, String recipientId) {
        var request = new FriendRequestEntity(senderId, recipientId, PENDING.value());
        session.persist(request);
        session.flush();
        return request;
    }

    public List<IncomingRequest> incoming(Session session, String recipientId) {
        return session.createSelectionQuery("""
                        select new org.connecthub.friendship.dto.IncomingRequest(r.id, r.senderId)
                        from FriendRequestEntity r
                        where r.recipientId = :recipientId
                          and r.status = '%s'
                        """.formatted(PENDING.value()), IncomingRequest.class)
                .setParameter("recipientId", recipientId)
                .getResultList();
    }

    public List<OutgoingRequest> outgoing(Session session, String senderId) {
        return session.createSelectionQuery("""
                    select new org.connecthub.friendship.dto.OutgoingRequest(
                        r.id, r.recipientId, r.status)
                    from FriendRequestEntity r
                    where r.senderId = :senderId
                    """, OutgoingRequest.class)
                .setParameter("senderId", senderId)
                .getResultList();
    }

    public Page<IncomingRequestDetails> incoming(Session session, String recipientId, PageRequest page) {
        return PageQuery.fetch(session, page, """
                select r.id, r.sender_id, u.login, r.status
                from friend_requests r left join users u on u.id = r.sender_id
                where r.recipient_id = :actorId and r.status = 'pending'
                """, Map.of("actorId", recipientId),
                row -> new IncomingRequestDetails(row.get("id", String.class), row.get("sender_id", String.class),
                        row.get("login", String.class), row.get("status", String.class)));
    }

    public Page<OutgoingRequestDetails> outgoing(Session session, String senderId, PageRequest page, String status) {
        String sql = """
                select r.id, r.recipient_id, u.login, r.status
                from friend_requests r left join users u on u.id = r.recipient_id
                where r.sender_id = :actorId
                """;
        var parameters = Map.of("actorId", senderId);
        if (status != null) {
            sql += " and r.status = :status";
            parameters = Map.of("actorId", senderId, "status", status);
        }
        return PageQuery.fetch(session, page, sql, parameters,
                row -> new OutgoingRequestDetails(row.get("id", String.class), row.get("recipient_id", String.class),
                        row.get("login", String.class), row.get("status", String.class)));
    }
}
