package org.connecthub.user;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository users;
    private final ObjectProvider<ReferralRegistration> referrals;
    private final PasswordEncoder passwords;

    public UserService(UserRepository users, ObjectProvider<ReferralRegistration> referrals,
                       ObjectProvider<PasswordEncoder> passwords) {
        this.users = users;
        this.referrals = referrals;
        this.passwords = passwords.getIfAvailable(PasswordEncoderFactories::createDelegatingPasswordEncoder);
    }

    @Transactional
    public UserApi.OwnProfile register(UserApi.Registration request) {
        String username = normalize(request.username());
        String email = normalize(request.email());
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password exceeds 72 UTF-8 bytes");
        }

        String code = request.referralCode() == null ? "" : request.referralCode().strip();
        ReferralRegistration referral = null;
        if (!code.isEmpty()) {
            referral = referrals.getIfAvailable();
            if (referral == null) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Referral registration unavailable");
            }
        }

        if (users.existsByUsername(username)) {
            throw conflict("Username");
        }
        if (users.existsByEmail(email)) {
            throw conflict("Email");
        }

        User user = new User(username, email, passwords.encode(request.password()), request.displayName().strip());
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            if (ex.getCause() instanceof ConstraintViolationException violation) {
                if ("uq_users_username".equals(violation.getConstraintName())) {
                    throw conflict("Username");
                }
                if ("uq_users_email".equals(violation.getConstraintName())) {
                    throw conflict("Email");
                }
            }
            throw ex;
        }

        if (referral != null) {
            try {
                referral.redeem(code, user.getId());
            } catch (ReferralRegistration.InvalidCode ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid referral code");
            }
        }
        return UserApi.OwnProfile.from(user);
    }

    public UserApi.OwnProfile ownProfile(String username) {
        return UserApi.OwnProfile.from(findCurrentUser(username));
    }

    @Transactional
    public UserApi.OwnProfile updateOwnProfile(String username, UserApi.ProfileUpdate request) {
        User user = findCurrentUser(username);
        user.updateProfile(request.displayName().strip(), request.bio() == null ? "" : request.bio().strip());
        return UserApi.OwnProfile.from(user);
    }

    public UserApi.Profile profile(long id) {
        return users.findById(id).map(UserApi.Profile::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    public Page<UserApi.Profile> search(String query, int page, int size) {
        String term = query.strip();
        if (term.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search query must not be blank");
        }
        PageRequest paging = PageRequest.of(page, size, Sort.by("username", "id"));
        return users.findByUsernameContainingIgnoreCaseOrDisplayNameContainingIgnoreCase(term, term, paging)
                .map(UserApi.Profile::from);
    }

    private User findCurrentUser(String username) {
        return users.findByUsername(normalize(username))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unknown authenticated user"));
    }

    private static String normalize(String value) {
        return value.strip().toLowerCase(Locale.ROOT);
    }

    private static ResponseStatusException conflict(String field) {
        return new ResponseStatusException(HttpStatus.CONFLICT, field + " is already registered");
    }
}
