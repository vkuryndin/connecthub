package org.connecthub.user.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.connecthub.common.IdentifierRules;
import org.hibernate.validator.constraints.CodePointLength;

/** Логин существующего пользователя в учебном режиме идентификации. */
public record LoginRequest(
        @NotNull(message = "Укажите логин.")
        @Pattern(regexp = "(?Us).*\\S.*", message = "Логин не может быть пустым или состоять только из пробелов.")
        @Pattern(regexp = IdentifierRules.SAFE_TEXT, message = "Логин содержит недопустимые символы.")
        @CodePointLength(max = 255, message = "Максимальная длина логина — {max} символов.")
        String login) {}
