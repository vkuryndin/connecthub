# ConnectHub

ConnectHub — учебный проект по кейсу «Сервис друзей и реферальных приглашений». Сервис предназначен для регистрации пользователей, учёта реферальных приглашений и управления дружескими связями. Реферальная история сохраняется независимо от дружеских отношений.

## Старт команды

Из корня этой ветки нужны только Git и Docker с Compose v2 в режиме Linux-контейнеров. Команды для Intel/AMD и Apple Silicon одинаковые. Версии JDK, Gradle, PostgreSQL и Nginx заданы в репозитории.

```sh
docker compose up --build -d --wait
docker compose run --rm --build tests
```

Первая команда собирает Java-приложение из исходников и поднимает Nginx, backend и БД. [Готовность](http://localhost:8080/actuator/health/readiness) возвращает `UP`. В [Swagger UI](http://localhost:8080/swagger-ui/index.html) есть «Реализованные маршруты» и «Контракт команды». URL приведены для запуска без `.env`; внешний порт задаёт `APP_PORT`.

Вторая команда запускает JUnit, интеграционные проверки и JaCoCo внутри контейнера. Тесты обращаются к отдельному PostgreSQL и проверяют собранный сервис через Nginx. После работы выполните `docker compose --profile test down`. Данные рабочего стенда сохраняются в именованном томе.

[Старт команды и пять персональных задач](docs/TEAM.md) · [Правила разработки, логирования и тестов](docs/DEVELOPMENT.md) · [Целевой OpenAPI](src/main/resources/api/openapi.yaml)

## Технологический стек

| Компонент | Технологии |
|---|---|
| Backend | Java 17, Javalin 7.3.0, Jetty 12.1.15, Jackson 3.3.0 |
| Работа с данными | Hibernate ORM 7.4.17.Final, HikariCP 7.1.0, PostgreSQL 19.0, PostgreSQL JDBC 42.7.15, Flyway 12.11.0 |
| Валидация | Hibernate Validator 9.1.6.Final, Jakarta Validation |
| Логирование | SLF4J 2.0.20, Logback 1.6.8 |
| API и диагностика | OpenAPI 3.1, Swagger UI 5.35.1, HTTP-эндпоинты диагностики |
| Frontend | Статический HTML, CSS, JavaScript, Nginx 1.30.8 (Alpine) |
| Сборка | Gradle 9.9.3, Kotlin DSL |
| Тестирование | JUnit 6.1.3, Mockito 5.24.0, Testcontainers 2.0.5, JaCoCo 0.8.16 |
| Анализ кода и зависимостей | GitHub CodeQL, OWASP Dependency-Check 13.0.0 |
| Инфраструктура | Docker, Docker Compose, GitHub Actions, GHCR, AWS EC2 |

## Архитектура

Backend — модульный монолит на Java 17 и Javalin с REST API и одной базой PostgreSQL. Spring Framework и Spring Boot не используются. Функциональность разделена на пакеты `user`, `referral` и `friendship`. HTTP-обработчики принимают запросы, сервисы реализуют бизнес-логику, репозитории работают с Hibernate Session. Зависимости передаются через конструкторы.

Общая инфраструктура обеспечивает управление транзакциями, валидацию, обработку ошибок, логирование, подключение модулей и формирование OpenAPI. Flyway выполняет миграции при запуске, Hibernate проверяет схему базы данных.

Nginx обслуживает диагностическую HTML-страницу и проксирует запросы к backend. Пользовательские операции выполняются через REST API.

### Схема архитектуры backend

```mermaid
flowchart TB
    APP["ConnectHubApplication<br/>Запуск и жизненный цикл приложения"]
    MOD["ModuleConfig / ApplicationModule<br/>Регистрация сущностей, маршрутов и OpenAPI"]

    subgraph MODULES["Функциональные модули"]
        direction LR
        USER["user<br/>HTTP Handlers · DTO<br/>Services · Repositories · Entities"]
        REF["referral<br/>HTTP Handlers · DTO<br/>Services · Repositories · Entities"]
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
    COMMON --> DB
    DB --> PG
```

Стрелки отражают логические связи между компонентами. Общая инфраструктура реализована в версии 0.2.0.

## Структура проекта

```text
.
├── .github/workflows/
│   ├── ci.yml                      # Сборка и тестирование
│   ├── code-analysis.yml           # Статический анализ CodeQL
│   ├── security-scan.yml           # Проверка зависимостей OWASP
│   └── release.yml                 # Сборка и публикация Docker-образов
├── frontend/
│   ├── index.html                  # Диагностическая страница
│   ├── default.conf                # Конфигурация Nginx
│   ├── favicon.svg                 # Иконка вкладки браузера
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

## Текущее состояние

Версия 0.3.0 — командная база поверх инфраструктуры Владимира 0.2.0.

- Настроены Javalin, Hibernate ORM, HikariCP и Flyway.
- Реализованы `TransactionManager`, `RequestValidator` и `GlobalExceptionHandler`. Ошибки API возвращаются в формате Problem Details (`application/problem+json`).
- HTTP-запросы и сообщения приложения связываются через `X-Request-Id` и MDC.
- При старте зарегистрированы [UserModule](src/main/java/org/connecthub/user/UserModule.java), [ReferralModule](src/main/java/org/connecthub/referral/ReferralModule.java) и [FriendshipModule](src/main/java/org/connecthub/friendship/FriendshipModule.java). У каждого свои интерфейсы сервисов и DTO. Реализованные маршруты добавляются в соответствующий модуль вместе с их описанием OpenAPI.
- Доступны Swagger UI, OpenAPI JSON и YAML, Health Check, Liveness, Readiness и расширенная диагностика окружения.
- Версия из файла `VERSION` используется в Gradle, Build Info, OpenAPI, диагностике и тегах Docker-образов.
- Подготовлены Docker Compose, диагностическая страница Nginx, проверки состояния контейнеров, ротация журналов, CI/CD и интеграционное окружение AWS.

Flyway создаёт таблицы пользователей, заявок и дружбы и добавляет пять учебных пользователей U1–U5 с кодами DEMO0001–DEMO0005. Миграция демоданных выполняется один раз для каждого стенда. Бизнес-операции и идентификацию по `X-User-Id` реализуют участники.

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

JUnit выполняет модульные, HTTP- и интеграционные проверки. Контейнер `tests` запускает отдельный PostgreSQL-сервис `test-db` и использует уникальную SQL-схему на прогон. Приложение продолжает использовать свою БД `db`.

Проверяются конфигурация приложения, валидация DTO, обработка ошибок, корреляция HTTP-запросов и журналов, диагностика, OpenAPI и Swagger UI, регистрация модулей, запуск приложения, миграции Flyway, фиксация и откат транзакций, ограничения БД и сохранность данных после перезапуска.

CI и Release настроены на полный прогон тестов с Docker. Локальные команды приведены в разделе «Тесты и HTTP-проверки в разных окружениях».

Отчёты:

- JUnit — `build/reports/tests/test/index.html`.
- JaCoCo — `build/reports/jacoco/test/html/index.html`.
- Ручные HTTP-проверки — `requests.http`.

## CI/CD

| Workflow | Запуск | Назначение |
|---|---|---|
| `ci.yml` | PR в master, очередь слияния, push в master, вручную | Сборка дистрибутива, все тесты, отчёты Gradle и JaCoCo, публикация артефактов `ci-reports-<архитектура>` |
| `code-analysis.yml` | PR в master, очередь слияния, вручную | Компиляция Java-кода и статический анализ GitHub CodeQL; результаты в Code scanning alerts |
| `security-scan.yml` | PR в master, очередь слияния, вручную | OWASP Dependency-Check: рабочие и тестовые JAR, отчёты HTML и JSON, артефакт `security-reports` |
| `release.yml` | Вручную | Сборка и тестирование, создание образов backend и frontend, запуск с PostgreSQL, HTTP-проверки через Nginx, публикация проверенных образов в GHCR; отчёты и дистрибутив в `release-reports-<архитектура>` |

Security Scan запускается отдельно от CI и Release. База NVD загружается через зеркало Dependency-Check и кэшируется в GitHub Actions. Порог ошибки — CVSS 7.0. Сканирование выполнено, отчёты HTML и JSON сформированы. Разбор находок и ошибка подключения Central Analyzer к Maven Central рассматриваются отдельно.

Образы: `ghcr.io/vkuryndin/connecthub` и `ghcr.io/vkuryndin/connecthub-frontend`. Релиз собирает и проверяет образы на AMD64 и ARM64, затем публикует общие теги версии из `VERSION`, `latest` и `sha-<commit>`.

Для выпуска новой версии необходимо изменить `VERSION`, сделать commit и push, затем запустить Release в GitHub Actions. Развёртывание на AWS выполняется вручную.

## Варианты работы с проектом

Поддерживаются следующие варианты запуска и разработки.

| Вариант | Backend | PostgreSQL | Frontend |
|---|---|---|---|
| 1. Всё локально в Docker | Docker | Docker | Nginx в Docker |
| 2. Разработка с локальным Docker | IDE / Gradle | Docker | — |
| 3. Без Docker | IDE / Gradle | Локальная установка PostgreSQL | — |
| 4. База на отдельной машине | IDE / Gradle | VM или другой сервер | — |
| 5. Локальный запуск опубликованного релиза | Docker (GHCR) | Docker | Nginx в Docker (GHCR) |

Для сборки backend в Docker используется Gradle 9.9.3 с JDK 17. Gradle Wrapper доступен для IDE. Задача `installDist` формирует дистрибутив `build/install/connecthub/` с приложением и библиотеками. Команды выполняются из корня проекта: в Windows — `.\gradlew.bat`, в Linux/macOS — `./gradlew`.

### Переменные окружения

| Переменная | Назначение | Значение по умолчанию |
|---|---|---|
| `APP_ENV` | Имя окружения | `local` (IDE), `docker` (`compose.yml`), `aws` (`compose.aws.yml`) |
| `DB_URL` | JDBC-адрес PostgreSQL | `jdbc:postgresql://localhost:5432/connecthub`; в Compose — `jdbc:postgresql://db:5432/connecthub` |
| `DB_USERNAME` | Пользователь PostgreSQL | `appuser` |
| `DB_PASSWORD` | Пароль PostgreSQL | В локальном Compose — `local-demo`; для AWS задаётся явно |
| `SERVER_PORT` | HTTP-порт backend | `8080`; в Compose фиксирован `8080` |
| `LOG_LEVEL` | Уровень логирования | `INFO` |
| `APP_BIND_ADDRESS` | Адрес публикации Nginx в Compose | `127.0.0.1` |
| `APP_PORT` | Внешний порт Nginx в Compose | `8080`; в `.env.example` — `8082` |
| `DB_PORT` | Внешний порт PostgreSQL в `compose.yml` | `55432` |
| `CONNECTHUB_IMAGE` | Образ backend в `compose.aws.yml` | `ghcr.io/vkuryndin/connecthub:latest` |
| `CONNECTHUB_FRONTEND_IMAGE` | Образ frontend в `compose.aws.yml` | `ghcr.io/vkuryndin/connecthub-frontend:latest` |
| `RUN_INTEGRATION_TESTS` | Включение интеграционных тестов | `true` для полного прогона; без переменной тесты PostgreSQL пропускаются |

Шаблон `.env.example` содержит настройки локального запуска. Для AWS задайте `APP_ENV=aws` и `APP_BIND_ADDRESS=0.0.0.0` в серверном `.env`.

### 1. Всё локально в Docker

Команды приведены в разделе «Старт команды». Конфигурация по умолчанию публикует Nginx на `127.0.0.1:8080` и рабочую БД на `127.0.0.1:55432`. При необходимости скопируйте `.env.example` в `.env` и задайте свои порты и пароль. Тестовая БД доступна только внутри сети Compose.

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

В Linux/macOS задайте те же переменные через `export` и выполните `./gradlew run`. Переменные окружения передаются через IDE или терминал. Flyway и Hibernate работают с указанной базой. Доступны REST API, Swagger и диагностика на порту 8080; статическая страница Nginx не запускается.

### 4. Backend локально, PostgreSQL на отдельной машине

Docker на компьютере разработчика не нужен. PostgreSQL 19.0 может работать на VM или другом сервере, в том числе в контейнере с доступным портом. Подготовьте отдельную базу и пользователя, разрешите подключение с машины разработчика. В IDE задайте переменные из варианта 3, заменив адрес и порт в `DB_URL` на фактические, например `jdbc:postgresql://192.168.1.100:5432/connecthub`.

Запускайте backend так же, как в варианте 3. У каждого разработчика должна быть своя база для разработки. Не направляйте локальные миграции на общую интеграционную БД AWS.

### 5. Локальный запуск опубликованного релиза

Готовые Docker-образы ConnectHub загружаются из GitHub Container Registry (GHCR):

- `ghcr.io/vkuryndin/connecthub:latest` — backend.
- `ghcr.io/vkuryndin/connecthub-frontend:latest` — frontend (статический HTML).

Для запуска опубликованной версии нужны только Docker и Docker Compose. Сборка исходного кода, установка JDK и Gradle не требуются. Подготовьте `.env` как в варианте 1 и сохраните адреса образов `CONNECTHUB_IMAGE` и `CONNECTHUB_FRONTEND_IMAGE` из шаблона. Для запуска используется `compose.aws.yml`:

```bash
docker compose -f compose.aws.yml pull
docker compose -f compose.aws.yml up -d
docker compose -f compose.aws.yml ps
```

Страница доступна на `http://localhost:8082/`, PostgreSQL наружу не публикуется. Это отдельный Compose-проект `connecthub`, а обычный локальный `compose.yml` использует имя `connecthub-local`. Не запускайте оба одновременно на одном внешнем порту. Для остановки используйте `docker compose -f compose.aws.yml down`.

### Тесты и HTTP-проверки в разных окружениях

Командный прогон — `docker compose run --rm --build tests`. Для сохранения HTML-отчёта используйте именованный контейнер:

```sh
docker compose run --build --name connecthub-report tests
docker cp connecthub-report:/home/gradle/project/build/reports ./reports
docker rm connecthub-report
```

В CI отчёты JUnit и JaCoCo приложены как артефакты каждого архитектурного прогона. Для ручной проверки есть `requests.http`. При запуске из IDE сохранён режим Testcontainers с `RUN_INTEGRATION_TESTS=true`.

## Развёртывание на AWS

```mermaid
flowchart TB
    GH[GitHub Actions: Release] -->|Публикация образов| REG[GHCR: backend и frontend]
    USER[Браузер / HTTP-клиент] -->|TCP 8082| SG[AWS Security Group]
    subgraph EC2[ AWS EC2 · Ubuntu 24.04 ]
        subgraph NET[ Docker Compose · сеть ConnectHub ]
            WEB["frontend: Nginx :80<br/>Статический HTML, CSS, JS"]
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

Для обновления сервера после успешного Release:

```bash
cd ~/connecthub/repo
git pull --ff-only
docker compose -f compose.aws.yml pull
docker compose -f compose.aws.yml up -d
docker compose -f compose.aws.yml ps
```

На сервере `.env` содержит `APP_ENV=aws`, `APP_BIND_ADDRESS=0.0.0.0`, `APP_PORT=8082`, реквизиты БД и адреса образов с тегом `latest`. Пароль хранится только в локальном `.env`, который не следует добавлять в Git. При обновлении volume базы сохраняется.

## Интеграционный сервер

| Ресурс | Адрес |
|---|---|
| Главная страница | [ConnectHub](http://3.79.152.70:8082/) |
| Swagger UI | [/swagger-ui/index.html](http://3.79.152.70:8082/swagger-ui/index.html) |
| OpenAPI JSON | [/v3/api-docs](http://3.79.152.70:8082/v3/api-docs) |
| Health Check | [/actuator/health](http://3.79.152.70:8082/actuator/health) |
| Диагностика окружения | [/actuator/health/environment](http://3.79.152.70:8082/actuator/health/environment) |

Диагностика, Swagger UI и OpenAPI доступны без авторизации. Интеграционный сервер предназначен для демонстрации на синтетических данных; доступ к подробной диагностике в рабочей среде следует ограничивать.

## Правила разработки

Порядок PR, владельцы общих файлов и проверки для защиты `master` описаны в [плане команды](docs/TEAM.md).

1. **Структура кода.** Размещать сущности, DTO, репозитории, сервисы и HTTP-обработчики в соответствующих функциональных пакетах `user`, `referral` и `friendship`. Зависимости передавать через конструкторы. Модель данных, контракт API и взаимодействие сервисов между модулями согласовывать до реализации связанных операций. Связанные операции вызываются через сервисы с передачей зависимостей через конструкторы.
2. **Транзакции.** Использовать `TransactionManager.execute(session -> ...)` на уровне сервиса. Все репозитории одной бизнес-операции, включая репозитории разных модулей, получают общую `Session`. Создание пользователя и реферальной связи, принятие заявки и создание дружбы выполняются атомарно. Открытие сессии, commit и rollback выполняет Hibernate. Вложенные вызовы `execute` создают отдельные транзакции, поэтому связанные действия объединяются в одном вызове. DTO формировать внутри транзакции; успешный HTTP-ответ отправлять после её завершения.
3. **Валидация.** Для JSON-запросов использовать `RequestValidator.readBody(ctx, Dto.class)` и аннотации Jakarta Validation. Проверки прав, существования объектов и бизнес-ограничений выполнять в сервисах.
4. **Ошибки API.** Использовать общий `GlobalExceptionHandler` и исключения Javalin: `BadRequestResponse` (400), `UnauthorizedResponse` (401), `ForbiddenResponse` (403), `NotFoundResponse` (404), `ConflictResponse` (409), `UnsupportedMediaTypeResponse` (415). Известные нарушения ограничений БД обрабатывать после отката транзакции. Непредвиденные ошибки возвращаются как 500 с нейтральным описанием; детали остаются в серверном журнале. Пароли и другие секреты не включать в исключения и сообщения журнала.
5. **Подключение модулей.** В классе своего модуля перечислить JPA-сущности в `entities()`, зарегистрировать маршруты под `/api/` в `registerRoutes()` и описать их в `openApiPaths()`. Использовать HTTP-методы в нижнем регистре и неизменяемые описания. Список модулей задаётся в `ConnectHubApplication.start(ApplicationConfig settings)`.
6. **OpenAPI и права доступа.** Описание каждой операции включает HTTP-метод, параметры, запрос, ответы и ошибки. Текущий OpenAPI-контракт объединяет `paths`; схемы DTO описываются непосредственно в операциях. Для защищённых операций указывать обязательный заголовок `X-User-Id`. Проверять существование пользователя и его право на конкретное действие. Идентификация через заголовок предназначена для учебного прототипа; регистрация остаётся открытой.
7. **Миграции.** Размещать SQL-файлы в `src/main/resources/db/migration/` с именами `V1__description.sql`, `V2__description.sql` и далее. Согласовывать номера, изменения схемы оформлять новыми миграциями. Ограничения целостности задавать в SQL. Тестовые миграции хранить в `src/test/resources/db/test-migration/`.
8. **Логирование.** Использовать SLF4J и параметризованные сообщения (`LOG.info("Friendship accepted id={}", id)`). Успешные бизнес-операции журналировать после фиксации транзакции. Использовать INFO для значимых событий, DEBUG для локальной диагностики, WARN для отклонений и ERROR для непредвиденных сбоев. HTTP-логирование и обработка необработанных исключений выполняются общими компонентами. Пароли, токены, реферальные коды, тела запросов и персональные данные в сообщения не включать.
9. **Тесты и совместная работа.** Дополнять JUnit-тесты проверками HTTP-ответов, прав, повторных запросов и состояния БД. Использовать Mockito и Testcontainers, добавлять примеры запросов в `requests.http`. Перед отправкой изменений выполнять сборку и тесты. Изменения общих компонентов, зависимостей, CI/CD и версии согласовывать с командой.
