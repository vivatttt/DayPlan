package ru.dayplan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceSearchTest {
    @Test fun coordinatesUseLatitudeFirstAndKeepSigns() {
        val expected = Place(-33.86, 151.21)
        listOf("-33.86, 151.21", "-33.86;151.21", "-33.86 151.21").forEach { input ->
            assertTrue(input.looksLikeCoordinates())
            assertEquals(expected, parseCoordinates(input))
        }
        assertFalse("Лувр, Париж".looksLikeCoordinates())
    }

    @Test fun invalidNumericPairsStayLocalAndNeverBecomeMapPins() {
        listOf("89, 12", "12, 181", "12, -181", "45, 12, 4").forEach { input ->
            assertTrue(input.looksLikeCoordinates())
            assertNull(parseCoordinates(input))
        }
        assertNull(parseCoordinates("NaN, 10"))
        assertNull(parseCoordinates("15, Infinity"))
    }
}
