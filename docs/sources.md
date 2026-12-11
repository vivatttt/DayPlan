# Ресурсы приложения

## Оформление

За ориентир для группировки кнопок, читаемости и слоёв взяты [рекомендации Apple по Liquid Glass](https://developer.apple.com/documentation/technologyoverviews/adopting-liquid-glass). В Android полупрозрачные поверхности, градиентные блики и тонкий контур нарисованы в Compose.

[Its Hover](https://www.itshover.com/icons) используется в виде Android VectorDrawable. Часть пиктограмм адаптирована из элементов нескольких исходных значков. [Onest](https://fonts.google.com/specimen/Onest) поставляется с приложением. Лицензии лежат в `app/src/main/assets/licenses`.

## Карта

- [MapLibre Native](https://maplibre.org/maplibre-native/android/api/) управляет камерой и картографической проекцией.
- [OpenFreeMap](https://openfreemap.org/quick_start/) предоставляет стили и картографические данные на основе [OpenMapTiles](https://openmaptiles.org/) и [OpenStreetMap](https://www.openstreetmap.org/copyright). Провайдер получает запросы на отображаемые участки карты. В приложении нет ключей доступа и разрешения на чтение геопозиции телефона.
- Координаты распознаются локально. Адрес ищет [Android Geocoder](https://developer.android.com/reference/android/location/Geocoder). На устройствах без этой службы после нажатия «Найти» поисковая строка передаётся [Photon](https://github.com/komoot/photon#demo-server). Публичный сервер рассчитан на редкие запросы и не гарантирует доступность. Перед массовым выпуском понадобится свой экземпляр или коммерческий сервис.
- Линия показывает порядок визитов по времени начала. Для неё приложение соединяет соседние точки на устройстве. Расстояния по дорогам, время в пути и указания о поворотах не рассчитываются.

## Демо-фотографии

Только отладочная сборка содержит иллюстрации из [Unsplash](https://unsplash.com/license). Они показывают пример оформления событий и не являются подтверждением бронирования или фотографиями конкретного столика.

- [cafe.jpg](https://images.unsplash.com/photo-1559925393-8be0ec4767c8)
- [louvre.jpg](https://images.unsplash.com/photo-1565099824688-e93eb20fe622)
- [seine.jpg](https://images.unsplash.com/photo-1499856871958-5b9627545d1a)
- [tower.jpg](https://images.unsplash.com/photo-1511739001486-6bfe10ce785f)
