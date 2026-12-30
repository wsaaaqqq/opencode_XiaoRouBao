package ai.opencode.feature.drawer.motion

import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/** The drawer row's full numeric time: two-digit date and 24-hour minutes. */
class DrawerTimestampTests {
    @Test
    fun timestampsUseTwoDigitDateAnd24HourTime() {
        val instant = Instant.parse("2026-12-23T13:05:00Z")
        assertEquals(
            "26-12-23 13:05",
            DrawerTimestamp.text(instant, zone = ZoneId.of("UTC"), locale = Locale.US),
        )
        assertEquals(
            "26-01-02 03:04",
            DrawerTimestamp.text(Instant.parse("2026-01-02T03:04:00Z"), zone = ZoneId.of("UTC"), locale = Locale.US),
        )
    }
}
