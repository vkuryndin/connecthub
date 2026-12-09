package org.connecthub.user.dto;

/** Public identity returned in both friend lists and referral lists. */
public record UserSummary(String id, String login) {}
