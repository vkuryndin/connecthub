# ConnectHub

[![CI](https://github.com/vkuryndin/connecthub/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/vkuryndin/connecthub/actions/workflows/ci.yml)
[![Version](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fvkuryndin%2Fconnecthub%2Fbadges%2Fversion.json)](VERSION)
[![Backend line coverage](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fvkuryndin%2Fconnecthub%2Fbadges%2Fbackend-lines.json)](https://github.com/vkuryndin/connecthub/actions/workflows/ci.yml)
[![Backend branch coverage](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fvkuryndin%2Fconnecthub%2Fbadges%2Fbackend-branches.json)](https://github.com/vkuryndin/connecthub/actions/workflows/ci.yml)
[![Java](https://img.shields.io/badge/Java-17-orange)](build.gradle.kts)

ConnectHub — учебный проект команды № 9 по кейсу № 1 «Сервис друзей и реферальных приглашений». Сервис помогает заказчику учитывать, кто привёл новых пользователей. Сами пользователи решают, с кем дружить. При регистрации по коду сервис запоминает пригласившего. Дружба возникает только после принятия заявки, а при её удалении приглашение сохраняется.

**Материалы защиты** · [Видео с демонстрацией, 4:11](https://raw.githubusercontent.com/vkuryndin/connecthub/master/docs/ConnectHub.mp4) · [Презентация в PDF](docs/ConnectHub.pdf) · [PowerPoint](docs/ConnectHub.pptx) · [Итоговый отчёт](https://docs.google.com/document/d/1KTNSzLKKp-qrTtiHYdUd_6NqrGjqLzeIYNFrMN6OAJs/edit?tab=t.0) · [Копия отчёта в PDF](docs/report.pdf)

[Запуск в Docker](#1-всё-локально-в-docker) · [Другие варианты запуска](#варианты-работы-с-проектом) · [Архитектура](#архитектура) · [Модель данных](docs/TEAM.md#database) · [API](#api) · [Тестирование](#тестирование) · [AWS](#развёртывание-на-aws) · [Правила разработки](#правила-разработки)

## Как проверить основной сценарий

Для локального запуска нужны Git, JDK 17 и Docker с Compose.

```bash
git clone https://github.com/vkuryndin/connecthub.git
cd connecthub
```

[Запустите проект в Docker](#1-всё-локально-в-docker) и откройте [приложение](http://localhost:8082/). При первом запуске Flyway создаст таблицы и [пять тестовых пользователей](#начальные-данные-и-миграции). Если хотите только осмотреть интерфейс, войдите как `user1` без пароля.

Для проверки приглашений и дружбы понадобятся два свободных логина. В демонстрации на отметке 2:05 это `user6` и `user7`. Откройте обычное и приватное окна браузера, чтобы у каждого пользователя был свой сеанс.

1. В обычном окне выйдите из тестового аккаунта, если уже вошли. Зарегистрируйте первого пользователя без кода. В разделе «Мои приглашения» скопируйте персональную ссылку.
2. Откройте ссылку в приватном окне и зарегистрируйте второго пользователя. Код заполнится автоматически. Обновите главную страницу в первом окне. Там появится один приглашённый, а друзей пока нет.
3. В первом окне откройте «Мои друзья» → «Добавить друга», найдите второго пользователя по логину и отправьте заявку. В приватном окне откройте «Заявки в друзья» и примите её. Проверьте, что каждый видит другого в списке друзей.
4. В первом окне откройте меню действий рядом с логином друга, выберите «Удалить друга» и подтвердите удаление. Список друзей станет пустым, а второй пользователь останется в разделе «Мои приглашения».

Для проверки через API используйте [примеры HTTP-запросов](requests.http), [контракт OpenAPI](src/main/resources/api/openapi.yaml) и [13 сценариев приёмки с ожидаемыми результатами](docs/TEAM.md#acceptance).

## Условия задания и ограничения

- Backend реализован на Java 17 с REST API и реляционной БД. По ТЗ запрещены Spring Framework, Spring Boot, Quarkus, Micronaut и аналогичные комплексные серверные фреймворки. Используются Javalin и специализированные библиотеки.
- Полноценная аутентификация отсутствует согласно условиям учебного прототипа. Вход по логину возвращает ID пользователя; `X-User-Id` имитирует установленную личность. Клиент может подставить чужой ID. Сервер проверяет существование пользователя и права на конкретную операцию.
- Внешние системы и пользовательский интерфейс по ТЗ не требуются. Приложение работает локально; frontend добавлен командой для удобства работы и демонстрации.
- Стенд предназначен для команды, проверяющих и синтетических данных. Промышленная эксплуатация потребует аутентификации, HTTPS, ограничения доступа и частоты запросов.
- Расширенная диагностика доступна без входа и включена по умолчанию. На стенде с открытым сетевым доступом ограничьте доступ к нему либо задайте `APP_DIAGNOSTICS_ENABLED=false`.
- Старые вызовы списков без параметров сохраняют исходный формат и возвращают весь список. Frontend использует ограниченные страницы. Поиск по спискам выполняется в браузере; при большом объёме данных потребуется серверный поиск.

## Технологический стек

| Компонент | Технологии |
|---|---|
| Backend | Java 17, Javalin 7.3.0, Jetty 12.1.15, Jackson 3.3.0 |
| Работа с данными | Hibernate ORM 7.4.17.Final, HikariCP 7.1.0, PostgreSQL 19.0, PostgreSQL JDBC 42.7.15, Flyway 12.11.0 |
| Валидация | Hibernate Validator 9.1.6.Final, Jakarta Validation |
| Логирование | SLF4J 2.0.20, Logback 1.6.8 |
| API и диагностика | OpenAPI 3.1, Swagger UI 5.35.1, HTTP-эндпоинты диагностики |
| Frontend | React 19.3.1, TypeScript 5.9.3, Material UI 7.3.11, React Router 7.18.7, TanStack Query 5.108.7, Vite 7.3.8, Nginx 1.30.8 (Alpine) |
| Сборка | Gradle 9.9.3, Kotlin DSL |
| Тестирование | JUnit 6.1.3, Mockito 5.24.0, Testcontainers 2.0.5, JaCoCo 0.8.16, Vitest 4.1.12, Playwright 1.66.0 |
| Анализ кода и зависимостей | GitHub CodeQL, OWASP Dependency-Check 13.0.0 |
| Инфраструктура | Docker, Docker Compose, GitHub Actions, GHCR, AWS EC2 |

## Архитектура

Backend — модульный монолит на Java 17 и Javalin. Frontend — React SPA. В Docker-окружении браузер обращается к API через Nginx. Данные хранятся в PostgreSQL.

```mermaid
flowchart LR
    B[Браузер] --> N["Nginx · React SPA"]
    N -->|REST API, диагностика, Swagger| J["Javalin backend"]
    J -->|Hibernate ORM · JDBC| P[(PostgreSQL)]
```

При локальной разработке Vite обслуживает frontend и проксирует запросы на backend. В опубликованном релизе Nginx обслуживает статические ресурсы и проксирует те же маршруты.

### Backend

| Модуль | Ответственность |
|---|---|
| `user` | Регистрация, проверка кода до регистрации, вход, профиль, поиск пользователей и идентификация через `CurrentUser` |
| `referral` | Реферальный код, список приглашённых; чтение данных из `users` |
| `friendship` | Отправка и обработка заявок, просмотр и удаление дружеских связей |
| `common`, `config` | Транзакции, валидация, ошибки, логирование, диагностика, подключение модулей и OpenAPI |

HTTP-обработчики принимают запросы и формируют ответы. Сервисы выполняют бизнес-операции, репозитории работают с Hibernate Session. Зависимости передаются через конструкторы. `UserComponents` создаёт общий набор `AccountService`, `UserRepository` и `CurrentUser` для одного экземпляра приложения.

`RequestService` управляет заявками. `FriendshipService` читает и удаляет дружеские связи. При принятии заявки запись решения и создание дружбы выполняются в одной транзакции через `RequestRepository` и `FriendshipRepository`. `UserPair` задаёт порядок ID пары; `FriendRequestStatus` определяет статусы заявок.

### Схема архитектуры backend

```mermaid
flowchart TB
    APP["ConnectHubApplication<br/>Запуск и завершение"]
    MOD["ModuleConfig / ApplicationModule<br/>Сущности, маршруты, OpenAPI"]
    HTTP["Javalin · Jetty<br/>REST API"]
    DB["DatabaseConfig<br/>Flyway · HikariCP · Hibernate SessionFactory"]
    TX["TransactionManager<br/>Session, commit, rollback"]
    SHARED["UserComponents<br/>Accounts · CurrentUser"]
    COMMON["RequestValidator · GlobalExceptionHandler<br/>HttpRequestLogging · EnvironmentHealthIndicator"]

    subgraph USER["user · UserModule"]
        UH[UserHandler] --> US[AccountService] --> UR[UserRepository]
    end
    subgraph REF["referral · ReferralModule"]
        RH[ReferralHandler] --> RS[ReferralService] --> RR[ReferralRepository]
    end
    subgraph FRIEND["friendship · FriendshipModule"]
        FH[FriendshipHandler] --> RQS[RequestService] --> RQR[RequestRepository]
        FH --> FS[FriendshipService] --> FR[FriendshipRepository]
        RQS --> FR
    end
    APP --> MOD
    APP --> HTTP
    APP --> DB
    APP --> SHARED
    MOD -.->|регистрация| UH
    MOD -.->|регистрация| RH
    MOD -.->|регистрация| FH
    HTTP --> UH
    HTTP --> RH
    HTTP --> FH
    HTTP -.->|валидация, ошибки, журнал, диагностика| COMMON
    SHARED --> US
    RH -.->|CurrentUser| SHARED
    FH -.->|CurrentUser| SHARED
    UH -.->|CurrentUser| SHARED
    US --> TX
    RS --> TX
    RQS --> TX
    FS --> TX
    DB -->|SessionFactory| TX
    TX -.->|общая Session| UR
    TX -.->|Session| RR
    TX -.->|Session| RQR
    TX -.->|Session| FR
    DB --> PG[(PostgreSQL)]
    UR -.->|users| PG
    RR -.->|users, чтение| PG
    RQR -.->|friend_requests| PG
    FR -.->|friendships| PG
```

Flyway применяет миграции до создания рабочего пула HikariCP. Hibernate проверяет соответствие сущностей схеме БД. Модуль `user` регистрирует `UserEntity`; `friendship` регистрирует `FriendRequestEntity` и `FriendshipEntity`. `ReferralRepository` читает данные через общую модель пользователя. [Схема БД](docs/TEAM.md#database) · [Карта модулей backend](docs/TEAM.md#files).

### Frontend

- React Router управляет маршрутами; `React.lazy` загружает код страниц по мере перехода. Общая оболочка и навигация находятся в `layouts/`.
- TanStack Query управляет запросами, кэшем и обновлением данных. Ключи кэша учитывают ID пользователя. Сеанс, тема и уведомления имеют отдельные контексты; сеанс синхронизируется между вкладками.
- API-клиент проверяет структуру ответов, обрабатывает ошибки, тайм-ауты и отмену запросов. Error Boundary позволяет восстановиться после ошибки React.
- Сервер получает содержимое страницы и общее количество записей одним SQL-запросом. Поиск внутри списка загружает его страницами до 100 записей, использует задержку 300 мс, кэширование и отмену устаревших запросов.
- В окне «Добавить друга» точный поиск сразу возвращает статус отношений с каждым найденным пользователем. Загружать списки друзей и заявок для этого не нужно.
- Интерфейс адаптирован к различным размерам экрана. Используются светлая и тёмная темы, оптимизированные WebP, отложенная загрузка изображений, gzip и длительное кэширование ресурсов с хешами.

## Структура проекта

```text
.
├── .github/scripts/
│   └── update-badges.py        # JSON-бейджи для README
├── .github/workflows/
│   ├── ci.yml                  # Сборка и тесты backend/frontend
│   ├── release.yml             # Полная регрессия и публикация в GHCR
│   ├── code-analysis.yml       # CodeQL
│   └── security-scan.yml       # OWASP и npm audit
├── docs/                       # Презентация, видеозапись защиты и итоговый отчёт
│   └── TEAM.md                 # Модель данных, модули, сценарии приёмки
├── frontend/
│   ├── src/
│   │   ├── main.tsx            # Точка входа, провайдеры
│   │   ├── App.tsx             # Маршруты и lazy loading
│   │   ├── context.tsx         # Сеанс, тема и уведомления
│   │   ├── auth.tsx            # Вход и регистрация
│   │   ├── about.tsx           # Диагностика
│   │   ├── api.ts              # Общая точка экспорта API
│   │   ├── api/                # Клиент, типы, API, валидация
│   │   ├── layouts/            # Оболочка и навигация
│   │   ├── pages/              # Главная, друзья, заявки, приглашения, профиль
│   │   ├── features/           # Компоненты бизнес-операций
│   │   ├── components/         # Общие UI-компоненты
│   │   ├── hooks/              # Запросы, пагинация, операции
│   │   ├── list-search.tsx     # Поле поиска и хук
│   │   ├── search-list.ts      # Загрузка и фильтрация списков
│   │   ├── utils/              # Форматирование
│   │   ├── avatar-index.ts     # Выбор аватара по ID
│   │   ├── visuals/            # Иллюстрации и аватары
│   │   └── assets/             # Графические ресурсы
│   ├── tests/                  # Vitest
│   ├── e2e/                    # Playwright: E2E, адаптивность, совместимость,
│   │                           # производительность и визуальные проверки
│   ├── scripts/                # Контроль бандлов, запуск наборов Playwright
│   ├── public/                 # Статические ресурсы
│   ├── package.json
│   ├── package-lock.json
│   ├── tsconfig.json
│   ├── vite.config.ts
│   ├── playwright.config.ts
│   ├── index.html
│   ├── default.conf
│   ├── Dockerfile.dockerignore
│   └── Dockerfile
├── src/
│   ├── main/
│   │   ├── java/org/connecthub/
│   │   │   ├── ConnectHubApplication.java
│   │   │   ├── common/         # Транзакции, диагностика, ошибки, логирование
│   │   │   ├── config/         # Инфраструктура, модули, валидация, API
│   │   │   ├── user/           # Пользователи и регистрация
│   │   │   ├── referral/       # Реферальные приглашения
│   │   │   └── friendship/     # Заявки и дружеские связи
│   │   └── resources/
│   │       ├── api/openapi.yaml # Контракт команды
│   │       ├── logback.xml
│   │       └── db/migration/   # V1–V4
│   └── test/                  # Java-тесты и тестовые ресурсы
├── gradle/                   # Gradle Wrapper
├── gradlew
├── gradlew.bat
├── build.gradle.kts
├── settings.gradle.kts
├── VERSION
├── README.md
├── Dockerfile                 # Образ backend
├── compose.yml                # Локальная сборка и запуск
├── compose.aws.yml            # Запуск опубликованного релиза
├── .env.example
├── connecthub-seed-local.mjs    # Дополнительные локальные демоданные
├── dependency-check-suppressions.xml
└── requests.http              # HTTP-проверки
```

## API

В [Swagger UI](http://localhost:8082/swagger-ui/index.html) выберите «Реализованные маршруты» для проверки запущенного сервиса. В Docker Compose с настройками из шаблона используется порт `8082`, при запуске из IDE — `8080`. Описание доступно в JSON по `/v3/api-docs` и в YAML по `/v3/api-docs.yaml`.

| Метод | Маршрут | Результат |
|---|---|---|
| POST | `/api/users` | Регистрация с приглашением или без него |
| POST | `/api/login` | Учебный вход по точному логину, получение ID |
| GET | `/api/me` | Данные текущего пользователя и пригласившего |
| GET | `/api/users/search?q=...` | Точный поиск по логину или ID. С параметром `includeRelationship=true` добавляется поле `relationship` со значением `available`, `friend`, `incoming` или `outgoing` |
| GET | `/api/referrals/validate?code=DEMO0001` | Проверка кода до регистрации без `X-User-Id`. Для существующего кода ответ `200 {"valid":true}`, для неизвестного кода верного формата — `200 {"valid":false}`. Если код отсутствует или не соответствует шаблону `[A-Z0-9]{8}`, ответ `400` |
| GET | `/api/me/referral-code` | Личный реферальный код |
| GET | `/api/me/referrals` | Список приглашённых и их количество |
| POST | `/api/friend-requests` | Отправка заявки в друзья |
| GET | `/api/me/friend-requests/incoming` | Входящие заявки, ожидающие решения |
| GET | `/api/me/friend-requests/outgoing` | Все свои исходящие заявки с ID заявки, ID получателя и текущим статусом |
| POST | `/api/friend-requests/{requestId}/accept` | Принятие заявки и создание дружбы |
| POST | `/api/friend-requests/{requestId}/reject` | Отклонение заявки |
| POST | `/api/friend-requests/{requestId}/cancel` | Отмена своей заявки в статусе `pending`. После отмены можно отправить новую |
| GET | `/api/me/friends` | Список друзей |
| DELETE | `/api/me/friends/{friendId}` | Удаление дружбы у обоих пользователей |

Для регистрации передайте JSON с уникальным `login` длиной от 1 до 255 символов. Логин должен содержать хотя бы один непробельный символ и не содержать управляющих символов. Поле `referralCode` необязательно. Строковые ID ограничены 128 символами; формат ID остаётся непрозрачным. Если логин пуст, состоит из пробелов или превышает лимит, сервер вернёт `400` с указанием поля `login`. При повторной регистрации занятого логина вернётся `409`.

В интерфейсе можно войти по логину (`user1`) или ID (`U1`). Если логин одного пользователя совпадает с ID другого, интерфейс предложит выбрать аккаунт. Для входа по логину `POST /api/login` принимает JSON `{"login":"user1"}` без `X-User-Id` и возвращает `id` и `login` существующего пользователя. Логин сравнивается точно, с учётом регистра и пробелов. При неизвестном логине возвращается `404`, при некорректном — `400`. Frontend хранит полученный ID и передаёт его в последующих запросах. Пароли и серверные сессии в учебном режиме отсутствуют.

Для операций от имени пользователя укажите его ID в заголовке `X-User-Id` или через **Authorize** в Swagger UI. Примеры запросов и проверок собраны в [requests.http](requests.http).

### Начальные данные и миграции

При первом запуске с пустой схемой PostgreSQL Flyway применяет миграции V1–V4. [V2](src/main/resources/db/migration/V2__demo_users.sql) добавляет пять демонстрационных пользователей: `U1`–`U5`, логины `user1`–`user5`, коды `DEMO0001`–`DEMO0005`. Для входа можно использовать `user1`.

Flyway хранит историю применённых миграций в `flyway_schema_history`. При перезапуске или обновлении AWS с существующей БД и уже выполненной V2 пользователи повторно не создаются. Если на новой пустой БД V2 ещё не выполнялась, они будут созданы при запуске. Существующие данные и связи сохраняются при использовании того же volume. Удалённые демопользователи при перезапуске не восстанавливаются.

### Параметры и ограничения API

Тело JSON-запроса ограничено 16 КБ (16 384 байта; HTTP 413 при превышении). Повторяющиеся JSON-ключи, лишние данные после объекта и некорректные значения отклоняются с 400. При создании каждого физического соединения с PostgreSQL HikariCP один раз задаёт `statement_timeout=10s`, `lock_timeout=5s` и `idle_in_transaction_session_timeout=15s`. При срабатывании первых двух тайм-аутов API возвращает 503. Flyway выполняет миграции до запуска пула на отдельных соединениях без этих настроек. Миграция V4 добавляет индексы для списков заявок, приглашений и друзей.

Списки друзей, входящих заявок, исходящих заявок и приглашённых поддерживают `page` (с нуля) и `size` (1–100, по умолчанию 20). При наличии любого параметра возвращается `{items,total,page,size}`. В исходящих можно дополнительно передать `status=pending|accepted|rejected|cancelled`; фильтр без page/size также включает формат пагинации. Порядок фиксирован по ID. В режиме пагинации входящие и исходящие заявки включают логины участников.

[Полный контракт OpenAPI](src/main/resources/api/openapi.yaml) доступен в Swagger UI как «Контракт команды».

## Логирование

SLF4J и Logback записывают сообщения в консоль в едином формате. `HttpRequestLogging` назначает каждому запросу UUID, возвращает его в заголовке `X-Request-Id` и добавляет в MDC. В журнале backend фиксируются HTTP-метод, шаблон маршрута, статус и длительность обработки. Ответы 5xx записываются на уровне WARN, остальные — INFO. Неизвестный маршрут обозначается как `<unmatched>`. Непредвиденные исключения журналируются на уровне ERROR со stack trace.

```text
2026-12-09 10:42:05.123 INFO  [...] [requestId=8f46e0ec-bb57-44eb-88e7-e13a27484925] ... - HTTP GET /actuator/health status=200 durationMs=4
```

Уровень логирования задаётся переменной `LOG_LEVEL` (`INFO` по умолчанию). В IDE её можно указать в настройках запуска, при работе с Docker Compose — в `.env`. Для локальной отладки доступен `DEBUG`. На AWS журналы backend просматриваются командой:

```bash
docker compose -f compose.aws.yml logs -f app
```

Docker Compose хранит до трёх файлов журнала на контейнер, с лимитом `10m` (около 10 МБ) на файл. Nginx журналирует обращения к статической странице и ошибки проксирования. Журнал доступа для запросов к backend отключён: HTTP-запросы регистрируются в приложении по шаблонам маршрутов, без значений параметров. MDC действует в потоке синхронного HTTP-обработчика; при использовании асинхронных задач контекст необходимо передавать отдельно.

## Тестирование

### Backend

JUnit, Mockito, Testcontainers и JaCoCo проверяют бизнес-логику, HTTP-ответы, валидацию, права доступа, транзакции, миграции, диагностические маршруты и контракт API. `ArchitectureTest` контролирует зависимости скомпилированных классов. `ConnectHubLoadTest` выполняет небольшой нагрузочный smoke-тест и выводит RPS и p95. [Сценарии приёмки](docs/TEAM.md#acceptance) включают 13 проверок; `ConnectHubAcceptanceTest` выполняет их через HTTP с проверкой состояния БД.

Полный прогон из корня проекта, с Docker или отдельной тестовой PostgreSQL:

```powershell
$env:RUN_INTEGRATION_TESTS = "true"
.\gradlew.bat clean build jacocoTestReport
```

В Linux/macOS:

```bash
RUN_INTEGRATION_TESTS=true ./gradlew clean build jacocoTestReport
```

Без Docker укажите `TEST_DB_URL`, `TEST_DB_USER`, `TEST_DB_PASSWORD`. Используйте отдельную тестовую БД: интеграционные тесты создают и удаляют тестовые схемы. Без `RUN_INTEGRATION_TESTS=true` тесты, требующие PostgreSQL, пропускаются. Для запуска только приёмки добавьте `--tests org.connecthub.ConnectHubAcceptanceTest --rerun-tasks` к задаче `test`.

### Frontend

Команды выполняются в `frontend/` после установки зависимостей (`npm ci`). Для Playwright запустите backend с тестовой БД и Vite либо подготовьте отдельный Docker Compose-стенд.

При проверке проекта прошли 65 тестов Vitest и 39 основных сценариев Playwright в Chromium. Результаты сборок доступны в [GitHub Actions](https://github.com/vkuryndin/connecthub/actions/workflows/ci.yml).

| Команда | Проверки |
|---|---|
| `npm test` | Vitest проверяет API, поиск, аватары и обработку ошибок |
| `npm run build` | TypeScript, production-сборка Vite, раздельная загрузка страниц и размер бандлов |
| `npm run test:e2e` | Основные сценарии Chromium охватывают регистрацию, дружбу, приглашения, поиск, пагинацию, диагностику, ошибки, адаптивность и доступность |
| `npm run test:e2e:matrix` | 4 запуска сценария совместимости: Firefox, WebKit, Android и iPhone (эмуляция) |
| `npm run test:e2e:perf` | 1 сценарий с замедлением CPU и сети, отчёт об использовании JavaScript |
| `npm run test:e2e:visual` | 4 сценария визуальной регрессии: профиль и приглашения, две темы, два размера экрана |

Основной набор проверяет восемь разрешений от 320 × 568 до 2560 × 1440, длинные логины, переключение сеансов и ошибки API. Матрица выполняет сокращённый сценарий совместимости; мобильные устройства эмулируются. Тест производительности собирает метрики в эмуляции Chromium. Контроль размера сборки проверяет начальный граф JS/CSS и графы страниц (512 КБ после gzip и около 1,84 МБ без сжатия; точные лимиты — 512 000 и 1 843 200 байт). Визуальные проверки пока запускаются отдельно от CI/Release. Для подготовки эталонов выполните `npm run test:e2e:visual -- --update-snapshots`, проверьте скриншоты и добавьте их в Git. Последующие запуски сравнивают результат с эталонами.

На Windows основной набор использует установленный Chrome, на Linux и CI — Chromium Playwright. Для дополнительных браузеров установите движки:

```powershell
npx playwright install chromium firefox webkit
```

На Linux при необходимости добавьте `--with-deps`. Переменная `E2E_BROWSER_CHANNEL` выбирает установленный браузер Chromium-семейства. По умолчанию тесты обращаются к `http://127.0.0.1:5173`; для контейнерного стенда укажите `E2E_BASE_URL=http://127.0.0.1:8082`. Основные E2E создают собственные синтетические данные. Общий AWS-стенд для регрессии не используется.

### Отчёты

| Отчёт | Расположение |
|---|---|
| JUnit | `build/reports/tests/test/index.html` |
| JaCoCo | `build/reports/jacoco/test/html/index.html`, `build/reports/jacoco/test/jacocoTestReport.xml` |
| Playwright | `frontend/playwright-report/`, `frontend/test-results/` |
| Размер бандлов | `frontend/dist/.vite/bundle-report.json` |
| HTTP-проверки | [requests.http](requests.http) |

JaCoCo измеряет покрытие строк и ветвлений Java-кода. Отчёт доступен в артефакте `ci-reports`. Отчёт JavaScript Usage в Playwright описывает использование загруженных скриптов. Покрытие исходного TypeScript отдельно не измеряется.

CI рассчитывает значения бейджей из итоговых счётчиков XML JaCoCo и проверяет отчёты JUnit. Для полного прогона требуется успешное выполнение тестов без пропусков. После успешного CI в `master` GitHub Actions публикует JSON-файлы бейджей в ветке `badges`. Shields.io загружает эти данные при отображении README. При ошибке CI прежние значения сохраняются. Ветка создаётся автоматически при первой публикации; до этого бейджи могут быть недоступны. Обновление значений может отображаться с задержкой из-за кэширования Shields.io.

## CI/CD

| Workflow | Запуск | Назначение |
|---|---|---|
| `ci.yml` | Push, Pull Request | Сборка дистрибутива, тесты backend, Vitest, контроль размера frontend, Playwright (Chromium на изолированном Docker Compose-стенде); отчёты в `ci-reports`; после успешной сборки `master` обновляются бейджи |
| `code-analysis.yml` | Вручную | Компиляция Java-кода и статический анализ GitHub CodeQL; результаты в Code scanning alerts |
| `security-scan.yml` | Вручную | OWASP Dependency-Check для Java, npm audit для frontend; отчёты OWASP в `security-reports` |
| `release.yml` | Вручную | Сборка и тестирование, npm audit, контроль размера frontend, создание образов backend и frontend, запуск с PostgreSQL, HTTP-проверки через Nginx, Playwright (Chromium, Firefox, WebKit, Android/iPhone, эмуляция слабого устройства); публикация проверенных образов в GHCR, отчёты и дистрибутив в `release-reports` |

Security Scan запускается вручную. OWASP Dependency-Check проверяет рабочие и тестовые Java-зависимости с порогом CVSS 7.0. База NVD загружается через зеркало и кэшируется. Отдельное задание выполняет `npm audit --audit-level=low` для frontend.

Образы: `ghcr.io/vkuryndin/connecthub` и `ghcr.io/vkuryndin/connecthub-frontend`.

После успешного CI и слияния PR запустите Release из `master`. Образы публикуются после успешных проверок; AWS обновляется вручную. Визуальные тесты с эталонными скриншотами пока запускаются локально.

## Варианты работы с проектом

Поддерживаются следующие варианты запуска и разработки.

| Вариант | Backend | PostgreSQL | Frontend |
|---|---|---|---|
| 1. Всё локально в Docker | Docker | Docker | Nginx в Docker |
| 2. Разработка с локальным Docker | IDE / Gradle | Docker | Vite |
| 3. Без Docker | IDE / Gradle | Локальная установка PostgreSQL | Vite |
| 4. База на отдельной машине | IDE / Gradle | VM или другой сервер | Vite |
| 5. Локальный запуск опубликованного релиза | Docker (GHCR) | Docker | Nginx в Docker (GHCR) |

Для сборки backend используется JDK 17 и Gradle Wrapper. Задача `installDist` формирует дистрибутив `build/install/connecthub/` с приложением и библиотеками. Команды выполняются из корня проекта: в Windows — `.\gradlew.bat`, в Linux/macOS — `./gradlew`.

### Переменные окружения

| Переменная | Назначение | Значение по умолчанию |
|---|---|---|
| `APP_DIAGNOSTICS_ENABLED` | Подробная диагностика окружения (`true` / `false`) | `true` во всех окружениях |
| `APP_ENV` | Имя окружения | `local` (IDE), `docker` (`compose.yml`), `aws` (`compose.aws.yml`) |
| `DB_URL` | JDBC-адрес PostgreSQL | `jdbc:postgresql://localhost:5432/connecthub`; в Compose — `jdbc:postgresql://db:5432/connecthub` |
| `DB_USERNAME` | Пользователь PostgreSQL | `appuser` |
| `DB_PASSWORD` | Пароль PostgreSQL | Обязателен |
| `SERVER_PORT` | HTTP-порт backend | `8080`; в Compose фиксирован `8080` |
| `LOG_LEVEL` | Уровень логирования | `INFO` |
| `APP_BIND_ADDRESS` | Адрес публикации Nginx в Compose | `127.0.0.1` |
| `APP_PORT` | Внешний порт Nginx в Compose | `8080`; в `.env.example` — `8082` |
| `DB_PORT` | Внешний порт PostgreSQL в `compose.yml` | `55432` |
| `CONNECTHUB_IMAGE` | Образ backend в `compose.aws.yml` | `ghcr.io/vkuryndin/connecthub:latest` |
| `CONNECTHUB_FRONTEND_IMAGE` | Образ frontend в `compose.aws.yml` | `ghcr.io/vkuryndin/connecthub-frontend:latest` |
| `RUN_INTEGRATION_TESTS` | Включение интеграционных тестов | `false`; для полной регрессии задайте `true` |
| `TEST_DB_URL`, `TEST_DB_USER`, `TEST_DB_PASSWORD` | Параметры подключения к готовой тестовой БД | Без `TEST_DB_URL` интеграционные тесты используют Testcontainers |

Шаблон `.env.example` содержит настройки локального запуска. Для AWS задайте `APP_ENV=aws` и `APP_BIND_ADDRESS=0.0.0.0` в серверном `.env`.

### 1. Всё локально в Docker

Нужны Docker с Compose и JDK 17. Скопируйте `.env.example` в `.env` (`Copy-Item .env.example .env` в PowerShell или `cp .env.example .env` в Linux/macOS). Укажите локальные параметры:

```dotenv
APP_ENV=docker
APP_BIND_ADDRESS=127.0.0.1
APP_PORT=8082
DB_USERNAME=appuser
DB_PASSWORD=localpassword
DB_PORT=55432
```

`localpassword` — пример пароля локальной базы. Файл `.env` хранится локально.

```powershell
.\gradlew.bat clean installDist
docker compose up -d --build
docker compose ps
```

В Linux/macOS сборка: `./gradlew clean installDist`. Главная страница доступна на `http://localhost:8082/`, PostgreSQL — на `127.0.0.1:55432`. После изменений backend повторите сборку дистрибутива и `docker compose up -d --build`. Остановка — `docker compose down`; данные сохраняются в volume.

### 2. Backend в IDE, PostgreSQL в локальном Docker

Подготовьте `.env` как в варианте 1 и запустите только базу:

```bash
docker compose up -d db
```

Импортируйте Gradle-проект в IntelliJ IDEA с JDK 17. В Run Configuration задайте:

```dotenv
DB_URL=jdbc:postgresql://localhost:55432/connecthub
DB_USERNAME=appuser
DB_PASSWORD=localpassword
APP_ENV=local
```

Пользователь и пароль должны совпадать с `.env`. Порт `55432` — опубликованный порт контейнера; если изменили `DB_PORT`, укажите новый порт. Запустите Gradle-задачу `run` из IDE с этими переменными или основной класс `ConnectHubApplication` после Gradle-сборки `classes` (она генерирует Build Info). При запуске напрямую из IDE используйте сборку через Gradle. Backend доступен на `http://localhost:8080`, Swagger — на `/swagger-ui/index.html`. Frontend запускается через Vite по инструкции ниже.

### 3. Работа без Docker: PostgreSQL установлен локально

Установите JDK 17 и PostgreSQL 19.0. Через PostgreSQL под администратором создайте отдельного пользователя и базу, если их ещё нет:

```sql
CREATE ROLE appuser LOGIN PASSWORD 'localpassword';
CREATE DATABASE connecthub OWNER appuser;
```

В Run Configuration IntelliJ IDEA укажите:

```dotenv
DB_URL=jdbc:postgresql://localhost:5432/connecthub
DB_USERNAME=appuser
DB_PASSWORD=localpassword
APP_ENV=local
```

Запустите backend через Gradle `run` или `ConnectHubApplication`, как в варианте 2. Без IDE в PowerShell можно выполнить:

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/connecthub"
$env:DB_USERNAME = "appuser"
$env:DB_PASSWORD = "localpassword"
$env:APP_ENV = "local"
.\gradlew.bat run
```

В Linux/macOS задайте те же переменные через `export` и выполните `./gradlew run`. Переменные окружения передаются через IDE или терминал. Flyway и Hibernate работают с указанной базой. Доступны REST API, Swagger и диагностика на порту 8080; frontend запускается отдельно через Vite.

### 4. Backend локально, PostgreSQL на отдельной машине

Для запуска backend используйте готовую базу разработки и задайте её адрес в `DB_URL`. Пример: `jdbc:postgresql://<IP-адрес-VM>:5432/connecthub`. Укажите `DB_USERNAME=appuser`, реальный `DB_PASSWORD`, `APP_ENV=local`, `SERVER_PORT=8080` в конфигурации IntelliJ IDEA.

### Frontend без Docker

Требуется Node.js 22.12+ (рекомендуется 24 LTS). После запуска backend из корня проекта выполните:

```powershell
cd frontend
npm ci
npm run dev
```

Откройте `http://127.0.0.1:5173`. Vite проксирует `/api`, `/actuator`, `/swagger-ui` и `/v3/api-docs` на `http://127.0.0.1:8080`. Для другого backend задайте `CONNECTHUB_DEV_API` перед запуском Vite. Файл `package-lock.json` хранится в Git. При изменении зависимостей обновляйте его и выполняйте `npm audit --audit-level=low`.

Команды проверки приведены в разделе [Тестирование](#тестирование).

### 5. Локальный запуск опубликованного релиза

Готовые Docker-образы ConnectHub загружаются из GitHub Container Registry (GHCR):

- `ghcr.io/vkuryndin/connecthub:latest` — backend.
- `ghcr.io/vkuryndin/connecthub-frontend:latest` — frontend (React SPA).

Для запуска опубликованного релиза нужны только Docker и Docker Compose. Сборка исходного кода, установка JDK и Gradle не требуются. Подготовьте `.env` как в варианте 1 и сохраните адреса образов `CONNECTHUB_IMAGE` и `CONNECTHUB_FRONTEND_IMAGE` из шаблона. Для запуска используется `compose.aws.yml`:

```bash
docker compose -f compose.aws.yml pull
docker compose -f compose.aws.yml up -d
docker compose -f compose.aws.yml ps
```

Страница доступна на `http://localhost:8082/`, PostgreSQL наружу не публикуется. Compose-проект называется `connecthub`. При локальной сборке через `compose.yml` используется имя `connecthub-local`. Не запускайте оба одновременно на одном внешнем порту. Для остановки используйте `docker compose -f compose.aws.yml down`.

### HTTP-проверки в разных окружениях

В `requests.http` выберите `@baseUrl`: `http://localhost:8080` при запуске backend из IDE, `http://localhost:8082` при запуске через Nginx. При запуске только backend пропускайте проверки главной страницы и favicon. Для автоматизированных тестов используйте локальный или отдельный тестовый стенд.

## Развёртывание на AWS

```mermaid
flowchart TB
    GH["GitHub Actions · Release"] --> REG["GHCR · два образа"]
    B[Браузер] -->|HTTP 8082| SG[AWS Security Group]
    subgraph EC2["AWS EC2 · Ubuntu 24.04"]
        subgraph NET["Docker Compose · сеть connecthub"]
            WEB["frontend · Nginx :80<br/>React SPA"]
            API["app · Javalin :8080"]
            DB["db · PostgreSQL 19.0 :5432"]
            WEB -->|API, Swagger, диагностика| API
            API -->|JDBC| DB
        end
        DB --- VOL[(connecthub_postgres-data)]
    end
    SG -->|8082 → 80| WEB
    REG -.->|pull| WEB
    REG -.->|pull| API
```

На EC2 нужны Docker и Docker Compose. `compose.aws.yml` использует готовые образы GHCR. Наружу опубликован только Nginx; backend и PostgreSQL работают во внутренней сети. Имя Compose-проекта `connecthub` и volume `connecthub_postgres-data` должны сохраняться при обновлении существующего стенда.

После успешного Release проверьте, что оба образа опубликованы. На сервере перейдите в каталог проекта (пример пути):

```bash
cd ~/connecthub/repo
git pull --ff-only
```

Для первого запуска создайте `.env` из `.env.example`. При обновлении сохраните действующие параметры БД и отредактируйте только нужные значения. Пример конфигурации:

```dotenv
APP_ENV=aws
APP_BIND_ADDRESS=0.0.0.0
APP_PORT=8082
APP_DIAGNOSTICS_ENABLED=true
DB_USERNAME=appuser
DB_PASSWORD=<действующий пароль БД>
CONNECTHUB_IMAGE=ghcr.io/vkuryndin/connecthub:latest
CONNECTHUB_FRONTEND_IMAGE=ghcr.io/vkuryndin/connecthub-frontend:latest
```

Используйте действующий пароль и пользователя PostgreSQL. Файл `.env` не добавляется в Git. В Security Group разрешите TCP 8082 только с доверенных адресов. Если образы закрытые, предварительно выполните `docker login ghcr.io` с доступом на чтение пакетов.

Перед обновлением сохраните идентификаторы текущих образов (digest) для отката и сделайте резервную копию БД. Например, если уже работает контейнер `db` с пользователем `appuser`:

```bash
docker compose -f compose.aws.yml exec -T db pg_dump -U appuser -d connecthub -Fc > connecthub-backup.dump
```

Затем загрузите образы и обновите контейнеры:

```bash
docker compose -f compose.aws.yml pull
docker compose -f compose.aws.yml up -d --wait --wait-timeout 240
docker compose -f compose.aws.yml ps
```

Проверьте доступность frontend и backend с EC2:

```bash
curl -fsS http://127.0.0.1:8082/actuator/health
curl -fsS http://127.0.0.1:8082/actuator/info
curl -fsS http://127.0.0.1:8082/actuator/health/readiness
```

В браузере откройте главную страницу и «О сервисе». Проверьте работоспособность интерфейса и состояние backend.

При обновлении существующий volume сохраняется; Flyway применяет только ещё не выполненные миграции. Не используйте `docker compose down -v` на рабочем стенде. При откате укажите сохранённые идентификаторы образов в `CONNECTHUB_IMAGE` и `CONNECTHUB_FRONTEND_IMAGE` (формат `ghcr.io/...@sha256:...`) и повторите `pull` и `up`. Совместимость предыдущих образов с обновлённой схемой БД проверьте отдельно; при необходимости восстановите БД из резервной копии.

## Интеграционный сервер

Адреса интеграционного стенда:

| Ресурс | Адрес |
|---|---|
| Главная страница | [ConnectHub](http://3.79.152.70:8082/) |
| Swagger UI | [/swagger-ui/index.html](http://3.79.152.70:8082/swagger-ui/index.html) |
| OpenAPI JSON | [/v3/api-docs](http://3.79.152.70:8082/v3/api-docs) |
| Health Check | [/actuator/health](http://3.79.152.70:8082/actuator/health) |
| Диагностика окружения | [/actuator/health/environment](http://3.79.152.70:8082/actuator/health/environment) |

Swagger UI, OpenAPI и экран «О сервисе» доступны без входа. Диагностика показывает состояние процесса и БД, сведения об окружении, JVM и Flyway. Пароли, строки подключения и тексты SQL-ошибок не возвращаются. Настройка доступа описана в разделе [Условия задания и ограничения](#условия-задания-и-ограничения).

## Правила разработки

[Работа с ветками и PR](#ветки-и-pull-request) · [Логирование](#логирование) · [Сценарии приёмки](docs/TEAM.md#acceptance)

### Ветки и pull request

Создавайте ветки от актуального `origin/master`: `feat/` для функциональности, `fix/` для исправлений, `refactor/` для рефакторинга. После первого коммита выполните `git push -u origin HEAD` и откройте PR. Для обновления ветки используйте `git fetch origin` и `git merge origin/master`. Изменения общих интерфейсов, миграций, зависимостей и инфраструктуры согласовывайте с командой.

### Правила реализации

1. **Backend.** Размещайте DTO, сервисы, репозитории и обработчики в соответствующих модулях. Передавайте зависимости через конструкторы. Общие интерфейсы и модель данных согласовывайте с командой.
2. **Транзакции.** Используйте `TransactionManager.execute(session -> ...)` на уровне сервиса. Все репозитории одной бизнес-операции получают общую `Session`. Вложенный `execute` создаёт отдельную транзакцию. Формируйте DTO внутри транзакции и отправляйте успешный HTTP-ответ после commit.
3. **Валидация и права.** Читайте JSON через `RequestValidator.readBody(ctx, Dto.class)` и Jakarta Validation. Получайте ID через `CurrentUser`; проверяйте права и бизнес-ограничения в сервисе.
4. **Ошибки.** Передавайте ожидаемые бизнес-отказы через `ServiceFailure`. `GlobalExceptionHandler` формирует HTTP-ответы. Для ошибок HTTP-слоя используйте исключения Javalin. Обрабатывайте нарушения ограничений БД после rollback. Детали непредвиденных ошибок остаются в серверном журнале.
5. **Маршруты и OpenAPI.** Добавляйте маршрут в `registerRoutes()` модуля и описание в `openApiPaths()` обработчика. Используйте HTTP-методы в нижнем регистре и общие схемы OpenAPI через `$ref`. Для регистрации и входа указывайте `security: []`. Для остальных бизнес-операций действует схема `UserIdHeader`.
6. **Миграции.** Добавляйте SQL в `src/main/resources/db/migration/` с последовательными номерами `V1__description.sql`, `V2__description.sql` и далее. Выполненные миграции не редактируйте. Ограничения целостности задавайте в SQL. Тестовые миграции храните в `src/test/resources/db/test-migration/`.
7. **Логирование.** Используйте SLF4J и параметризованные сообщения. Успешные операции журналируйте после commit. Уровни: INFO для событий, DEBUG для отладки, WARN для отклонений, ERROR для сбоев. Не включайте пароли, токены, реферальные коды, тела запросов и персональные данные. Для корреляции используйте `X-Request-Id`; при смене потока переносите MDC явно.
8. **Frontend.** Размещайте страницы в `pages/`, бизнес-компоненты в `features/`, общие элементы в `components/`. Используйте общий API-клиент и ключи TanStack Query. При изменении данных обновляйте связанный кэш. Сохраняйте адаптивность, клавиатурную навигацию и обе цветовые темы.
9. **Тесты.** Дополняйте JUnit и HTTP-проверки для серверных изменений, Vitest и Playwright — для frontend. Сохраняйте существующие сценарии. Перед отправкой изменений выполните сборку и регрессию. Изменения зависимостей, миграций и инфраструктуры согласовывайте с командой.
10. **Готовность к слиянию.** Опишите изменения и результаты проверок в PR. Получите успешный CI и ревью. По умолчанию используйте squash merge. CodeQL, Security Scan и Release запускаются вручную.
