package org.connecthub.friendship.request.persistence;

import jakarta.persistence.LockModeType;
import org.connecthub.friendship.dto.IncomingRequest;
import org.connecthub.user.persistence.UserEntity;
import org.hibernate.Session;

import java.util.List;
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

    public boolean areFriends(Session session, String firstUserId, String secondUserId) {
        return session.createSelectionQuery("""
                        select count(f)
                        from FriendshipEntity f
                        where (f.id.userLowId = :firstId and f.id.userHighId = :secondId)
                           or (f.id.userLowId = :secondId and f.id.userHighId = :firstId)
                        """, Long.class)
                .setParameter("firstId", firstUserId)
                .setParameter("secondId", secondUserId)
                .getSingleResult() > 0;
    }

    public Optional<FriendRequestEntity> findPendingBetween(
            Session session, String firstUserId, String secondUserId) {
        return session.createSelectionQuery("""
                        from FriendRequestEntity r
                        where r.status = 'pending'
                          and ((r.senderId = :firstId and r.recipientId = :secondId)
                            or (r.senderId = :secondId and r.recipientId = :firstId))
                        """, FriendRequestEntity.class)
                .setParameter("firstId", firstUserId)
                .setParameter("secondId", secondUserId)
                .uniqueResultOptional();
    }

    public FriendRequestEntity insertPending(Session session, String senderId, String recipientId) {
        var request = new FriendRequestEntity(senderId, recipientId, "pending");
        session.persist(request);
        session.flush();
        return request;
    }

    public List<IncomingRequest> incoming(Session session, String recipientId) {
        return session.createSelectionQuery("""
                        select new org.connecthub.friendship.dto.IncomingRequest(r.id, r.senderId)
                        from FriendRequestEntity r
                        where r.recipientId = :recipientId
                          and r.status = 'pending'
                        """, IncomingRequest.class)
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
}
