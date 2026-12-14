package org.connecthub.friendship.connection;

import org.connecthub.user.dto.UserSummary;

import java.util.List;

public interface Friendships {
    List<UserSummary> friends(String actorId);

    /** Удалить дружбу может любой из двух друзей. Повторное удаление завершается успешно. */
    void remove(String actorId, String friendId);
}
