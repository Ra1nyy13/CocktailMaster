# Практика № 15. Сетевой слой CocktailMaster

Цель — получать и проверять данные собственного Ktor Backend и TheCocktailDB из Android. Практика покрывает критерии Retrofit, DTO, маппинга, перехватчиков, таймаутов, проверки подключения, типизированных сетевых ошибок и тестов. Исходная точка `feature/android-network` — `main` на `8f24e8e`. В ней уже присутствует `da435e2` с исправлениями Domain и Android workflow с тремя триггерами. GitLab и GitHub вернули одинаковый SHA `main`.

## Архитектура и зависимости

`:data` содержит пакеты `remote` для Retrofit API и DTO, `mapper` для преобразований, `repository` для трёх адаптеров, `installation` и `device` для платформенных источников, `di` для объектов Hilt. `:app` связывает пять сетевых Use Cases через Hilt. Сборка debug проверяет все привязки через `NetworkGraphCheck`. Граф создаёт объекты по запросу и сам не запускает HTTP.

```mermaid
flowchart LR
    App[":app · Hilt и Use Cases"] --> Domain[":domain · Контракты и модели"]
    App --> Data[":data · Сетевые адаптеры"]
    Data --> Domain
    Data --> Backend["Ktor Backend"]
    Data --> External["TheCocktailDB V1"]
```

