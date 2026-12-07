# ConnectHub

ConnectHub — учебный проект сервиса друзей и реферальных приглашений. Сервис предназначен для регистрации пользователей, приглашения по реферальным ссылкам и кодам, отправки и обработки заявок в друзья, просмотра списка друзей и истории приглашений.

## Технологический стек

| Компонент | Технологии |
|---|---|
| Backend | Java 17, Spring Boot 4.2.0, Spring MVC, Spring Security 7.2.0 |
| Работа с данными | Spring Data JPA, Hibernate 7.4.17.Final, PostgreSQL 19.0, Flyway 12.11.0 |
| API и диагностика | springdoc-openapi 3.2.1, Swagger UI, Spring Boot Actuator |
| Frontend | Статический HTML, CSS, JavaScript, Nginx 1.30.8 (Alpine) |
| Сборка | Gradle 9.9.3, Kotlin DSL |
| Тестирование | JUnit 6.1.3, Mockito, Testcontainers 2.0.5, JaCoCo 0.8.16 |
| Инфраструктура | Docker, Docker Compose, GitHub Actions, GHCR, AWS EC2 |

## Архитектура

Backend — модульный монолит с REST API и одной базой PostgreSQL. Код разделён на функциональные пакеты: пользователи, реферальные приглашения, друзья и общая инфраструктура.

Frontend пока представляет собой **статическую HTML-страницу** с CSS и JavaScript. Она показывает состояние приложения и диагностические данные, полученные от backend. Nginx обслуживает страницу и проксирует HTTP-запросы к REST API, Swagger и Actuator. Полноценный пользовательский интерфейс предстоит реализовать.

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
│   │       ├── application.yml     # Настройки приложения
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

- Настроены Spring Boot, подключение к PostgreSQL, JPA и Flyway. Hibernate проверяет схему БД при запуске; изменения схемы выполняются миграциями.
- Реализован общий обработчик ошибок REST API на основе `ProblemDetail` с детализацией ошибок валидации.
- Подключены Swagger / OpenAPI и Actuator. Диагностика показывает версию приложения, окружение, параметры JVM и ОС, сетевые адреса и сведения о PostgreSQL.
- Версия задаётся в файле `VERSION` и используется в Gradle, Build Info, Swagger, диагностике и тегах Docker-образов.
- Подготовлены временная HTML-страница, Docker Compose, проверки состояния контейнеров и ротация журналов (до трёх файлов по 10 МБ на контейнер).
- Настроены CI/CD и общий интеграционный сервер на AWS.

Пакеты `user`, `referral` и `friendship` подготовлены для дальнейшей разработки. Spring Security подключён; прикладная аутентификация, JWT и бизнес-функции ещё не реализованы.

## Тестирование

Текущий набор — 12 автоматических тестов: 8 модульных и 4 интеграционных. Проверяются обработка ошибок, версия приложения, диагностика, подключение к PostgreSQL и выполнение миграции Flyway. Интеграционные тесты используют отдельный PostgreSQL 19.0 через Testcontainers; тестовая миграция не входит в рабочий JAR.

Сборка и отчёт о покрытии (Windows PowerShell):

```powershell
.\gradlew.bat clean build jacocoTestReport
```

При наличии Docker для запуска интеграционных тестов установите `$env:RUN_INTEGRATION_TESTS = "true"` перед сборкой. В Linux/macOS используйте `RUN_INTEGRATION_TESTS=true ./gradlew clean build jacocoTestReport`. Без этой переменной интеграционные тесты пропускаются. В CI и Release она включена.

Отчёты: `build/reports/tests/test/index.html` и `build/reports/jacoco/test/html/index.html`. Для ручной проверки API используется `requests.http`.

## Линтинг

Checkstyle проверяет Java-код приложения и тестов. Для запуска используйте
`bash ./gradlew lint` в Linux/macOS или `.\gradlew.bat lint` в Windows.
Отчёты сохраняются в `build/reports/checkstyle/`.

## Локальный анализ CodeQL

Запускайте анализ вручную перед `git push`, чтобы проверить текущую рабочую копию, включая незакоммиченные изменения Java-кода. Как и `code-analysis.yml`, скрипт собирает базу CodeQL для Java/Kotlin при чистой компиляции кода приложения и тестов (`clean compileJava compileTestJava`) и запускает стандартный набор запросов GitHub Code Scanning (`java-code-scanning.qls`).

