package org.connecthub.friendship.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.connecthub.common.IdentifierRules;
import org.hibernate.validator.constraints.CodePointLength;

public record FriendRequestInput(
        @NotNull @Pattern(regexp = IdentifierRules.IDENTIFIER)
        @CodePointLength(max = IdentifierRules.MAX_LENGTH) String recipientId) {}
