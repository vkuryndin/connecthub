# Устройство ConnectHub и проверка изменений

[Схема БД](#database) · [Карта модулей](#files) · [Работа с ветками](#start) · [Приёмка](#acceptance)

<a id="database"></a>

## Как устроена база данных

Приглашение по коду, заявка в друзья и действующая дружба — три разных факта. У каждого своё место в PostgreSQL.

| Таблица | Поля и их смысл |
|---|---|
| `users` — кто зарегистрирован и кто кого пригласил | `id` — ID пользователя, например `U1`. При регистрации `login` должен быть уникальным, состоять из 1–255 символов и содержать хотя бы один непробельный символ. `referral_code` — собственный уникальный код из восьми заглавных латинских букв и цифр. `inviter_id` — ID пригласившего. При регистрации без кода здесь `NULL`. |
| `friend_requests` — кто кому отправил заявку и чем она закончилась | `id` — ID заявки, например `R1`. `sender_id` — отправитель, `recipient_id` — получатель. В исходящих видны все статусы своих заявок — `pending` (ожидает ответа), `accepted` (принята), `rejected` (отклонена) и `cancelled` (отменена отправителем). На пару пользователей допускается одна открытая заявка в любом направлении. |
| `friendships` — кто дружит сейчас | Одна строка на пару. В `user_low_id` хранится меньший строковый ID, в `user_high_id` — больший, по порядку сравнения PostgreSQL `COLLATE "C"`. Пара служит первичным ключом. Дружба U2 и U3 записывается как `(U2, U3)`, кто бы ни отправил заявку. |

**Пример.** Если U6 зарегистрировался по коду U1, в строке U6 сохраняются его собственный код и `inviter_id = 'U1'`. Теперь U6 виден в списке приглашённых U1. Дружба появится, только если один отправит заявку, а второй её примет.

При принятии сервис в одной транзакции меняет статус заявки на `accepted` и добавляет пару в `friendships`. При удалении из друзей удаляется только эта пара. Статус `accepted` сохраняет историю решения, а `inviter_id` — историю приглашения. Поэтому список друзей читаем из `friendships`, а список приглашённых — из `users` по `inviter_id`.

Миграция V4 добавляет индексы по `users.inviter_id`, `friend_requests.recipient_id` для открытых заявок, `friend_requests.sender_id` и `friendships.user_high_id`. Для поиска заявки по паре используется индекс `one_pending_request_per_pair`.

В демоданных уже есть U1–U5. Счётчик `user_id_seq` начинается с 6, поэтому первый новый пользователь получает ID `U6`. Счётчик `request_id_seq` выдаёт номера заявок начиная с `R1`. [Миграции и демоданные](../src/main/resources/db/migration/)

<a id="files"></a>

## Карта модулей

Код сервиса лежит в [src/main/java/org/connecthub](../src/main/java/org/connecthub/). Модуль `user` отвечает за регистрацию и проверку пользователя, `referral` — за приглашения. В `friendship/request` находятся полный жизненный цикл заявок, включая решения; в `friendship/connection` — чтение и удаление дружбы. В каждом модуле `dto/` содержит классы запросов и ответов.

`persistence/` — пакет для работы с базой данных. Например, `UserEntity` описывает, как поля пользователя связаны со столбцами таблицы `users`, а `UserRepository` содержит методы для поиска и сохранения пользователей. [Пример пакета](../src/main/java/org/connecthub/user/persistence/)

```text
user/
├── config/      UserModule.java, UserComponents.java
├── Accounts.java, UserLookup.java, AccountService.java
├── dto/
├── persistence/  UserEntity.java, UserRepository.java
└── http/         UserHandler.java, CurrentUser.java, HeaderCurrentUser.java
friendship/
├── config/      FriendshipModule.java
├── FriendRequestStatus.java, UserPair.java
├── dto/
├── request/
│   ├── Requests.java, RequestService.java
│   └── persistence/  FriendRequestEntity.java, RequestRepository.java
├── connection/
│   ├── Friendships.java, FriendshipService.java
│   └── persistence/  FriendshipEntity.java, FriendshipRepository.java
└── http/         FriendshipHandler.java
referral/
├── config/      ReferralModule.java
├── Referrals.java, ReferralService.java
├── dto/
├── persistence/  ReferralRepository.java
└── http/         ReferralHandler.java
```

Сервисы передают репозиториям текущую Hibernate `Session` своей транзакции. Для заявок и решений используется одна `FriendRequestEntity`. Модуль приглашений читает `UserEntity`. Обработчики дружбы и приглашений получают ID через `CurrentUser`.

<a id="start"></a>

## Как внести изменение

1. Создайте ветку от свежего `origin/master` по [правилам разработки](../README.md#ветки-и-pull-request).
2. Сверьте операцию с [OpenAPI](../src/main/resources/api/openapi.yaml). Если меняется общий интерфейс, схема БД или формат ответа, сначала согласуйте изменение с теми, кто использует эту часть кода.
3. Подключите готовый обработчик и его описание в соответствующем модуле — [UserModule](../src/main/java/org/connecthub/user/config/UserModule.java), [ReferralModule](../src/main/java/org/connecthub/referral/config/ReferralModule.java) или [FriendshipModule](../src/main/java/org/connecthub/friendship/config/FriendshipModule.java).
4. Добавьте тесты и пример в [requests.http](../requests.http). Проверьте успешный ответ, отказ и состояние данных после повтора. Перед PR запустите [полную сборку](../README.md#тесты-и-http-проверки-в-разных-окружениях).

<a id="acceptance"></a>

## Сквозная приёмка

[ConnectHubAcceptanceTest](../src/test/java/org/connecthub/ConnectHubAcceptanceTest.java) выполняет все 13 сценариев из раздела 6.2 кейса через HTTP. Для каждого сценария приложение получает отдельную схему PostgreSQL с [демоданными](../src/main/resources/db/migration/V2__demo_users.sql). При проверке перезапуска используется та же схема. [Команда запуска и отчёты](../README.md#тестирование)

| № | Сценарий | Наблюдаемый результат |
|---|---|---|
| 1 | Дважды запросить код U1 | Оба раза 200 и `DEMO0001` |
| 2 | Создать user6 по коду U1 | 200, свой код и ID пригласившего U1, одна реферальная связь, друзья отсутствуют |
| 3 | Регистрация с `ZZZZ9999` | 400, логин остался свободным, счётчик прежний |
| 4 | U2 отправляет заявку U3 | 200 и `pending`, одна открытая строка, дружба отсутствует |
| 5 | U3 и U2 читают входящие | U3 видит заявку от U2, у U2 пусто |
| 6 | U3 принимает открытую заявку | 200 и `accepted`, по одному другу с каждой стороны |
| 7 | U3 отклоняет другую открытую заявку | 200 и `rejected`, друзей нет, повторная отправка создаёт новую заявку |
| 8 | U4 принимает чужую заявку, затем U3 отправляет встречную | 403, затем 409, первая заявка остаётся открытой |
| 9 | Друзья дважды читают свои списки | В ответах одни и те же ID и логины |
| 10 | Зарегистрировать логин без кода и повторить | 200 с ID и кодом без пригласившего, затем 409 |
| 11 | Запросить приглашённых U1 и U2 | У U1 один приглашённый с ID и логином, у U2 пустой список и ноль |
| 12 | Приглашённый U6 и U1 подружились, U6 дважды удаляет U1 | Два ответа 204, оба списка друзей пусты, U6 остаётся приглашённым U1 |
| 13 | Повторить отправку и принятие, перезапустить приложение | ID открытой заявки прежний, одна дружба, после перезапуска доступны сохранённые коды, заявки и связи |
