package org.connecthub.friendship.request;

import org.connecthub.friendship.dto.FriendRequestInput;
import org.connecthub.friendship.dto.IncomingRequest;
import org.connecthub.friendship.dto.SentRequest;

import java.util.List;

public interface Requests {
    /** Repeated sends in the same direction return the pending request's original id. */
    SentRequest send(String actorId, FriendRequestInput request);

    /** Only pending requests addressed to the actor are visible. */
    List<IncomingRequest> incoming(String actorId);
}
