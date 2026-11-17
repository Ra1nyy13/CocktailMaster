# Сервер CocktailMaster

Каркас Kotlin/JVM + Ktor из официального генератора встроен как модуль `:server`.
Используется один Gradle Wrapper в корне проекта, JDK toolchain 21.
Версии плагинов и зависимостей сохранены из архива генератора.

Из корня проекта:

```bash
./gradlew :server:build
./gradlew :server:run
```

По умолчанию сервер слушает `http://127.0.0.1:8080`.
Адрес и порт задаются переменными `HOST` и `PORT`.
Доступны демонстрационные маршруты `/` и `/json/kotlinx-serialization`.

Каталоги `config`, `database`, `dto`, `repository`, `service`, `routes`,
`plugins`, а также `src/main/resources/db/migration` подготовлены для
дальнейшей реализации. Подключение БД, миграции, CRUD и административная
авторизация пока не реализованы.
