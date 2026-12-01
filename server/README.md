# Сервер CocktailMaster

Модуль `:server` использует Ktor, PostgreSQL и JDK 21. Выполняйте команды из корня проекта. Сервер применяет миграции Flyway при запуске. Для первого запуска подготовьте пустую базу и пользователя с правом создавать таблицы в её схеме.

## Локальный запуск

Передайте настройки через окружение терминала или Gradle Run Configuration. Файл `.env` автоматически не загружается.

| Переменная | Назначение |
|---|---|
| `DB_URL` | JDBC URL рабочей базы, например `jdbc:postgresql://127.0.0.1:5432/cocktailmaster` |
| `DB_USER`, `DB_PASSWORD` | Имя и пароль пользователя PostgreSQL |
| `ADMIN_TOKEN` | Секрет для административных запросов |
| `HOST`, `PORT` | Адрес и порт HTTP, по умолчанию `127.0.0.1:8080` |
| `GENERATION_ENABLED` | По умолчанию `false`. При true требуются GEMINI_API_KEY и GEMINI_MODEL |
| `JAVA_HOME` | Путь к JDK 21 для запуска Wrapper |

```bash
./gradlew :server:run
```

## Каталог

Публичные `GET /api/v1/ingredients?limit=50&offset=0` и `GET /api/v1/ingredients/{id}` возвращают ингредиенты с категорией и разрешёнными действиями. Страница отсортирована по UUID, допустимый limit от 1 до 100.

Для POST, PUT и DELETE передавайте заголовок `Authorization: Bearer <ADMIN_TOKEN>`. POST принимает UUID, название, код категории, массив уникальных действий с обязательным ADD и необязательный assetKey.

```json
{"id":"86dc7119-4143-4852-8dfd-a37297df0779","name":"Лимон","categoryCode":"FRUIT","allowedActions":["ADD","SLICE"]}
```

POST на `/api/v1/ingredients` возвращает 201 и Location. PUT на адрес из Location полностью заменяет изменяемые поля. Передавайте UUID в пути и указывайте assetKey в теле, включая явный null. DELETE по этому адресу возвращает 204. Каждый ответ содержит серверный X-Request-ID. При отключённой генерации `POST /api/v1/generate` возвращает 503 с кодом GENERATION_UNAVAILABLE. Полный контракт приведён в [OpenAPI](../docs/openapi.yaml).

## Проверка

Подготовьте отдельную пустую PostgreSQL-базу для тестов. Задайте `TEST_DB_URL`, `TEST_DB_USER` и `TEST_DB_PASSWORD`. Тесты применяют миграции, проверяют начальный каталог и создают временные ингредиенты.

```bash
./gradlew :server:build
```

Для ручной проверки запустите сервер, создайте ингредиент через POST, прочитайте его по Location и измените через PUT. Перезапустите сервер с той же базой, повторите GET и проверьте поля и действия. Удалите ингредиент через DELETE и сверьте total и исходные UUID каталога со значениями до создания.

## Генерация и Render

Укажите GEMINI_API_KEY и GEMINI_MODEL (имя доступной модели Gemini с поддержкой
структурированного JSON), затем установите GENERATION_ENABLED=true. Запрос
POST /api/v1/generate принимает X-Installation-ID и массив ingredientIds.
Суточные пределы UTC — 50 вызовов на сервер и 5 на установку.

В корне проекта находятся Dockerfile и render.yaml для одного веб-сервиса и
внутренней базы Render Postgres. При первом запуске Flyway применяет миграции.
Blueprint передаёт DB_HOST, DB_PORT и DB_NAME вместо локального DB_URL.
GET /health проверяет процесс Ktor. Бесплатная база Render действует 30 дней.

Откройте каталог bruno в Bruno. Для окружения render заполните baseUrl
публичным HTTPS-адресом без завершающего слеша. Задайте installationId своим
UUID. Выполните Catalog перед Generate, чтобы получить ID двух ингредиентов.

## Автоматизированная проверка API

Для интеграционных тестов задайте переменные `TEST_DB_URL`, `TEST_DB_USER`
и `TEST_DB_PASSWORD`. Используется локальная БД `cocktailmaster_test`.
Пример URL — `jdbc:postgresql://127.0.0.1:5432/cocktailmaster_test`.
Пользователю БД нужны права на создание временной схемы.

Для прогона коллекции нужен Bruno CLI 4.4.0 (`npm install --global @usebruno/cli@4.4.0`).
Если `bru` установлен вне PATH, задайте `BRUNO_EXECUTABLE`.

```bash
./gradlew :server:test --rerun-tasks
./gradlew :server:brunoTest
```

Задача `brunoTest` поднимает локальный сервер, подключает временную схему
и проверяет коллекцию с подставным провайдером рецептов. После прогона
схема удаляется. JUnit-отчёт сохраняется в `server/build/reports/bruno/junit.xml`.
