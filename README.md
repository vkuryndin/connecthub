# ConnectHub

ConnectHub — учебный проект сервиса друзей и реферальных приглашений. Сервис предназначен для регистрации пользователей, приглашения по реферальным ссылкам и кодам, отправки и обработки заявок в друзья, просмотра списка друзей и истории приглашений.

## Технологический стек

| Компонент | Технологии |
|---|---|
| Backend | Java 17, Javalin 7.3.0, Jetty 12.1.15, Jackson 3.3.0 |
| Работа с данными | Hibernate ORM 7.4.17.Final, HikariCP 7.1.0, PostgreSQL 19.0, Flyway 12.11.0 |
| API и диагностика | OpenAPI 3.1, Swagger UI 5.35.1, HTTP-эндпоинты диагностики |
| Frontend | Статический HTML, CSS, JavaScript, Nginx 1.30.8 (Alpine) |
| Сборка | Gradle 9.9.3, Kotlin DSL |
| Тестирование | JUnit 6.1.3, Mockito, Testcontainers 2.0.5, JaCoCo 0.8.16 |
| Инфраструктура | Docker, Docker Compose, GitHub Actions, GHCR, AWS EC2 |

## Архитектура

Backend — модульный монолит с REST API и одной базой PostgreSQL. Код разделён на функциональные пакеты: пользователи, реферальные приглашения, друзья и общая инфраструктура.

Frontend пока представляет собой **статическую HTML-страницу** с CSS и JavaScript. Она показывает состояние приложения и диагностические данные, полученные от backend. Nginx обслуживает страницу и проксирует HTTP-запросы к REST API, Swagger и диагностику. Полноценный пользовательский интерфейс не требуется по ТЗ.

## Структура проекта

```text
.
├── .github/workflows/
│   ├── ci.yml                      # Сборка и тестирование
│   ├── code-analysis.yml           # Статический анализ CodeQL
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
│   │   │   ├── common/             # Диагностика и обработка ошибок
│   │   │   ├── config/             # Конфигурация приложения и OpenAPI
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
├── Dockerfile                      # Образ backend
├── compose.yml                     # Локальный запуск
├── compose.aws.yml                 # Развёртывание на AWS
├── .env.example                    # Шаблон настроек Docker Compose
└── requests.http                   # HTTP-запросы для проверки
```

## Текущее состояние

- Настроены Javalin, подключение к PostgreSQL через HikariCP, Hibernate ORM и Flyway. Hibernate проверяет схему БД при запуске; изменения схемы выполняются миграциями.
- Реализован общий обработчик ошибок REST API в формате Problem Details (`application/problem+json`) с детализацией ошибок валидации.
- Подключены Swagger / OpenAPI и HTTP-эндпоинты диагностики. Адреса `/actuator/...` сохранены для совместимости с Nginx и проверками контейнеров. Диагностика показывает версию приложения, окружение, параметры JVM и ОС, сетевые адреса и сведения о PostgreSQL.
- Версия задаётся в файле `VERSION` и используется в Gradle, Build Info, Swagger, диагностике и тегах Docker-образов.
- Подготовлены временная HTML-страница, Docker Compose, проверки состояния контейнеров и ротация журналов (до трёх файлов по 10 МБ на контейнер).
- Настроены CI/CD и общий интеграционный сервер на AWS.

Пакеты `user`, `referral` и `friendship` подготовлены для дальнейшей разработки. Бизнес-функции и идентификация через `X-User-Id` ещё не реализованы. Полноценная аутентификация не предусмотрена ТЗ.

## Тестирование

Текущий набор — 12 автоматических тестов: 8 проверок без Docker и 4 интеграционных. Проверяются обработка ошибок, версия приложения, диагностика, подключение к PostgreSQL и выполнение миграции Flyway. Интеграционные тесты используют отдельный PostgreSQL 19.0 через Testcontainers; тестовая миграция не входит в рабочий дистрибутив.

В CI и Release запускаются все 12 тестов. Локальные команды для запуска с Docker и без него приведены в разделе «Варианты работы с проектом».

Отчёты: `build/reports/tests/test/index.html` и `build/reports/jacoco/test/html/index.html`. Для ручной проверки API используется `requests.http`.

## CI/CD

| Workflow | Запуск | Назначение |
|---|---|---|
| `ci.yml` | Push, Pull Request | Сборка дистрибутива, все тесты, отчёты Gradle и JaCoCo, публикация артефакта `ci-reports` |
| `code-analysis.yml` | Вручную | Компиляция Java-кода и статический анализ GitHub CodeQL; результаты в Code scanning alerts |
| `release.yml` | Вручную | Сборка и тестирование, создание образов backend и frontend, запуск с PostgreSQL, HTTP-проверки через Nginx, публикация проверенных образов в GHCR |

Образы: `ghcr.io/vkuryndin/connecthub` и `ghcr.io/vkuryndin/connecthub-frontend`. Для каждого публикуются теги версии из `VERSION`, `latest` и `sha-<commit>`.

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

Для сборки и разработки backend нужен JDK 17. Gradle формирует дистрибутив `build/install/connecthub/` с JAR приложения и отдельными JAR зависимостей; `build/libs/connecthub.jar` сам по себе не является автономным исполняемым JAR. Gradle отдельно устанавливать не нужно: используется Gradle Wrapper. Команды ниже выполняются из корня проекта. В Windows используется `.\gradlew.bat`, в Linux/macOS — `./gradlew`. Если требуется, в Linux/macOS выполните `chmod +x gradlew`.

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

`localpassword` — пример пароля для отдельной локальной базы. Остальные переменные шаблона можно оставить: адреса образов GHCR в `compose.yml` не используются. Не добавляйте `.env` в Git.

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

В Linux/macOS задайте те же переменные через `export` и выполните `./gradlew run`. Приложение не загружает `.env` Docker Compose автоматически: переменные нужно передать в IDE или в окружение процесса. Flyway и Hibernate работают с указанной базой. Доступны REST API, Swagger и диагностика на порту 8080; статическая страница Nginx не запускается.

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

Без Docker выполняются 8 тестов без Docker, 4 интеграционных пропускаются. При работающем Docker можно запустить все 12 тестов, включая отдельный PostgreSQL 19.0 через Testcontainers. Для этого не требуется предварительно запускать `compose.yml` или устанавливать PostgreSQL.

Windows PowerShell:

```powershell
$env:RUN_INTEGRATION_TESTS = "true"
.\gradlew.bat clean build jacocoTestReport
```

Linux/macOS:

```bash
RUN_INTEGRATION_TESTS=true ./gradlew clean build jacocoTestReport
```

Для запуска без Docker не задавайте эту переменную (в PowerShell можно выполнить `Remove-Item Env:RUN_INTEGRATION_TESTS -ErrorAction SilentlyContinue`, в Linux/macOS — `unset RUN_INTEGRATION_TESTS`). В `requests.http` выберите `@baseUrl`: `http://localhost:8080` при запуске backend из IDE, `http://localhost:8082` при запуске через Nginx или адрес AWS. Запрос главной страницы предназначен только для Nginx. Swagger доступен без авторизации.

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

На EC2 работают три контейнера. Наружу опубликован только порт Nginx `8082`; backend и PostgreSQL доступны во внутренней Docker-сети. Данные PostgreSQL сохраняются в постоянном volume `connecthub_postgres-data`.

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

Health Check и диагностика доступны без авторизации в пределах настроенного сетевого доступа. Swagger и OpenAPI также доступны без авторизации.
