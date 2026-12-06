# Расписание транспорта

Android-приложение на **Kotlin + Jetpack Compose**: расписание городского общественного транспорта
с поиском остановок и маршрутов, ближайшими отправлениями с обратным отсчётом, избранным и офлайн-режимом.
Дисциплина «Технологии разработки мобильных приложений».

## Возможности
- регистрация и вход (пароль хранится в виде соли + SHA-256 в Room);
- поиск остановок и маршрутов, расписание остановки с фильтром по маршруту;
- карточка маршрута со списком остановок и индикатором прогресса;
- избранные остановки и маршруты (отдельно для каждого пользователя);
- загрузка расписания по REST API (Retrofit), кэш в Room, резервное расписание в `assets/schedule.json`;
- расписание зависит от дня недели: на экране остановки выбирается день (Пн–Вс), на главной показываются только маршруты, которые ходят сегодня;
- тёмная тема, обновление расписания вручную.

## Экраны (6)
1. Вход / регистрация 2. Главная (поиск) 3. Расписание остановки 4. Маршрут 5. Избранное 6. Настройки.
Навигация: нижнее меню (Главная / Избранное / Настройки) и переходы между экранами (Navigation Compose).

## Кастомные UI-компоненты (`ui/Components.kt`)
- `DepartureCard` — карточка рейса с живым обратным отсчётом, плавной сменой цвета и мигающим индикатором.
- `RouteLine` — линия маршрута (Canvas) с анимированным закрашиванием участков и пульсацией выбранной остановки.

## Архитектура
MVVM: `ui` (Compose-экраны) → `viewmodel` (StateFlow) → `data.repo` (репозитории) → `data.local` (Room) / `data.remote` (Retrofit).
Зависимости создаются вручную в `AppContainer`. Источник истины для UI — база Room.

```
app/src/main/java/com/example/transportschedule/
├── data/local   — Room: сущности, DAO, база
├── data/remote  — Retrofit API и DTO
├── data/repo    — TransportRepository, AuthRepository, SessionStore (SharedPreferences)
├── domain       — ScheduleUtils, Validators, PasswordHasher (чистая логика, покрыта тестами)
├── viewmodel    — ViewModel экранов
└── ui           — тема, компоненты, экраны, навигация
```

## Библиотеки
Jetpack Compose (Material 3), Navigation Compose, Lifecycle ViewModel, Room (+KSP), Retrofit + Gson,
Kotlin Coroutines/Flow, R8/ProGuard, JUnit 4.

## Установка и запуск
1. Установите Android Studio (Ladybug или новее) и JDK 17.
2. Откройте папку проекта (**File → Open**), дождитесь синхронизации Gradle.
3. Запустите конфигурацию `app` на эмуляторе или устройстве (Android 8.0+, API 26).
4. При первом запуске зарегистрируйтесь. Без доступного сервера загрузится встроенное расписание.

### Подключение REST API
В `app/build.gradle.kts` замените `BASE_URL` на адрес, по которому доступен файл `schedule.json`
(например, залейте его в свой репозиторий GitHub и используйте адрес `raw.githubusercontent.com`).
Формат файла см. в `app/src/main/assets/schedule.json`.

## Обфускация
Release-сборка использует R8: `isMinifyEnabled = true`, `isShrinkResources = true`, правила в `app/proguard-rules.pro`.
Сборка: **Build → Select Build Variant → release** или `./gradlew assembleRelease`.
Для публикации замените debug-подпись на собственный keystore.

## Тесты
Модульные тесты (`app/src/test`): `./gradlew testDebugUnitTest` (расчёт ближайших рейсов, парсинг времени,
валидация, хеширование паролей).

## Формат schedule.json
```json
{
  "stops":  [{"id": 1, "name": "Остановка", "district": "→ следующая"}],
  "routes": [{"id": 1, "number": "22", "type": "BUS", "name": "А — Б", "stopIds": [1, 2, 3]}],
  "trips":  [{"routeId": 1, "stopId": 1, "days": [1,2,3,4,5], "times": ["06:00", "06:30"]}]
}
```
`days` — дни недели ISO (1 = Пн … 7 = Вс); если поле не указано, рейсы ходят ежедневно.
Файл для Санкт-Петербурга собирается из официального GTFS-фида скриптом `gtfs_to_schedule.py`.
