# DayPlan

«Планы» — планировщик дня для Android 8.0 и новее. В расписании видны встречи по времени, на карте — порядок остановок. Заметки, фото и ссылки открываются в карточке события.

<p align="center">
  <img src="docs/screenshots/home.png" width="32%" align="top" alt="План на день с пятью событиями. Следующая остановка — Сад Тюильри">
  <img src="docs/screenshots/route.png" width="32%" align="top" alt="Пять остановок на карте Парижа в порядке посещения">
  <img src="docs/screenshots/detail.png" width="32%" align="top" alt="Карточка Лувра с временем визита, заметкой, ссылкой и местом встречи">
</p>

[Пользовательские сценарии](docs/user-scenarios.md) · [Архитектура](docs/architecture.md) · [Правила для ИИ](AGENTS.md)

## Запуск

1. Откройте корень проекта в Android Studio. Установите Android SDK Platform 36 и Build Tools 36.0.0. Для Gradle подойдёт JDK 17 или 21.
2. Выберите устройство или эмулятор с Android 8.0+ и запустите конфигурацию `app` кнопкой **Run**.

При первом запуске `debug` показывает пять событий в Париже на сегодня. В `release` календарь изначально пуст. Для загрузки карты и поиска адресов нужен интернет.

## Тесты

- [Локальные тесты](tests/unit) — `./gradlew :app:testDebugUnitTest`
- [Проверки интерфейса](tests/ui) — `./gradlew :app:connectedDebugAndroidTest` с одним подключённым тестовым эмулятором.
