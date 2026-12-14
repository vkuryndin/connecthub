package org.connecthub.friendship.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record IncomingRequest(String id, String senderId) {
    @JsonProperty("status")
    public String status() {
        return org.connecthub.friendship.FriendRequestStatus.PENDING.value();
    }
}
