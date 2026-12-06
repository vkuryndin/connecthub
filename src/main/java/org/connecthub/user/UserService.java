package org.connecthub.user;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder passwords;

    public UserService(UserRepository users, ObjectProvider<PasswordEncoder> encoders) {
        this.users = users;
        this.passwords = encoders.getIfAvailable(
                PasswordEncoderFactories::createDelegatingPasswordEncoder);
    }

    public Long register(RegistrationRequest request) {
        String username = request.username().toLowerCase(Locale.ROOT);
        String email = request.email().toLowerCase(Locale.ROOT);

        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Password exceeds 72 UTF-8 bytes");
        }

        if (users.findByUsername(username).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Username is already registered");
        }

        if (users.findByEmail(email).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Email is already registered");
        }

        String passwordHash = passwords.encode(request.password());
        User user = new User(username, email, passwordHash, request.displayName().strip());
        return users.save(user).getId();
    }

    public UserProfile getProfile(long id) {
        User user = users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));

        return new UserProfile(
                user.getId(), user.getUsername(), user.getDisplayName(), user.getBio());
    }

    @Transactional
    public UserProfile updateOwnProfile(String username, ProfileUpdateRequest request) {
        User user = users.findByUsername(username.toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Unknown authenticated user"));

        String bio = request.bio() == null ? "" : request.bio().strip();
        user.updateProfile(request.displayName().strip(), bio);

        return new UserProfile(
                user.getId(), user.getUsername(), user.getDisplayName(), user.getBio());
    }

    public UserProfile getOwnProfile(String username) {
        User user = users.findByUsername(username.toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Unknown authenticated user"));

        return new UserProfile(
                user.getId(), user.getUsername(), user.getDisplayName(), user.getBio());
    }
}