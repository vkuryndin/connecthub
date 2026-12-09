package org.connecthub.referral.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.connecthub.user.dto.UserSummary;

import java.util.List;

public record InvitedUsers(List<UserSummary> users) {
    public InvitedUsers {
        users = List.copyOf(users);
    }

    @JsonProperty("total")
    public int total() {
        return users.size();
    }
}
