# ConnectHub

Текущая версия: **0.5.0**.

ConnectHub — учебный проект по кейсу «Сервис друзей и реферальных приглашений». Сервис предназначен для регистрации пользователей, учёта реферальных приглашений и управления дружескими связями. Реферальная история сохраняется независимо от дружеских отношений.

[Запуск](#варианты-работы-с-проектом) · [API](#api) · [Тестирование](#тестирование) · [Схема БД](docs/TEAM.md#database) · [Правила разработки](#правила-разработки)

## Технологический стек

| Компонент | Технологии |
|---|---|
| Backend | Java 17, Javalin 7.3.0, Jetty 12.1.15, Jackson 3.3.0 |
| Работа с данными | Hibernate ORM 7.4.17.Final, HikariCP 7.1.0, PostgreSQL 19.0, PostgreSQL JDBC 42.7.15, Flyway 12.11.0 |
| Валидация | Hibernate Validator 9.1.6.Final, Jakarta Validation |
| Логирование | SLF4J 2.0.20, Logback 1.6.8 |
| API и диагностика | OpenAPI 3.1, Swagger UI 5.35.1, HTTP-эндпоинты диагностики |
| Frontend | React, TypeScript, Material UI, React Router, TanStack Query, Vite, Nginx 1.30.8 (Alpine) |
| Сборка | Gradle 9.9.3, Kotlin DSL |
| Тестирование | JUnit 6.1.3, Mockito 5.24.0, Testcontainers 2.0.5, JaCoCo 0.8.16, Vitest, Playwright |
| Анализ кода и зависимостей | GitHub CodeQL, OWASP Dependency-Check 13.0.0 |
| Инфраструктура | Docker, Docker Compose, GitHub Actions, GHCR, AWS EC2 |

## Архитектура

Backend — модульный монолит на Java 17 и Javalin с REST API и одной базой PostgreSQL. Spring Framework и Spring Boot не используются. Функциональность разделена на пакеты `user`, `referral` и `friendship`. HTTP-обработчики принимают запросы, сервисы реализуют бизнес-логику, репозитории работают с Hibernate Session. Зависимости передаются через конструкторы. Классы сборки модулей находятся в отдельных пакетах `user.config`, `friendship.config`, `referral.config`. Один комплект `AccountService`, `UserRepository` и `CurrentUser` используется всеми модулями приложения.

`RequestService` управляет отправкой, чтением и всеми решениями по заявкам. `FriendshipService` читает и удаляет существующие дружеские связи. При принятии заявки `RequestService` использует оба репозитория в одной транзакции. `UserPair` определяет порядок ID в паре, `FriendRequestStatus` задаёт значения статусов.

Общая инфраструктура обеспечивает управление транзакциями, валидацию, обработку ошибок, логирование, подключение модулей и формирование OpenAPI. Flyway выполняет миграции при запуске, Hibernate проверяет схему базы данных.

Nginx обслуживает сборку React SPA и проксирует запросы к backend. При разработке Vite использует тот же относительный API через dev proxy. Пользовательские операции выполняются через REST API. Поиск по друзьям, входящим и исходящим заявкам и приглашённым выполняется на frontend по всему соответствующему списку: загрузка страницами до 100 записей по запросу, debounce 300 мс, кэширование TanStack Query и отмена неактуальных запросов. Обычные списки и результаты поиска используют пагинацию.

### Схема архитектуры backend

```mermaid
flowchart TB
    APP["ConnectHubApplication<br/>Запуск и жизненный цикл приложения"]
    MOD["ModuleConfig / ApplicationModule<br/>Регистрация сущностей, маршрутов и OpenAPI"]

    subgraph MODULES["Функциональные модули"]
        direction LR
        USER["user<br/>HTTP Handlers · DTO<br/>Services · Repositories · Entities"]
        REF["referral<br/>HTTP Handlers · DTO<br/>ReferralService · ReferralRepository"]
        FRIEND["friendship<br/>HTTP Handlers · DTO<br/>Services · Repositories · Entities"]
    end

    COMMON["Общая инфраструктура<br/>TransactionManager<br/>RequestValidator<br/>GlobalExceptionHandler<br/>HttpRequestLogging"]
    DB["DatabaseConfig<br/>Hibernate ORM · HikariCP · Flyway"]
    PG[(PostgreSQL)]

    APP --> MOD
    MOD --> USER
    MOD --> REF
    MOD --> FRIEND
    USER --> COMMON
    REF --> COMMON
    FRIEND --> COMMON
    APP --> DB
    DB -->|SessionFactory для TransactionManager| COMMON
    REF -.->|читает UserEntity| USER
    DB --> PG
```

Модуль `user` регистрирует `UserEntity` для `users`, а `friendship` — `FriendRequestEntity` и `FriendshipEntity` для `friend_requests` и `friendships`. `ReferralRepository` читает код и ID пригласившего через общую модель пользователя. [Схема PostgreSQL](docs/TEAM.md#database)

## Структура проекта

[Карта модулей](docs/TEAM.md#files) показывает, где лежат сервисы, репозитории и обработчики запросов.

```text
.
├── .github/workflows/
│   ├── ci.yml                      # Сборка и тестирование
│   ├── code-analysis.yml           # Статический анализ CodeQL
│   ├── security-scan.yml           # Проверка зависимостей OWASP
│   └── release.yml                 # Сборка и публикация Docker-образов
├── docs/                           # Модель данных, сценарии приёмки и правила разработки
├── frontend/
│   ├── src/                        # React SPA, API-клиент, маршруты и тема
│   ├── tests/                      # Vitest
│   ├── e2e/                        # Playwright
│   ├── public/                     # Статические ресурсы
│   ├── package.json                # npm-зависимости и команды
│   ├── vite.config.ts              # Сборка, dev proxy
│   ├── index.html                  # Точка входа SPA
│   ├── default.conf                # Конфигурация Nginx
│   └── Dockerfile                  # Образ frontend
├── src/
│   ├── main/
│   │   ├── java/org/connecthub/
│   │   │   ├── ConnectHubApplication.java
│   │   │   ├── common/             # Транзакции, диагностика, ошибки и логирование
│   │   │   ├── config/             # Конфигурация, модули, валидация и API
│   │   │   ├── user/               # Пользователи и регистрация
│   │   │   ├── referral/           # Реферальные приглашения
│   │   │   └── friendship/         # Заявки в друзья и список друзей
│   │   └── resources/
│   │       ├── api/openapi.yaml    # Целевой контракт команды
│   │       ├── logback.xml         # Настройки логирования
│   │       └── db/migration/       # Миграции Flyway
│   └── test/
│       ├── java/org/connecthub/    # Модульные и интеграционные тесты
│       └── resources/             # Тестовые ресурсы и миграция
├── gradle/                         # Gradle Wrapper
├── build.gradle.kts                # Сборка и зависимости
├── VERSION                         # Версия приложения
├── README.md                       # Документация проекта
├── Dockerfile                      # Образ backend
├── compose.yml                     # Локальный запуск
├── compose.aws.yml                 # Развёртывание на AWS
├── .env.example                    # Шаблон настроек Docker Compose
└── requests.http                   # HTTP-запросы для проверки
```

## API

В [Swagger UI](http://localhost:8082/swagger-ui/index.html) выберите «Реализованные маршруты» для проверки запущенного сервиса. В Docker Compose с настройками из шаблона используется порт `8082`, при запуске из IDE — `8080`. Описание доступно в JSON по `/v3/api-docs` и в YAML по `/v3/api-docs.yaml`.

| Метод | Маршрут | Результат |
|---|---|---|
| POST | `/api/users` | Регистрация с приглашением или без него |
| POST | `/api/login` | Учебный вход по точному логину, получение ID |
| GET | `/api/me` | Данные текущего пользователя и пригласившего |
| GET | `/api/users/search?q=...` | Точный поиск по логину или ID |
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

Для входа во frontend достаточно своего логина (например, `user1`). `POST /api/login` принимает JSON `{"login":"user1"}` без `X-User-Id`, возвращает `id` и `login` существующего пользователя. Логин сравнивается точно, с учётом регистра и пробелов. При неизвестном логине возвращается `404`, при некорректном — `400`. Frontend хранит полученный ID и передаёт его в последующих запросах. Пароли и серверные сессии в учебном режиме отсутствуют.

Для остальных операций укажите ID существующего пользователя в заголовке `X-User-Id` или через **Authorize** в Swagger UI. На новой базе Flyway один раз создаёт [демопользователей](src/main/resources/db/migration/V2__demo_users.sql) U1–U5 с кодами DEMO0001–DEMO0005. Примеры запросов и проверок собраны в [requests.http](requests.http).

Тело JSON-запроса ограничено 16 КиБ (413). Повторяющиеся JSON-ключи, лишние данные после объекта и некорректные значения отклоняются с 400. При создании каждого физического соединения с PostgreSQL HikariCP один раз задаёт `statement_timeout=10s`, `lock_timeout=5s` и `idle_in_transaction_session_timeout=15s`. При срабатывании первых двух тайм-аутов API возвращает 503. Flyway выполняет миграции до запуска пула на отдельных соединениях без этих настроек. Миграция V4 добавляет индексы для списков заявок, приглашений и друзей.

**Ограничения безопасности.** `X-User-Id` имитирует идентификацию по условиям учебного кейса. Любой клиент с сетевым доступом может указать чужой ID. На стенде допустимы только синтетические данные. Для публичной эксплуатации потребуются полноценная аутентификация, ограничение доступа и частоты запросов, HTTPS и отдельное согласование инфраструктуры. Frontend всегда запрашивает ограниченные страницы. Для совместимости с заданием прежние вызовы списков без параметров сохраняют прежний формат и не ограничены.

Списки друзей, входящих, исходящих и приглашённых поддерживают `page` (с нуля) и `size` (1–100, по умолчанию 20). При наличии любого параметра возвращается `{items,total,page,size}`. В исходящих можно дополнительно передать `status=pending|accepted|rejected|cancelled`; фильтр без page/size также включает формат пагинации. Порядок фиксирован по ID. В режиме пагинации входящие/исходящие включают логины участников. Доступны старые формы ответов без параметров.

[Полный контракт OpenAPI](src/main/resources/api/openapi.yaml) доступен в Swagger UI как «Контракт команды».

Версия приложения из `VERSION` используется в Gradle, Vite, Build Info, диагностике, описании реализованных маршрутов и тегах релизных Docker-образов. Версия полного контракта `api/openapi.yaml` в поле `info.version` также соответствует версии 0.5.0.

## Логирование

SLF4J и Logback записывают сообщения в консоль в едином формате. `HttpRequestLogging` назначает каждому запросу UUID, возвращает его в заголовке `X-Request-Id` и добавляет в MDC. В журнале backend фиксируются HTTP-метод, шаблон маршрута, статус и длительность обработки. Ответы 5xx записываются на уровне WARN, остальные — INFO. Неизвестный маршрут обозначается как `<unmatched>`. Непредвиденные исключения журналируются на уровне ERROR со stack trace.

```text
2026-12-09 10:42:05.123 INFO  [...] [requestId=8f46e0ec-bb57-44eb-88e7-e13a27484925] ... - HTTP GET /actuator/health status=200 durationMs=4
```

Уровень логирования задаётся переменной `LOG_LEVEL` (`INFO` по умолчанию). В IDE её можно указать в настройках запуска, при работе с Docker Compose — в `.env`. Для локальной отладки доступен `DEBUG`. На AWS журналы backend просматриваются командой:

```bash
docker compose -f compose.aws.yml logs -f app
```

Docker Compose ограничивает размер журналов каждого контейнера тремя файлами по 10 МБ. Nginx журналирует обращения к статической странице и ошибки проксирования. Журнал доступа для запросов к backend отключён: HTTP-запросы регистрируются в приложении по шаблонам маршрутов, без значений параметров. MDC действует в потоке синхронного HTTP-обработчика; при использовании асинхронных задач контекст необходимо передавать отдельно.

## Тестирование

[13 сценариев приёмки](docs/TEAM.md#acceptance) проверяют обязательные операции через HTTP и состояние PostgreSQL. [ConnectHubAcceptanceTest](src/test/java/org/connecthub/ConnectHubAcceptanceTest.java) запускает приложение с демоданными в отдельной схеме для каждого сценария. В последнем сценарии приложение перезапускается с той же базой.

Чтобы повторить только приёмку в Linux/macOS, запустите из корня проекта с доступным Docker или заданными `TEST_DB_URL`, `TEST_DB_USER` и `TEST_DB_PASSWORD`

```bash
RUN_INTEGRATION_TESTS=true ./gradlew test --tests org.connecthub.ConnectHubAcceptanceTest --rerun-tasks
```

Проверяются конфигурация приложения, валидация DTO, обработка ошибок, корреляция HTTP-запросов и журналов, диагностика, OpenAPI и Swagger UI, регистрация модулей, запуск приложения, миграции Flyway, фиксация и откат транзакций, ограничения БД и сохранность данных после перезапуска.

CI и Release настроены на полный прогон тестов с Docker. Локальные команды приведены в разделе «Тесты и HTTP-проверки в разных окружениях».

Отчёты:

- JUnit — `build/reports/tests/test/index.html`.
- JaCoCo — `build/reports/jacoco/test/html/index.html`.
- Ручные HTTP-проверки — `requests.http`.

## CI/CD

| Workflow | Запуск | Назначение |
|---|---|---|
| `ci.yml` | Push, Pull Request | Сборка дистрибутива, тесты backend, Vitest, контроль размера frontend, Playwright (Chromium на изолированном Docker Compose-стенде); отчёты в `ci-reports` |
| `code-analysis.yml` | Вручную | Компиляция Java-кода и статический анализ GitHub CodeQL; результаты в Code scanning alerts |
| `security-scan.yml` | Вручную | OWASP Dependency-Check: рабочие и тестовые JAR, отчёты HTML и JSON, артефакт `security-reports` |
| `release.yml` | Вручную | Сборка и тестирование, npm audit, контроль размера frontend, создание образов backend и frontend, запуск с PostgreSQL, HTTP-проверки через Nginx, Playwright (Chromium, Firefox, WebKit, Android/iPhone, эмуляция слабого устройства); публикация проверенных образов в GHCR, отчёты и дистрибутив в `release-reports` |

Security Scan запускается отдельно от CI и Release. База NVD загружается через зеркало Dependency-Check и кэшируется в GitHub Actions. Порог ошибки — CVSS 7.0. Сканирование выполнено, отчёты HTML и JSON сформированы. Разбор находок и ошибка подключения Central Analyzer к Maven Central рассматриваются отдельно.

Образы: `ghcr.io/vkuryndin/connecthub` и `ghcr.io/vkuryndin/connecthub-frontend`. Для каждого публикуются теги версии из `VERSION`, `latest` и `sha-<commit>`.

Для выпуска новой версии необходимо изменить `VERSION`, сделать commit и push, затем запустить Release в GitHub Actions. Развёртывание на AWS выполняется вручную.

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
| `RUN_INTEGRATION_TESTS` | Включение интеграционных тестов | `true` для проверки с PostgreSQL |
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

Пользователь и пароль должны совпадать с `.env`. Порт `55432` — опубликованный порт контейнера; если изменили `DB_PORT`, укажите новый порт. Запустите Gradle-задачу `run` из IDE с этими переменными или основной класс `ConnectHubApplication` после Gradle-сборки `classes` (она генерирует Build Info). При запуске напрямую из IDE используйте сборку через Gradle. Backend доступен на `http://localhost:8080`, Swagger — на `/swagger-ui/index.html`. Nginx и HTML-страница в этом варианте не запускаются.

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

Для запуска backend используйте готовую базу разработки и задайте её адрес в `DB_URL`. Для текущей VM: `jdbc:postgresql://192.168.179.129:5432/connecthub` (если IP не изменился). Укажите `DB_USERNAME=appuser`, реальный `DB_PASSWORD`, `APP_ENV=local`, `SERVER_PORT=8080` в конфигурации IntelliJ IDEA.

### Frontend без Docker

Требуется Node.js 22.12+ (рекомендуется 24 LTS). После запуска backend:

```powershell
cd frontend
npm install --package-lock-only --ignore-scripts
npm audit --audit-level=low
npm ci
npm run dev
```

Откройте `http://localhost:5173`. Vite проксирует `/api`, `/actuator`, `/swagger-ui` и `/v3/api-docs` на `http://127.0.0.1:8080`. Для другого адреса backend задайте `CONNECTHUB_DEV_API` перед запуском Vite. При первом добавлении frontend команда `npm install --package-lock-only --ignore-scripts` создаёт `package-lock.json` без выполнения скриптов установки; добавьте lockfile в Git после успешного аудита. Далее достаточно `npm ci`. CI и релиз требуют lockfile.

Проверка frontend в отдельном терминале:

```powershell
npm test
npm run build
npx playwright install chromium # для CI/Linux; на Windows с установленным Chrome не требуется
npm run test:e2e
```

Основной набор Playwright включает 35 сценариев: регистрацию, дружеские связи, реферальные приглашения, поиск по спискам, пагинацию, переключение аккаунтов, обработку ошибок, диагностику, оформление, адаптивность и совместимость. Vitest включает 42 теста. На Windows по умолчанию используется установленный Chrome; в CI — Chromium Playwright. Параметр `E2E_BROWSER_CHANNEL` позволяет выбрать установленный браузер.

Дополнительные проверки frontend (в отдельном терминале):

```powershell
npx playwright install firefox webkit chromium
npm run test:e2e:matrix
npm run test:e2e:perf
```

Матрица выполняет четыре сценария совместимости на Firefox, WebKit и мобильных эмуляциях Android/iPhone. Проверка производительности формирует отчёт о замедленной сети, CPU и использовании JavaScript; она не заменяет измерения на физических устройствах. Визуальная регрессия (`npm run test:e2e:visual`) выполняется отдельно после формирования и проверки эталонных скриншотов. Отчёт о размере сборки формируется в `frontend/dist/.vite/bundle-report.json`.

Playwright выполняет реальные запросы к локальному backend и создаёт уникальных демонстрационных пользователей. Используйте отдельную тестовую базу или локальный стенд; не направляйте тесты на общий AWS-сервер. `E2E_BASE_URL` позволяет проверить контейнерный запуск (`http://localhost:8082`).

### 5. Локальный запуск опубликованного релиза

Готовые Docker-образы ConnectHub загружаются из GitHub Container Registry (GHCR):

- `ghcr.io/vkuryndin/connecthub:latest` — backend.
- `ghcr.io/vkuryndin/connecthub-frontend:latest` — frontend (React SPA).

Для запуска опубликованной версии нужны только Docker и Docker Compose. Сборка исходного кода, установка JDK и Gradle не требуются. Подготовьте `.env` как в варианте 1 и сохраните адреса образов `CONNECTHUB_IMAGE` и `CONNECTHUB_FRONTEND_IMAGE` из шаблона. Для запуска используется `compose.aws.yml`:

```bash
docker compose -f compose.aws.yml pull
docker compose -f compose.aws.yml up -d
docker compose -f compose.aws.yml ps
```

Страница доступна на `http://localhost:8082/`, PostgreSQL наружу не публикуется. Это отдельный Compose-проект `connecthub`, а обычный локальный `compose.yml` использует имя `connecthub-local`. Не запускайте оба одновременно на одном внешнем порту. Для остановки используйте `docker compose -f compose.aws.yml down`.

### Тесты и HTTP-проверки в разных окружениях

Команды ниже запускают полный набор тестов. По умолчанию Testcontainers запускает PostgreSQL 19 в Docker. Если задан `TEST_DB_URL`, тесты используют указанную базу.

Windows PowerShell:

```powershell
$env:RUN_INTEGRATION_TESTS = "true"
.\gradlew.bat clean build jacocoTestReport
```

Linux/macOS:

```bash
RUN_INTEGRATION_TESTS=true ./gradlew clean build jacocoTestReport
```

Для быстрого прогона без БД удалите переменную `RUN_INTEGRATION_TESTS` и выполните ту же Gradle-команду. В PowerShell: `Remove-Item Env:RUN_INTEGRATION_TESTS -ErrorAction SilentlyContinue`, в Linux/macOS: `unset RUN_INTEGRATION_TESTS`. В `requests.http` выберите `@baseUrl`: `http://localhost:8080` при запуске backend из IDE, `http://localhost:8082` при запуске через Nginx или адрес AWS. При запуске backend из IDE пропускайте запрос главной страницы и favicon. Swagger доступен без авторизации.

## Развёртывание на AWS

```mermaid
flowchart TB
    GH[GitHub Actions: Release] -->|Публикация образов| REG[GHCR: backend и frontend]
    USER[Браузер / HTTP-клиент] -->|TCP 8082| SG[AWS Security Group]
    subgraph EC2[ AWS EC2 · Ubuntu 24.04 ]
        subgraph NET[ Docker Compose · сеть ConnectHub ]
            WEB["frontend: Nginx :80<br/>React SPA"]
            API["app: Javalin :8080"]
            DB[("db: PostgreSQL 19.0 :5432")]
            VOL[("Volume: postgres-data")]
            WEB -->|REST API, Swagger, диагностика| API
            API -->|JDBC| DB
            DB --- VOL
        end
    end
    SG -->|8082 → 80| WEB
    REG -.->|docker compose pull| WEB
    REG -.->|docker compose pull| API
```

Конфигурация развёртывания на EC2 включает три контейнера. Наружу опубликован только порт Nginx `8082`; backend и PostgreSQL доступны во внутренней Docker-сети. Данные PostgreSQL сохраняются в постоянном volume `connecthub_postgres-data`.

Перед запуском Release согласуйте новое значение `VERSION`, чтобы не перезаписать существующий версионный тег. Для обновления сервера после успешного Release:

```bash
cd ~/connecthub/repo
git pull --ff-only
docker compose -f compose.aws.yml pull
docker compose -f compose.aws.yml up -d
docker compose -f compose.aws.yml ps
```

На сервере `.env` содержит `APP_ENV=aws`, `APP_BIND_ADDRESS=0.0.0.0`, `APP_PORT=8082`, реквизиты БД и адреса образов с одинаковым релизным или `sha-` тегом (либо `latest` для обычного обновления). Перед обновлением сохраните текущие теги и резервную копию БД; для отката укажите прежнюю пару тегов и повторите pull/up. Не используйте `down -v` для рабочего стенда. Пароль хранится только в локальном `.env`, который не следует добавлять в Git. При обновлении volume базы сохраняется.

## Интеграционный сервер

| Ресурс | Адрес |
|---|---|
| Главная страница | [ConnectHub](http://3.79.152.70:8082/) |
| Swagger UI | [/swagger-ui/index.html](http://3.79.152.70:8082/swagger-ui/index.html) |
| OpenAPI JSON | [/v3/api-docs](http://3.79.152.70:8082/v3/api-docs) |
| Health Check | [/actuator/health](http://3.79.152.70:8082/actuator/health) |
| Диагностика окружения | [/actuator/health/environment](http://3.79.152.70:8082/actuator/health/environment) |

Swagger UI, OpenAPI и экран «О сервисе» доступны без входа. Расширенная диагностика включена по умолчанию во всех окружениях. `APP_DIAGNOSTICS_ENABLED=false` отключает расширенные поля. Расширенная диагностика включает имя хоста/контейнера, сетевые адреса приложения и PostgreSQL, системные метаданные и показатели JVM. Пароли, строки подключения и тексты SQL-ошибок не возвращаются. На общедоступном стенде отключайте расширенную диагностику через `APP_DIAGNOSTICS_ENABLED=false` или ограничивайте доступ к стенду сетевыми правилами. AWS-стенд должен быть ограничен командой и проверяющими, данные — только демонстрационные.

## Правила разработки

[Работа с ветками и PR](#ветки-и-pull-request) · [Логирование](#логирование) · [Сценарии приёмки](docs/TEAM.md#acceptance)

### Ветки и pull request

Создавайте ветки от актуального `origin/master`: `feat/` для функциональности, `fix/` для исправлений, `refactor/` для рефакторинга. После первого коммита выполните `git push -u origin HEAD` и откройте PR. Для обновления ветки используйте `git fetch origin` и `git merge origin/master`. Изменения общих интерфейсов, миграций, зависимостей и инфраструктуры согласовывайте с командой.

### Правила реализации

1. **Структура кода.** Размещать сущности, DTO, репозитории, сервисы и HTTP-обработчики в соответствующих функциональных пакетах `user`, `referral` и `friendship`. Зависимости передавать через конструкторы. Модель данных, контракт API и взаимодействие сервисов между модулями согласовывать до реализации связанных операций. Если одна операция затрагивает таблицы разных модулей, используйте принадлежащие им сущности в общей транзакции.
2. **Транзакции.** Использовать `TransactionManager.execute(session -> ...)` на уровне сервиса. Все репозитории одной бизнес-операции, включая репозитории разных модулей, получают общую `Session`. Создание пользователя и реферальной связи, принятие заявки и создание дружбы выполняются атомарно. Открытие сессии, commit и rollback выполняет Hibernate. Вложенные вызовы `execute` создают отдельные транзакции, поэтому связанные действия объединяются в одном вызове. DTO формировать внутри транзакции; успешный HTTP-ответ отправлять после её завершения.
3. **Валидация.** Для JSON-запросов использовать `RequestValidator.readBody(ctx, Dto.class)` и аннотации Jakarta Validation. На защищённом маршруте HTTP-слой получает ID через `CurrentUser`, реализация которого проверяет существование пользователя через `UserLookup`. Сервис проверяет право этого пользователя на конкретное действие и бизнес-ограничения.
4. **Ошибки API.** Доменный сервис передаёт ожидаемый отказ через `ServiceFailure`. Общий `GlobalExceptionHandler` преобразует его причину в 400, 403, 404 или 409. В HTTP-слое используйте исключения Javalin, в том числе `UnauthorizedResponse` для 401 и `UnsupportedMediaTypeResponse` для 415. Известные нарушения ограничений БД обрабатывать после отката транзакции. Непредвиденные ошибки возвращаются как 500 с нейтральным описанием; детали остаются в серверном журнале. Пароли и другие секреты не включать в исключения и сообщения журнала.
5. **Подключение модулей.** Зарегистрируйте маршрут в `registerRoutes()` соответствующего модуля и добавьте его описание в `openApiPaths()` обработчика. Используйте HTTP-методы в нижнем регистре и неизменяемые описания. Список модулей задаётся в `ConnectHubApplication.start(ApplicationConfig settings)`.
6. **OpenAPI и права доступа.** Описание каждой операции включает HTTP-метод, параметры, запрос, ответы и ошибки. Описание реализованных маршрутов использует схемы DTO, ответы, заголовки и правило идентификации из целевого OpenAPI. В операциях можно ссылаться на общие определения через `$ref`. По умолчанию Swagger передаёт `X-User-Id` через схему `UserIdHeader`. Для открытой регистрации и входа указывать `security: []`. Проверять существование пользователя и его право на конкретное действие. Идентификация через заголовок предназначена для учебного прототипа; регистрация остаётся открытой.
7. **Миграции.** Размещать SQL-файлы в `src/main/resources/db/migration/` с именами `V1__description.sql`, `V2__description.sql` и далее. Согласовывать номера, изменения схемы оформлять новыми миграциями. Ограничения целостности задавать в SQL. Тестовые миграции хранить в `src/test/resources/db/test-migration/`.
8. **Логирование.** Использовать SLF4J и параметризованные сообщения (`LOG.info("Friendship accepted id={}", id)`). Успешные бизнес-операции журналировать после фиксации транзакции. Использовать INFO для значимых событий, DEBUG для локальной диагностики, WARN для отклонений и ERROR для непредвиденных сбоев. HTTP-логирование и обработка необработанных исключений выполняются общими компонентами. Пароли, токены, реферальные коды, тела запросов и персональные данные в сообщения не включать.
9. **Тесты и совместная работа.** Дополнять JUnit-тесты проверками HTTP-ответов, прав, повторных запросов и состояния БД. Использовать Mockito и Testcontainers, добавлять примеры запросов в `requests.http`. Перед отправкой изменений выполнять сборку и тесты. Изменения общих компонентов, зависимостей, CI/CD и версии согласовывать с командой.


10. **Готовность к слиянию.** В PR описать изменения и проверенные сценарии, получить успешный CI и ревью. По умолчанию объединять через squash merge. CodeQL, OWASP и выпуск остаются ручными процессами.
11. **Диагностика HTTP.** Найти запрос в журнале по UUID из `X-Request-Id`; при переносе обработки на другой поток переносить MDC явно. Статические запросы Nginx могут записывать query-параметры, поэтому не передавайте в них секреты. Не журналировать полные DTO или реферальные коды.

### Контрольная регрессия

Базовый прогон 14.12.2026, до архитектурного рефакторинга (`2ac381a`): 271 автотест, 0 ошибок, 0 пропущенных; 95% покрытия инструкций, 84% ветвей, 100% классов; 70 HTTP-сценариев успешно выполнены по результатам локального прогона. После рефакторинга показатели необходимо измерить повторно. `ArchitectureTest` проверяет зависимости скомпилированных классов через `jdeps` из JDK 17. `ConnectHubLoadTest` выполняет ограниченный нагрузочный smoke-тест в отдельной тестовой схеме (320 запросов, 8 потоков); RPS и p95 выводятся в журнал тестов. Точные показатели производительности зависят от стенда. В `requests.http` добавлены проверки исходящих заявок, отмены и некорректных запросов.
