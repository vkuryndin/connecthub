package org.connecthub.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegistrationRequest(
        @NotBlank
        @Pattern(regexp = "[A-Za-z0-9_]{3,32}")
        String username,

        @NotBlank
        @Email
        @Size(max = 254)
        String email,

        @NotBlank
        @Size(min = 8, max = 72)
        String password,

        @NotBlank
        @Size(max = 80)
        String displayName
) {
    @Override
    public String toString() {
        return "RegistrationRequest[credentials omitted]";
    }
}