package org.connecthub.friendship.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SentRequest(String id) {
    @JsonProperty("status")
    public String status() {
        return org.connecthub.friendship.FriendRequestStatus.PENDING.value();
    }
}
