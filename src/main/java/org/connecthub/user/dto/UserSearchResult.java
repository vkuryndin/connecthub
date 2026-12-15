package org.connecthub.user.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Статус отношений нужен только при поиске для добавления в друзья. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserSearchResult(String id, String login, String relationship) {}
