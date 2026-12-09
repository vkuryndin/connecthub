package org.connecthub.friendship.connection;

import org.connecthub.user.dto.UserSummary;

import java.util.List;

public interface Friendships {
    /** Accept the incoming request and create one undirected friendship in one transaction. */
    void accept(String actorId, String requestId);

    /** Only the recipient may reject. Repeating the same decision succeeds. */
    void reject(String actorId, String requestId);

    List<UserSummary> friends(String actorId);

    /** Either participant may remove the friendship. Repeating the removal succeeds. */
    void remove(String actorId, String friendId);
}
