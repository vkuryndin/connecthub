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

    /**
     * Возвращает идентификаторы и логины друзей пользователя.
     * Учитывает обе стороны записи о дружбе.
     */
    public List<UserSummary> friends(Session session, String userId) {
        return session.createSelectionQuery("""
                select new org.connecthub.user.dto.UserSummary(u.id, u.login)
                from FriendshipEntity f
                join UserEntity u on u.id = case
                    when f.id.userLowId = :userId then f.id.userHighId
                    else f.id.userLowId
                end
                where f.id.userLowId = :userId or f.id.userHighId = :userId
                order by u.id
                """, UserSummary.class)
                .setParameter("userId", userId)
                .getResultList();
    }

    /**
     * Удаляет запись дружбы по упорядоченной паре идентификаторов.
     *
     * @return true, если запись существовала и была удалена
     */
    public boolean remove(Session session, String userLowId, String userHighId) {
        return session.createMutationQuery("""
                delete from FriendshipEntity
                where id.userLowId = :userLowId and id.userHighId = :userHighId
                """)
                .setParameter("userLowId", userLowId)
                .setParameter("userHighId", userHighId)
                .executeUpdate() > 0;
    }
}
