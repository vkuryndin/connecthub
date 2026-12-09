package org.connecthub.friendship.dto;

import jakarta.validation.constraints.NotEmpty;

public record FriendRequestInput(@NotEmpty String recipientId) {}
