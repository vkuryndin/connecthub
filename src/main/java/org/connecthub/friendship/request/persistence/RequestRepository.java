package org.connecthub.friendship.request.persistence;

import org.connecthub.friendship.dto.IncomingRequest;
import org.connecthub.user.persistence.UserEntity;
import org.hibernate.Session;

import java.util.List;
import java.util.Optional;

/** Репозиторий выполняет запросы в сессии Hibernate, которую передал сервис. */
public final class RequestRepository {
    public boolean recipientExists(Session session, String recipientId) {
        return session.find(UserEntity.class, recipientId) != null;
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
}
