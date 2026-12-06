package org.connecthub.user;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class UserApi {

    private UserApi() {
    }

    public record Registration(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_]{3,32}") String username,
            @NotBlank @Email @Size(max = 254) String email,
            @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotBlank @Size(max = 80) String displayName,
            @Size(max = 128) String referralCode) {

        @Override
        public String toString() {
            return "Registration[credentials omitted]";
        }
    }

    public record ProfileUpdate(
            @NotBlank @Size(max = 80) String displayName,
            @Size(max = 500) String bio) {
    }

    public record Profile(long id, String username, String displayName, String bio) {

        static Profile from(User user) {
            return new Profile(user.getId(), user.getUsername(), user.getDisplayName(), user.getBio());
        }
    }

    public record OwnProfile(long id, String username, String email, String displayName, String bio) {

        static OwnProfile from(User user) {
            return new OwnProfile(user.getId(), user.getUsername(), user.getEmail(),
                    user.getDisplayName(), user.getBio());
        }
    }
}
