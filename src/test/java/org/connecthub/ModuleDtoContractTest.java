package org.connecthub;

import io.javalin.json.JavalinJackson3;
import jakarta.validation.ConstraintViolationException;
import org.connecthub.config.RequestValidator;
import org.connecthub.friendship.dto.FriendRequestInput;
import org.connecthub.friendship.dto.IncomingRequest;
import org.connecthub.friendship.dto.RequestDecision;
import org.connecthub.friendship.dto.SentRequest;
import org.connecthub.referral.dto.InvitedUsers;
import org.connecthub.referral.dto.ReferralCode;
import org.connecthub.user.dto.RegisteredUser;
import org.connecthub.user.dto.RegistrationRequest;
import org.connecthub.user.dto.UserSummary;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.dataformat.yaml.YAMLMapper;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class ModuleDtoContractTest {
    private static final JavalinJackson3 WIRE = new JavalinJackson3();
    private static JsonNode paths;

    @BeforeAll
    static void readContract() throws Exception {
        try (var file = ModuleDtoContractTest.class.getResourceAsStream("/api/openapi.yaml")) {
            assertNotNull(file);
            paths = new YAMLMapper().readTree(file).get("paths");
        }
    }

    static Stream<Arguments> responseExamples() {
        return Stream.of(
                arguments("/api/users", "post", "withoutReferral", new RegisteredUser("U6", "DEMO0006", null)),
                arguments("/api/users", "post", "withReferral", new RegisteredUser("U6", "DEMO0006", "U1")),
                arguments("/api/me/referral-code", "get", null, new ReferralCode("DEMO0001")),
                arguments("/api/me/referrals", "get", "withUsers", new InvitedUsers(List.of(new UserSummary("U6", "user6")))),
                arguments("/api/me/referrals", "get", "empty", new InvitedUsers(List.of())),
                arguments("/api/friend-requests", "post", null, new SentRequest("R1")),
                arguments("/api/me/friend-requests/incoming", "get", "pending", List.of(new IncomingRequest("R1", "U2"))),
                arguments("/api/friend-requests/{requestId}/accept", "post", null, new RequestDecision(RequestDecision.Status.ACCEPTED)),
                arguments("/api/friend-requests/{requestId}/reject", "post", null, new RequestDecision(RequestDecision.Status.REJECTED)),
                arguments("/api/me/friends", "get", "friendsOfU2", List.of(new UserSummary("U3", "user3"))));
    }

    @ParameterizedTest(name = "{1} {0} ({2})")
    @MethodSource("responseExamples")
    void serializesLikeThePublishedExample(String path, String method, String exampleName, Object response) {
        var content = paths.get(path).get(method).get("responses").get("200").get("content").get("application/json");
        var expected = exampleName == null ? content.get("example") : content.get("examples").get(exampleName).get("value");
        assertEquals(expected, new JsonMapper().readTree(WIRE.toJsonString(response, response.getClass())));
    }

    @Test
    void registrationAcceptsAnOmittedCodeAndRejectsAnInvalidOne() {
        try (var validator = new RequestValidator()) {
            RegistrationRequest input = WIRE.fromJsonString("{\"login\":\"user6\"}", RegistrationRequest.class);
            assertEquals(new RegistrationRequest("user6", null), validator.validate(input));
            assertThrows(ConstraintViolationException.class, () -> validator.validate(new RegistrationRequest("", null)));
            assertThrows(ConstraintViolationException.class, () -> validator.validate(new RegistrationRequest("user6", "invalid")));
        }
    }

    @Test
    void aFriendRequestRequiresARecipient() {
        try (var validator = new RequestValidator()) {
            FriendRequestInput input = WIRE.fromJsonString("{\"recipientId\":\"U3\"}", FriendRequestInput.class);
            assertEquals(new FriendRequestInput("U3"), validator.validate(input));
            assertThrows(ConstraintViolationException.class, () -> validator.validate(new FriendRequestInput(null)));
        }
    }
}