Мобильная сборка использует Retrofit и официальный Kotlin Serialization Converter 3.0.0, OkHttp BOM, клиент, Logging Interceptor и MockWebServer 4.12.0, Kotlin Serialization JSON 1.9.0 и плагин 2.2.21. Для JVM-тестов Data используются Kotlin Test, JUnit Jupiter 5.13.4, Coroutines Test 1.10.2 и Turbine 1.2.1. Hilt 2.57.2 и KSP 2.2.21-2.0.4 остались на версиях проекта. [Retrofit](https://square.github.io/retrofit/) · [OkHttp](https://square.github.io/okhttp/) · [Hilt](https://developer.android.com/training/dependency-injection/hilt-android)

## API, DTO и модели

| Репозиторий | HTTP | Преобразование |
|---|---|---|
| `IngredientCatalogRepositoryImpl` | `GET ingredients?limit&offset`, `GET ingredients/{id}` | Страница и ингредиент Ktor. Проверяются UUID, категория, название, `assetKey`, уникальность действий и обязательный `ADD`. Ключ справочника приводится к каноническому UUID |
| `RecipeGenerationRepositoryImpl` | `POST generate` с JSON `ingredientIds` | Серверные UUID и порядок сохраняются, количества преобразуются в `Measured`, строки имеют `IMPORTED`. Метод и оба вида шагов читаются по enum и дискриминатору `type`. Domain проверяет инварианты результата и создаёт `ImportedRecipe` |
| `CocktailCatalogRepositoryImpl` | `search.php?s`, `filter.php?i`, `lookup.php?i`, `filter.php?c` и `filter.php?a` | Краткие ответы требуют ID и название. Подробный результат преобразуется в `CocktailRecipe`, проверяется существующим валидатором и передаётся `GetExternalRecipeUseCase` |

При десериализации неизвестные поля игнорируются. Обязательные поля и неизвестные значения enum проверяются. `BigDecimalSerializer` валидирует лексему JSON number и передаёт её в `BigDecimal` с исходной точностью. Строковые числа, неверный синтаксис и непредставимый показатель дают `InvalidResponse`. Для генерации разрешён `STRUCTURED`; поддержаны `INGREDIENT` и `MIXING`.

Страница ингредиентов начинается с `offset=0`, `limit=100`. Ответ обязан вернуть запрошенные `limit` и `offset`, а его `items` должны укладываться в объявленный `total`. Смещение увеличивается на фактическое количество строк. При одинаковом каноническом UUID сохраняется первая запись и её порядок. Последнее полученное `total` определяет конец. Пустая страница допустима, когда её смещение уже достигло `total`, например после уменьшения справочника. Преждевременная пустая страница, ошибка следующей страницы или превышение 100 страниц возвращают ошибку. Внутри страницы Ktor согласует данные с `total`, а разные запросы могут видеть разные снимки. Клиент устраняет повторы, при конкурентных изменениях возможны пропуски.

В TheCocktailDB `drinks: null` и `drinks: []` означают отсутствие результатов. Отсутствующее поле, другое значение оболочки, несколько записей lookup или другой ID дают `InvalidResponse`. Состав строится из всех 15 пар по исходным индексам с пропуском пустых названий. Меры `2 oz`, `1/2 cup`, `30 ml` и другие непустые значения сохраняются как `OriginalText`. Пустые меры становятся `Unknown`. Имена и инструкции сохраняются на исходном языке. Метод остаётся `null`, план последовательный, локальные UUID назначаются снимку и его строкам. При повторном lookup допустим другой UUID снимка, дедупликация избранного использует внешний ID. Рецепт без инструкции или с менее чем двумя ингредиентами возвращает `InvalidResponse`.

`getFeatured()` выбирает первые 12 уникальных карточек категории `Cocktail` в порядке ответа. `ALCOHOLIC` и `NON_ALCOHOLIC` используют отдельные `filter.php?a` запросы. Для отсутствующего `strAlcoholic` тип выводится из выбранного endpoint, неизвестное явное значение остаётся `UNKNOWN`, явное противоречие возвращает `InvalidResponse`. Поиск и фильтрация пока независимы. Учебный доступ V1 подходит для разработки и образовательного использования. Условия выпуска приложения в магазине уточняются отдельно. [Документация TheCocktailDB](https://www.thecocktaildb.com/api.php)

## HTTP, таймауты и ошибки

| Клиент | Connect | Read | Write | Call |
|---|---:|---:|---:|---:|
| Backend · каталог | 10 с | 20 с | 10 с | 30 с |
| Backend · генерация | 10 с | 70 с | 10 с | 70 с |
| TheCocktailDB | 10 с | 20 с | 10 с | 30 с |

Call timeout относится к одному запросу. Генератор учитывает общий серверный предел 60 секунд из OpenAPI. Клиент генерации отключает повторы соединений и перенаправления, использует одноразовое тело `isOneShot()` и стандартный пустой Authenticator. Это блокирует follow-up отправку тела, в том числе при 503 с `Retry-After: 0`. Разрыв после отправки не сообщает клиенту, принял ли сервер запрос. Повтор требует нового действия пользователя.

В debug Logging Interceptor выводит только метод, статус или факт ошибки. URL, query, заголовки и тела вырезаются, заголовки `Authorization`, `Cookie` и `X-Installation-ID` дополнительно отмечены для маскировки. Для Backend может появиться валидный UUID `X-Request-ID`. Release создаёт клиентов без HTTP-логгера. TLS использует штатную проверку сертификатов и имени хоста.

| Условие | DomainError |
|---|---|
| DNS, отказ соединения, отсутствие маршрута | `NetworkUnavailable` |
| Таймаут сокета или вызова, HTTP 408/504 | `Timeout` |
| Успех без тела, повреждённый JSON, неизвестный enum или нарушение структуры | `InvalidResponse` |
| 400 с `INVALID_REQUEST` | `Validation(InvalidServerRequest)` |
| Другой 400, 401/403, TLS, неожиданный протокольный сбой | `Unexpected` |
| 404 | `GET ingredients/{id}` возвращает `Success(null)` при полном ответе OpenAPI с `INGREDIENT_NOT_FOUND`. Прочие 404 Backend дают `InvalidResponse`. Для HTTP 404 TheCocktailDB сохраняется `NotFound` |
| 422 | `POST generate` с подтверждённым `INVALID_INGREDIENT_SELECTION` даёт `Validation`, включая `UnknownSelectedIngredient`. Неподтверждённый или нерелевантный 422 даёт `Unexpected` |
| 429 | `RateLimited` |
| 502 с `INVALID_GENERATION_RESULT` | `InvalidResponse` |
| Другие 5xx, включая недоступность генерации | `ServiceUnavailable`, для 503 с допустимой задержкой — `ServiceUnavailableWithRetry` |
| UUID установки не удалось сохранить | `Storage`, POST блокируется |

`Retry-After` принимается как положительное целое количество секунд. Переполнение, ноль, отрицательное значение и произвольная строка игнорируются. Для исчезнувшего ингредиента индекс и UUID извлекаются только из проверенного поля `ingredientIds[n]` и исходного списка. Серверный текст остаётся в Data. Исполнитель закрывает тело HTTP-ошибки, в том числе при отмене. Успешные ответы TheCocktailDB с `drinks: null` или `drinks: []` сохраняют прежнюю семантику поиска и просмотра рецепта.

`ConnectivityObserver` подписывается на события сети по умолчанию и читает начальный снимок вне `NetworkCallback`. Событие, пришедшее до завершения чтения, имеет приоритет над снимком. При смене сети `onAvailable` запоминает новую сеть, статус вычисляется из `INTERNET` и `VALIDATED`, полученных в `onCapabilitiesChanged`. События прежней сети игнорируются, а потеря текущей сети даёт `UNAVAILABLE`. `callbackFlow` освобождает подписку при отмене и отсекает повторяющиеся статусы через `distinctUntilChanged`. HTTP-клиенты выполняют запросы независимо от этих статусов. [Документация Android NetworkCallback](https://developer.android.com/reference/android/net/ConnectivityManager.NetworkCallback)

## UUID установки и локальная разработка

UUID создаётся лениво при первом POST генерации. Единственный Hilt-провайдер синхронизирует чтение и запись; `SharedPreferences.commit()` выполняется на потоке OkHttp до отправки. Повреждённое значение заменяется, при сбое записи неиспользованный UUID остаётся неподтверждённым до удачного `commit`. Заголовок добавляется только для точного URL и метода генерации.

Файл `cocktailmaster_installation.xml` исключён через `fullBackupContent` для Android 11 и ниже, через `dataExtractionRules` для облака и переноса Android → Android. Перенос между платформами требует пакета и команды приложения iOS, которого у проекта нет. [Android Auto Backup](https://developer.android.com/identity/data/autobackup)

Backend по умолчанию использует `https://cocktailmaster-ina0.onrender.com/api/v1/`. Переопределение доступно только в debug. Для эмулятора и физического устройства подходят следующие команды.

```sh
./gradlew :app:assembleDebug -Pcocktailmaster.backendUrl=http://10.0.2.2:8080/api/v1/
adb reverse tcp:8080 tcp:8080
./gradlew :app:assembleDebug -Pcocktailmaster.backendUrl=http://127.0.0.1:8080/api/v1/
```

Для доступа по локальной сети предложено использовать HTTPS с доверенным сертификатом. Debug cleartext разрешён только для `localhost`, `127.0.0.1` и `10.0.2.2`. В release используется штатный запрет cleartext. URL проверяются перед созданием Retrofit.

## Тесты и приёмка

Автоматические тесты Data работают с JSON-фикстурами, MockWebServer и подставными хранилищами. Тесты Connectivity проверяют вычисление статуса, эмиссии и снятие подписки, а физическое переключение Android-сети в тестах не имитируется. Исключения резервного копирования проверяются по ресурсам и merged manifest. Обычный тестовый набор исключает тег `network-smoke`. Для явного read-only запуска из `android/`:

```sh
./gradlew :data:testDebugUnitTest -PnetworkSmoke=true --tests '*NetworkSmokeTest' --rerun-tasks
```

Реальная генерация не запускалась для сохранения квоты. Клиентский контракт проверен через MockWebServer. После отдельного согласования ручной POST выполняется один раз, с сохранённым UUID установки и двумя фактическими UUID из ответа каталога. Команда отправляет один запрос.

```sh
curl --fail-with-body --max-time 70 \
  -H "X-Installation-ID: $INSTALLATION_ID" \
  -H 'Content-Type: application/json' \
  --data "$(jq -cn --arg first "$INGREDIENT_ID_1" --arg second "$INGREDIENT_ID_2" '{ingredientIds: [$first, $second]}')" \
  https://cocktailmaster-ina0.onrender.com/api/v1/generate
```

| Проверка | Фактический результат |
|---|---|
| Исходный Domain на копии `8f24e8e` | 128 тестов, 0 падений, ошибок и пропусков |
| Domain и Data до ревью `a6da070` | 129 + 117 обычных тестов, 0 падений, ошибок и пропусков по отчётам JUnit XML |
| Read-only HTTP через curl | HTTP 200 на `/health`, странице ингредиентов, поиске Mojito и подборке Cocktail |
| Opt-in Retrofit smoke | 2 теста прошли. Backend вернул 3 ингредиента, TheCocktailDB — 4 результата поиска, валидный `ImportedRecipe` и 12 карточек подборки. Первый объединённый запуск вернул ошибку чтения каталога, повторные проверки по сервисам прошли |
| Чистая Android-сборка | `ktlintCheck`, тесты Domain и Data, Lint и debug APK прошли. Lint App — 0 ошибок и 19 предупреждений. Lint Data — 0 ошибок и 1 предупреждение о KTX |
| Запуск debug APK | Установка и холодный запуск MainActivity подтверждены на OPPO CPH2127 с Android API 31 |
| Release | Собран `app-release-unsigned.apk`. Выпуск проверен с заданным локальным debug URL. В release `BACKEND_OVERRIDE = null`, `DEBUG = false`, логгер отсутствует в скомпилированном Hilt-провайдере |
| Merged manifest | В обоих вариантах присутствуют сетевые разрешения и правила backup. Запрет cleartext действует в release, debug использует XML с тремя разрешёнными хостами |
| Разрешение зависимостей | Gradle подтвердил Retrofit и конвертер 3.0.0, OkHttp и Logging Interceptor 4.12.0, Serialization JSON 1.9.0. В `compileClasspath` и `runtimeClasspath` Domain входят Kotlin, Coroutines и транзитивные JVM-аннотации |

Предупреждение Lint Data предлагает KTX-обёртку `SharedPreferences.edit`. Провайдер использует обычный `commit()`, чтобы проверить возвращаемый результат записи перед отправкой UUID. Lint потребовал указать `includeSubdomains="false"` явно для debug-хостов. Эту проверку исправили в XML.

Итоговые команды из `android/`.

```sh
./gradlew ktlintFormat
./gradlew --no-daemon clean ktlintCheck :domain:check :data:testDebugUnitTest :data:lintDebug :app:lintDebug :app:assembleDebug
./gradlew :domain:test --rerun-tasks
./gradlew :data:testDebugUnitTest --rerun-tasks
./gradlew :app:assembleRelease :data:generateDebugBuildConfig -Pcocktailmaster.backendUrl=http://127.0.0.1:8080/api/v1/
./gradlew :domain:dependencies --configuration compileClasspath
./gradlew :domain:dependencies --configuration runtimeClasspath
./gradlew :data:dependencyInsight --configuration debugRuntimeClasspath --dependency retrofit
./gradlew :data:dependencyInsight --configuration debugRuntimeClasspath --dependency okhttp
./gradlew :data:dependencyInsight --configuration debugRuntimeClasspath --dependency serialization-json
```

JUnit XML находится в `android/domain/build/test-results/test/` и `android/data/build/test-results/testDebugUnitTest/`. Отчёт Data создаётся в `android/data/build/reports/tests/testDebugUnitTest/`.

### Повторная проверка после ревью `a6da070`

Для сети покрыты смена Wi-Fi → мобильная сеть, запоздалые события старой сети, потеря текущей сети и гонка начального снимка с callback. Для HTTP покрыты подтверждённое отсутствие ингредиента, различные тела 404, бизнес-код 422 вне генерации и закрытие тела ответа при отмене.

| Команда из `android/` | Фактический результат |
|---|---|
| `./gradlew --offline :domain:test --rerun-tasks` | 129 тестов прошли |
| `./gradlew --offline :data:testDebugUnitTest --rerun-tasks` | 127 тестов прошли, включая 10 новых регрессий |
| `./gradlew --offline --no-daemon clean ktlintCheck :domain:check :data:testDebugUnitTest :data:lintDebug :app:lintDebug :app:assembleDebug` | Чистая сборка прошла, debug APK собран. Lint App — 0 ошибок и 5 предупреждений, Lint Data — 0 ошибок и 1 предупреждение |
| `./gradlew --offline :app:assembleRelease` | Собран unsigned release APK. Manifest по-прежнему запрещает cleartext, в release BuildConfig локальный URL отсутствует |

JUnit XML подтверждает 0 падений, ошибок и пропусков в Domain и Data. ADB не обнаружил подключённого устройства. Проверка смены сети после ревью выполнена на JVM с детерминированными событиями. Реальные smoke-запросы и генерация в повторный прогон не входили.

В Domain добавлены `ConnectivityObserver`, два типа алкогольности, необязательное свойство `CocktailPreview`, параметр `getFeatured` со значением по умолчанию и типизированные сведения для сетевых ошибок. Локальный CRUD, Room, полноценные экраны, поиск с комбинированным фильтром и датчик относятся к следующим этапам. Android CI сохраняет `push` в `main`, `pull_request` в `main` и `workflow_dispatch` и добавляет локальные Data-тесты и отчёты. Облачный запуск для этой ветки подтверждается после публикации.

Сетевой слой готов к подключению к Presentation с типизированными результатами и проверенной HTTP-интеграцией. [OpenAPI Backend](openapi.yaml) · [Domain](14-android-domain.md) · [Конфигурация сборки](android-build.md)
