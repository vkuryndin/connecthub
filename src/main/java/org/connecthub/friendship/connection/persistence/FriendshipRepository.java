package org.connecthub.friendship.connection.persistence;

import org.connecthub.friendship.request.persistence.FriendRequestEntity;
import org.connecthub.user.dto.UserSummary;
import org.hibernate.Session;

import java.util.List;
import java.util.Optional;

/** Репозиторий выполняет запросы в сессии Hibernate, которую передал сервис. */
public final class FriendshipRepository {
    public Optional<FriendRequestEntity> findRequestForDecision(Session session, String requestId) {
        throw new UnsupportedOperationException("FriendshipRepository.findRequestForDecision");
    }

    public void insert(Session session, String userLowId, String userHighId) {
        throw new UnsupportedOperationException("FriendshipRepository.insert");
    }

    public List<UserSummary> friends(Session session, String userId) {
        throw new UnsupportedOperationException("FriendshipRepository.friends");
    }

    public void remove(Session session, String userLowId, String userHighId) {
        throw new UnsupportedOperationException("FriendshipRepository.remove");
    }
}
