package org.connecthub.user.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.hibernate.validator.constraints.CodePointLength;

public record RegistrationRequest(
        @NotNull(message = "Укажите логин.")
        // Учитываем пробельные символы Unicode, включая неразрывный пробел.
        @Pattern(regexp = "(?Us).*\\S.*", message = "Логин не может быть пустым или состоять только из пробелов.")
        @CodePointLength(max = 255, message = "Максимальная длина логина — {max} символов.")
        String login,
        @Pattern(regexp = "[A-Z0-9]{8}") String referralCode) {}