1. В Linux (на Windows можно использовать WSL с Ubuntu) установите JDK 17 и добавьте `codeql` из [CodeQL Bundle](https://github.com/github/codeql-action/releases?q=codeql-bundle) в `PATH`. Для совпадения версий анализатора и запросов скачайте выпуск Bundle той же версии, которую `github/codeql-action/init` указывает в журнале workflow. Установку можно проверить командой `codeql version`.
2. Пока доступна сеть, выполните `bash ./gradlew --no-daemon --no-build-cache clean compileJava compileTestJava`, чтобы Gradle Wrapper загрузил дистрибутив Gradle, плагины и зависимости. Если зависимости изменились, повторите этот шаг.
3. Из корня проекта запустите:

   ```bash
   bash scripts/codeql-local.sh
   ```

Gradle работает с `--offline`, а CodeQL использует запросы из установленного Bundle. Отчёт последнего успешного анализа сохраняется в `.codeql/java.sarif` и не отправляется в GitHub. Его можно открыть в просмотрщике SARIF или посмотреть список находок в `runs[].results`. Код выхода `0` означает, что отчёт сформирован, даже если в нём есть находки.

## CI/CD

| Workflow | Запуск | Назначение |
|---|---|---|
| `ci.yml` | Push, Pull Request | Сборка JAR, все тесты, отчёты Gradle и JaCoCo, публикация артефакта `ci-reports` |
| `lint.yml` | Вручную | Проверка Java-кода приложения и тестов с помощью Checkstyle |
| `code-analysis.yml` | Вручную | Компиляция Java-кода и статический анализ GitHub CodeQL; результаты в Code scanning alerts |
| `release.yml` | Вручную | Сборка и тестирование, создание образов backend и frontend, запуск с PostgreSQL, HTTP-проверки через Nginx, публикация проверенных образов в GHCR |

Образы: `ghcr.io/vkuryndin/connecthub` и `ghcr.io/vkuryndin/connecthub-frontend`. Для каждого публикуются теги версии из `VERSION`, `latest` и `sha-<commit>`.

Для выпуска новой версии необходимо изменить `VERSION`, сделать commit и push, затем запустить Release в GitHub Actions. Развёртывание на AWS выполняется вручную.

## Локальный запуск

**Из IntelliJ IDEA.** Импортировать проект Gradle с JDK 17, создать базу `connecthub` в PostgreSQL 19.0 и указать в Run Configuration переменные окружения:

```dotenv
DB_URL=jdbc:postgresql://localhost:5432/connecthub
DB_USERNAME=appuser
DB_PASSWORD=<пароль PostgreSQL>
APP_ENV=local
```

Если PostgreSQL находится на отдельной машине, указать её адрес в `DB_URL`. Запустить Gradle-задачу `bootRun` (или `ConnectHubApplication` после генерации Build Info задачей `bootBuildInfo`). Backend доступен на `http://localhost:8080`.

**Через Docker Compose.** Скопировать `.env.example` в `.env`, задать пароль PostgreSQL и установить `APP_ENV=docker`, `APP_BIND_ADDRESS=127.0.0.1`, `APP_PORT=8082`. Собрать JAR и запустить контейнеры:

```powershell
.\gradlew.bat clean bootJar
docker compose up -d --build
```

Главная страница: `http://localhost:8082/`. Локальный PostgreSQL доступен на `127.0.0.1:55432` (порт задаётся через `DB_PORT`).

## Развёртывание на AWS

```mermaid
flowchart TB
    GH[GitHub Actions: Release] -->|Публикация образов| REG[GHCR: backend и frontend]
    USER[Браузер / HTTP-клиент] -->|TCP 8082| SG[AWS Security Group]
    subgraph EC2[ AWS EC2 · Ubuntu 24.04 ]
        subgraph NET[ Docker Compose · сеть ConnectHub ]
            WEB["frontend: Nginx :80<br/>Статический HTML, CSS, JS"]
            API["app: Spring Boot :8080"]
            DB[("db: PostgreSQL 19.0 :5432")]
            VOL[("Volume: postgres-data")]
            WEB -->|REST API, Swagger, Actuator| API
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

Health Check и диагностика доступны без авторизации в пределах настроенного сетевого доступа. Swagger пока использует стандартную авторизацию Spring Security (`user` и пароль из журнала запуска backend).
