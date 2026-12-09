# Участник 4. HTTP для регистрации и дружбы

Клиент может зарегистрироваться и управлять дружбой через HTTP. Вы отвечаете за семь обработчиков Javalin, общую проверку текущего пользователя и описания готовых операций для Swagger.

**Ветка** — `feat/http`.

## Что реализовать

| Маршрут | Ожидаемый результат |
|---|---|
| `POST /api/users` | 200, ID и личный реферальный код. Поле `inviterId` появляется только при регистрации по приглашению. |
| `POST /api/friend-requests` | 200, ID заявки и статус `pending`. |
| `GET /api/me/friend-requests/incoming` | 200, массив входящих заявок. |
| `POST /api/friend-requests/{requestId}/accept` | 200, `{"status":"accepted"}`. |
| `POST /api/friend-requests/{requestId}/reject` | 200, `{"status":"rejected"}`. |
| `GET /api/me/friends` | 200, массив друзей с полями `id` и `login`. |
| `DELETE /api/me/friends/{friendId}` | 204, пустое тело. |

Регистрация общедоступна. На защищённых маршрутах `HeaderCurrentUser` проверяет ID из заголовка `X-User-Id` через `UserLookup.exists`. При отсутствующем заголовке или неизвестном пользователе верните 401 до обращения к сервису.

Обработчики передают данные сервисам участников 1–3. Тело запроса проверяется по контракту, ошибки возвращаются в формате `application/problem+json`. Для каждой готовой операции добавьте описание в `openApiPaths()`.

- Напишите автотесты для семи HTTP-маршрутов. Проверьте статусы и тела ответов по контракту, а на защищённых маршрутах — обработку отсутствующего и неизвестного ID в `X-User-Id`.

Общую проверку пользователя использует также участник 5. Тимлид подключает обработчики и их описания в модулях.

**Ваши файлы** — [UserHandler](../../src/main/java/org/connecthub/user/http/UserHandler.java), [FriendshipHandler](../../src/main/java/org/connecthub/friendship/http/FriendshipHandler.java), [HeaderCurrentUser](../../src/main/java/org/connecthub/user/http/HeaderCurrentUser.java), [CurrentUser](../../src/main/java/org/connecthub/user/http/CurrentUser.java).

[Общий план](../TEAM.md) · [Контракт API](../../src/main/resources/api/openapi.yaml)
