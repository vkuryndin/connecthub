package org.connecthub.user.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

public record RegisteredUser(String id, String referralCode,
                             @JsonInclude(JsonInclude.Include.NON_NULL) String inviterId) {}
