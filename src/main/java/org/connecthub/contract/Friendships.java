package org.connecthub.contract;

import java.util.List;

public interface Friendships {
    /** Records the first acceptance and creates the friendship in one transaction. */
    void accept(String actorId, String requestId);

    void reject(String actorId, String requestId);

    List<UserSummary> friends(String actorId);

    void remove(String actorId, String friendId);
}
