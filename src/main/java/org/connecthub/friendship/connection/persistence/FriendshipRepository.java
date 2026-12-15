package org.connecthub.friendship.connection.persistence;

import org.connecthub.common.Page;
import org.connecthub.common.PageQuery;
import org.connecthub.common.PageRequest;

import org.connecthub.user.dto.UserSummary;
import org.hibernate.Session;

import java.util.List;
import java.util.Map;

/** Репозиторий выполняет запросы в сессии Hibernate, которую передал сервис. */
public final class FriendshipRepository {
    public boolean areFriends(Session session, String firstUserId, String secondUserId) {
        return session.find(FriendshipEntity.class, FriendshipEntity.Key.of(firstUserId, secondUserId)) != null;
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

    public Page<UserSummary> friends(Session session, String userId, PageRequest page) {
        return PageQuery.fetch(session, page, """
                select case when f.user_low_id = :actorId then f.user_high_id else f.user_low_id end as id,
                       u.login
                from friendships f
                left join users u on u.id = case
                    when f.user_low_id = :actorId then f.user_high_id else f.user_low_id end
                where f.user_low_id = :actorId or f.user_high_id = :actorId
                """, Map.of("actorId", userId),
                row -> new UserSummary(row.get("id", String.class), row.get("login", String.class)));
    }
}
