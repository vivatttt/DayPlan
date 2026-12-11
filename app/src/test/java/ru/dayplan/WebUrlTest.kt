package ru.dayplan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebUrlTest {
    @Test fun bareDomainsGainHttpsAndKeepReservationParameters() {
        assertEquals(
            "https://booking.example.org/ticket?id=123&seat=A%202#qr",
            normalizedWebUrl(" Booking.example.org/ticket?id=123&seat=A%202#qr "),
        )
        assertEquals("http://example.org:8080/", normalizedWebUrl("HTTP://EXAMPLE.ORG:8080"))
        assertTrue(normalizedWebUrl("пример.рф/билет")!!.startsWith("https://xn--e1afmkfd.xn--p1ai/"))
    }

    @Test fun otherSchemesMalformedHostsAndCredentialsAreRejected() {
        listOf(
            "", "   ", "//example.org", "https:///example.org", "http://",
            "javascript:alert(1)", "intent://example.org#Intent", "file:///sdcard/ticket",
            "content://provider/doc", "mailto:person@example.org", "https://user:pass@example.org",
            "https://example.org@other.org", "https://example.org\\@other.org", "https://bad host.org",
            "https://example.org:99999/", "https://example.org\nmalicious", "not-a-link", "a..b",
        ).forEach { assertNull(it, normalizedWebUrl(it)) }
    }
}
