package ru.dayplan

import java.time.LocalDate
import java.time.LocalTime

/** A single sample day for first launch of the debug build. */
fun sampleEvents(today: LocalDate): List<Event> = listOf(
    Event(
        id = "paris-flore",
        date = today,
        title = "Завтрак в Café de Flore",
        start = LocalTime.of(9, 0),
        place = Place(48.85414, 2.33263, "172 Bd Saint-Germain"),
        photos = listOf("file:///android_asset/cafe.jpg"),
    ),
    Event(
        id = "paris-louvre",
        date = today,
        title = "Лувр",
        start = LocalTime.of(11, 0),
        end = LocalTime.of(13, 30),
        notes = "Встречаемся у стеклянной пирамиды за 15 минут до входа.",
        place = Place(48.86061, 2.33584, "Cour Napoléon"),
        links = listOf(EventLink("https://www.louvre.fr/en/visit", "Билеты и часы работы Лувра")),
        photos = listOf("file:///android_asset/louvre.jpg"),
    ),
    Event(
        id = "paris-tuileries",
        date = today,
        title = "Сад Тюильри",
        start = LocalTime.of(14, 0),
        place = Place(48.86348, 2.32749, "Rue de Rivoli"),
    ),
    Event(
        id = "paris-seine",
        date = today,
        title = "Прогулка по Сене",
        start = LocalTime.of(16, 30),
        end = LocalTime.of(17, 45),
        place = Place(48.86360, 2.30578, "Port de la Conférence"),
        photos = listOf("file:///android_asset/seine.jpg"),
    ),
    Event(
        id = "paris-eiffel",
        date = today,
        title = "Эйфелева башня",
        start = LocalTime.of(19, 0),
        place = Place(48.85830, 2.29448, "5 Av. Anatole France"),
        links = listOf(EventLink("https://www.toureiffel.paris/en", "Сайт Эйфелевой башни")),
        photos = listOf("file:///android_asset/tower.jpg"),
    ),
)
