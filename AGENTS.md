# DayPlan

## Навыки, использованные при разработке

- Интерфейс и навигация — `compose-state-and-effects`, `compose-animations`, `navigation-3`.
- Состояние и фоновые операции — `kotlin-concurrency-and-flow`.
- Сборка и тесты — `gradle-run`, `testing-setup`, `compose-ui-testing-patterns`, `android-emulator-qa`.
- Производительность — `jetpack-compose-performance`, `android-performance`.

## Обязательные правила для ИИ

1. Сверяй изменения со [сценариями](docs/user-scenarios.md) и [архитектурой](docs/architecture.md). При изменении поведения обновляй документацию и тесты в том же коммите.
2. Меняй события только через `PlanViewModel` и `PlanRepository`. Не дублируй правила `DaySchedule` в интерфейсе.
3. Сохраняй совместимость с прежним форматом `plans.json`. Не затирай данные при ошибке чтения и не закрывай редактор при ошибке записи.
4. Не добавляй демоданные в `release` и не запрашивай доступ к геопозиции или всей галерее. Не включай ключи и `local.properties` в Git.
5. Перед коммитом выполни `./gradlew :app:testDebugUnitTest :app:assembleDebug`. После изменений UI прогони `./gradlew :app:connectedDebugAndroidTest` на тестовом эмуляторе. Сообщай о пропущенных и упавших проверках.
