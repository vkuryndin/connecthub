package org.connecthub.user.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;

public record RegistrationRequest(
        @NotEmpty String login,
        @Pattern(regexp = "[A-Z0-9]{8}") String referralCode) {}
