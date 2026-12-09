package org.connecthub.contract;

import java.util.List;

public interface Requests {
    record Incoming(String id, String senderId) {}

    /** Returns the id of the new or existing pending request. */
    String send(String actorId, String recipientId);

    /** Contains only pending requests addressed to the actor. */
    List<Incoming> incoming(String actorId);
}
