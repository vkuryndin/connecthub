package org.connecthub.friendship.connection;

import org.connecthub.common.Page;
import org.connecthub.common.PageRequest;

import org.connecthub.user.dto.UserSummary;

import java.util.List;

public interface Friendships {
    List<UserSummary> friends(String actorId);

    /** Удалить дружбу может любой из двух друзей. Повторное удаление завершается успешно. */
    void remove(String actorId, String friendId);

    Page<UserSummary> friends(String actorId, PageRequest page);
}
