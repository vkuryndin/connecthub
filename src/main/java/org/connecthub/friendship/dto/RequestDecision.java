package org.connecthub.friendship.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RequestDecision(Status status) {
    public enum Status {
        @JsonProperty("accepted") ACCEPTED,
        @JsonProperty("rejected") REJECTED,
        @JsonProperty("cancelled") CANCELLED
    }
}
