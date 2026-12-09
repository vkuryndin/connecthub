package org.connecthub.friendship.request.persistence;

import org.connecthub.friendship.dto.IncomingRequest;
import org.hibernate.Session;

import java.util.List;
import java.util.Optional;

/** Репозиторий выполняет запросы в сессии Hibernate, которую передал сервис. */
public final class RequestRepository {
    public boolean recipientExists(Session session, String recipientId) {
        throw new UnsupportedOperationException("RequestRepository.recipientExists");
    }

    public boolean areFriends(Session session, String firstUserId, String secondUserId) {
        throw new UnsupportedOperationException("RequestRepository.areFriends");
    }

    public Optional<FriendRequestEntity> findPendingBetween(Session session, String firstUserId, String secondUserId) {
        throw new UnsupportedOperationException("RequestRepository.findPendingBetween");
    }

    public FriendRequestEntity insertPending(Session session, String senderId, String recipientId) {
        throw new UnsupportedOperationException("RequestRepository.insertPending");
    }

    public List<IncomingRequest> incoming(Session session, String recipientId) {
        throw new UnsupportedOperationException("RequestRepository.incoming");
    }
}
