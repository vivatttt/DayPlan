# Архитектура

DayPlan — один Android-модуль `:app` на Kotlin и Jetpack Compose. Экраны передают действия в модель и получают обновлённое состояние через `StateFlow`.

| Компонент | Ответственность |
| --- | --- |
| [MainActivity](../app/src/main/java/ru/dayplan/MainActivity.kt) | Связывает три экрана через Navigation 3. Карточка и редактор получают событие по ID. |
| [HomeScreen](../app/src/main/java/ru/dayplan/HomeScreen.kt), [EditorScreen](../app/src/main/java/ru/dayplan/EditorScreen.kt), [DetailScreen](../app/src/main/java/ru/dayplan/DetailScreen.kt) | Показывают план дня, форму и карточку. Режим карты и черновик хранятся в Compose. |
| [PlanViewModel](../app/src/main/java/ru/dayplan/PlanViewModel.kt) | Объединяет события, выбранный день и текущее время. Восстанавливает день из `SavedStateHandle` и отслеживает результат записи. |
| [DaySchedule](../app/src/main/java/ru/dayplan/DaySchedule.kt) | Отбирает события дня, сортирует по началу и определяет активное событие на сегодня. |
| [PlanRepository](../app/src/main/java/ru/dayplan/PlanRepository.kt) | Создаёт, обновляет, завершает и удаляет события по ID. При завершении внутри `updateData` проверяет, что событие существует и `completed == false`. Установить `completed = true` можно на любую дату. Изменения записываются атомарно в локальный `plans.json` через Jetpack DataStore. |

## Данные и карта

- [Событие](../app/src/main/java/ru/dayplan/Event.kt) хранит локальные дату и время без часового пояса. Для выбранных фотографий сохраняются URI.
- [Карта](../app/src/main/java/ru/dayplan/MapSurface.kt) использует MapLibre и OpenFreeMap. Номера и прямые линии показывают порядок посещения мест. Дорожный маршрут не рассчитывается.
- [Выбор места](../app/src/main/java/ru/dayplan/PlacePicker.kt) обрабатывает координаты на устройстве. По явному запросу адрес ищет Android Geocoder, а при его отсутствии — Photon. Приложение не запрашивает геопозицию.
