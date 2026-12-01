# Сборки CocktailMaster

Сервер и Android-клиент хранятся в одном репозитории. Каждая сборка имеет собственные Gradle Wrapper, settings.gradle.kts и каталог версий. В Android Studio для разработки клиента открывают каталог android/.

Корневая сборка содержит :server и запускается командой ./gradlew :server:build. Для неё достаточно JDK и тестовой PostgreSQL.

Мобильная сборка запускается из android/ командой ./gradlew :app:assembleDebug. Модуль :app содержит Compose UI и конфигурацию Hilt и зависит от :domain и :data. Android-библиотека :data зависит от :domain. Модуль :domain использует только Kotlin/JVM.

Граница интеграции клиента и сервера — HTTPS API по спецификации docs/openapi.yaml. Сборки независимы, общих модулей, Composite Build и переключателя serverOnly нет.
