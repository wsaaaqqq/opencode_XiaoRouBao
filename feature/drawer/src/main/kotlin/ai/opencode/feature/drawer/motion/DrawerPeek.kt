package ai.opencode.feature.drawer.motion

import ai.opencode.core.ui.appFormattingLocale
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * A session's last activity as the drawer's rows show it: `yy-MM-dd HH:mm` (24-hour, device zone),
 * e.g. `26-12-23 21:20`.
 */
object DrawerTimestamp {
    private val cache = ConcurrentHashMap<String, String>()

    fun text(
        date: Instant,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = appFormattingLocale(),
        hour24: Boolean? = null,
    ): String = Day(now, zone, locale, hour24).text(date)

    /** One formatter and cache key per list build (`DrawerListModel.build`). */
    class Day(
        @Suppress("UNUSED_PARAMETER") now: Instant,
        private val zone: ZoneId = ZoneId.systemDefault(),
        private val locale: Locale = appFormattingLocale(),
        @Suppress("UNUSED_PARAMETER") hour24: Boolean? = null,
    ) {
        private val tag = locale.toLanguageTag()
        private val formatter = DateTimeFormatter.ofPattern("yy-MM-dd HH:mm", locale)

        fun text(date: Instant): String {
            val key = "${date.epochSecond / 60}|$tag|${zone.id}"
            cache[key]?.let { return it }
            val formatted = date.atZone(zone).format(formatter)
            if (cache.size > 2_000) cache.clear()
            cache[key] = formatted
            return formatted
        }
    }
}

/**
 * Whether a keyboard overlaps the screen, so the drawer can put its footer backdrop at its bottom
 * while any keyboard is on screen. The drawer container owns one and [rememberDrawerKeyboardHold]
 * feeds it.
 */
@Stable
class DrawerKeyboardMonitor {
    /** The IME overlaps the window (`WindowInsets.ime` bottom > 0). */
    var isImeVisible: Boolean by mutableStateOf(false)
    /** The drawer holds the composer's keyboard ([DrawerKeyboardHold]). */
    var isHoldingKeyboard: Boolean by mutableStateOf(false)
    val isKeyboardOnScreen: Boolean get() = isImeVisible || isHoldingKeyboard
}
