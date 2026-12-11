package ru.dayplan

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class EventEditorTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun openEditorOnEmptyDay() {
        compose.waitUntilExactlyOneExists(hasContentDescription("Добавить событие"), 5_000)
        val emptyDay = isNotSelected() and !hasContentDescription("есть события", substring = true)
        compose.onAllNodes(emptyDay).onFirst().performClick()
        compose.waitUntilExactlyOneExists(hasText("Планов пока нет"), 5_000)
        compose.onNodeWithContentDescription("Добавить событие").performClick()
    }

    @Test fun correctMissingTitleThenOpenEditAndDeleteTheEvent() {
        openEditorOnEmptyDay()
        val note = "Встречаемся у входа"
        compose.onNodeWithContentDescription("Заметки").performScrollTo().performTextInput(note)
        compose.onNodeWithContentDescription("Сохранить").performClick()
        compose.onNodeWithText("Введите название").performScrollTo().assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithContentDescription("Заметки").assertTextContains(note)

        compose.onNodeWithContentDescription("Название события").performTextInput("Музей")
        compose.onNodeWithContentDescription("Сохранить").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Добавить событие"), 5_000)
        compose.onNodeWithText("Музей").performClick()
        compose.onNodeWithText(note).assertIsDisplayed()

        compose.onNodeWithContentDescription("Изменить").performClick()
        compose.onNodeWithContentDescription("Название события").performTextReplacement("Выставка")
        compose.onNodeWithContentDescription("Сохранить").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Удалить событие"), 5_000)
        compose.onNodeWithText("Выставка").assertIsDisplayed()
        compose.onNodeWithContentDescription("Удалить событие").performClick()
        compose.onNodeWithText("Удалить").performClick()
        compose.waitUntilExactlyOneExists(hasText("Планов пока нет"), 5_000)
        compose.onNodeWithText("Выставка").assertDoesNotExist()
    }

    @Test fun correctedCoordinatesLeadFromTheRouteMarkerToTheSavedVisit() {
        openEditorOnEmptyDay()
        compose.onNodeWithContentDescription("Название события").performTextInput("Лувр")
        compose.onNodeWithText("Добавить место").performScrollTo().performClick()
        val coordinates = "48.86061, 2.33584"
        val search = compose.onNode(hasSetTextAction())
        search.performTextInput("48.86061, 200")
        compose.onNodeWithContentDescription("Найти").performClick()
        compose.onNodeWithText("Место не найдено. Укажите точку на карте").assertIsDisplayed()
        compose.onNodeWithContentDescription("Сохранить").assertIsNotEnabled()

        search.performTextReplacement(coordinates)
        compose.onNodeWithContentDescription("Найти").performClick()
        compose.onNode(hasContentDescription("Сохранить") and isEnabled()).performClick()
        compose.onNodeWithText(coordinates).assertExists()
        compose.onNodeWithContentDescription("Сохранить").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Показать маршрут"), 5_000)
        compose.onNodeWithContentDescription("Показать маршрут").performClick()

        val marker = compose.onNodeWithContentDescription(" · Лувр", substring = true)
        compose.waitUntil(5_000) { marker.isDisplayed() }
        marker.assertTextContains("1").performClick()
        compose.onNodeWithText("Лувр").assertIsDisplayed()
        compose.onNodeWithText(coordinates).assertIsDisplayed()
        compose.onNodeWithContentDescription("Удалить событие").performClick()
        compose.onNodeWithText("Удалить").performClick()
        compose.waitUntilExactlyOneExists(hasText("На этот день нет мест"), 5_000)
        marker.assertDoesNotExist()
    }

    @Test fun completeAVisitOnAnotherDayThenReopenItsCard() {
        openEditorOnEmptyDay()
        val title = "Поездка в крепость"
        compose.onNodeWithContentDescription("Название события").performTextInput(title)
        compose.onNodeWithContentDescription("Сохранить").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Добавить событие"), 5_000)
        compose.onNode(isSelected() and !hasContentDescription(", сегодня", substring = true)).assertIsDisplayed()
        val active = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Активное событие")
        compose.onNode(hasText(title) and active).assertDoesNotExist()
        compose.onNodeWithText(title).performClick()
        compose.onNodeWithText("Завершить").assertIsDisplayed().performClick()

        val completed = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Завершено")
        val completedRow = hasText(title) and completed
        compose.waitUntilExactlyOneExists(completedRow, 5_000)
        compose.onNode(completedRow).assertIsDisplayed().performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Удалить событие"), 5_000)
        compose.onNodeWithText(title).assertIsDisplayed()
        compose.onNodeWithText("Завершить").assertDoesNotExist()

        compose.onNodeWithContentDescription("Удалить событие").performClick()
        compose.onNodeWithText("Удалить").performClick()
        compose.waitUntilExactlyOneExists(hasText("Планов пока нет"), 5_000)
        compose.onNodeWithText(title).assertDoesNotExist()
    }
}
