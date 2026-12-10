package org.connecthub.friendship.connection.persistence;

import jakarta.persistence.LockModeType;
import org.connecthub.friendship.request.persistence.FriendRequestEntity;
import org.connecthub.user.dto.UserSummary;
import org.hibernate.Session;

import java.util.List;
import java.util.Optional;

/** Репозиторий выполняет запросы в сессии Hibernate, которую передал сервис. */
public final class FriendshipRepository {
    /**
     * Ищет заявку по идентификатору и блокирует найденную строку до конца транзакции.
     */
    public Optional<FriendRequestEntity> findRequestForDecision(Session session, String requestId) {
        return Optional.ofNullable(
                session.find(FriendRequestEntity.class, requestId, LockModeType.PESSIMISTIC_WRITE));
    }

    /**
     * Добавляет одну запись дружбы. Идентификаторы должны быть переданы
     * в порядке возрастания по правилам сравнения PostgreSQL COLLATE "C".
     */
    public void insert(Session session, String userLowId, String userHighId) {
        session.persist(new FriendshipEntity(new FriendshipEntity.Key(userLowId, userHighId)));
    }

    public List<UserSummary> friends(Session session, String userId) {
        throw new UnsupportedOperationException("FriendshipRepository.friends");
    }

    public void remove(Session session, String userLowId, String userHighId) {
        throw new UnsupportedOperationException("FriendshipRepository.remove");
    }
}
