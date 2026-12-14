package org.connecthub.friendship.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.connecthub.friendship.FriendRequestStatus.Values;

public record RequestDecision(Status status) {
    public enum Status {
        @JsonProperty(Values.ACCEPTED) ACCEPTED,
        @JsonProperty(Values.REJECTED) REJECTED,
        @JsonProperty(Values.CANCELLED) CANCELLED
    }
}
