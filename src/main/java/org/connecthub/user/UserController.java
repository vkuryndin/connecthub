package org.connecthub.user;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @GetMapping("/me")
    public UserApi.OwnProfile me(Principal principal) {
        return users.ownProfile(authenticatedUsername(principal));
    }

    @PutMapping("/me")
    public UserApi.OwnProfile update(Principal principal, @Valid @RequestBody UserApi.ProfileUpdate request) {
        return users.updateOwnProfile(authenticatedUsername(principal), request);
    }

    @GetMapping("/{id}")
    public UserApi.Profile profile(Principal principal, @PathVariable("id") @Min(1) long id) {
        authenticatedUsername(principal);
        return users.profile(id);
    }

    @GetMapping("/search")
    public SearchResult search(Principal principal,
                               @RequestParam("q") @Size(min = 1, max = 80) String q,
                               @RequestParam(name = "page", defaultValue = "0") @Min(0) @Max(10000) int page,
                               @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size) {
        authenticatedUsername(principal);
        var result = users.search(q, page, size);
        return new SearchResult(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    private static String authenticatedUsername(Principal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return principal.getName();
    }

    public record SearchResult(List<UserApi.Profile> items, int page, int size,
                               long totalElements, int totalPages) {
    }
}
