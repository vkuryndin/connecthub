package org.connecthub.user.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserProfile(String id, String login, String inviterId, String inviterLogin) {}
