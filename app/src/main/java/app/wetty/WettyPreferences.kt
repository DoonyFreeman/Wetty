package app.wetty

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import java.time.LocalDate

enum class WettyPalette(
    internal val title: String,
    internal val swatch: Color,
    internal val glassTint: Color,
    internal val backdrop: List<Color>
) {
    Rose(
        "Розовый рассвет", Color(0xFFF896BD), Color(0xFFFFDCE9),
        listOf(Color(0xFFF9DCE8), Color(0xFFFEEBEC), Color(0xFFFFEDF0), Color(0xFFF8DAED))
    ),
    LightRose(
        "Светлая роза", Color(0xFFF2CAD7), Color(0xFFFAEDF2),
        listOf(Color(0xFFFFF8FA), Color(0xFFF8F6F8), Color(0xFFF8F7FA), Color(0xFFFCEEF3))
    ),
    Lilac(
        "Сиреневый", Color(0xFFDAB6F0), Color(0xFFEEDAF8),
        listOf(Color(0xFFEBDEF9), Color(0xFFF5EEFC), Color(0xFFFAF1FA), Color(0xFFE5D4F5))
    ),
    Peach(
        "Персиковый", Color(0xFFFBD3AE), Color(0xFFFFE2CF),
        listOf(Color(0xFFFCE1D1), Color(0xFFFFF0E7), Color(0xFFFFF5ED), Color(0xFFFADBCD))
    )
}

data class WettyPreferences(
    val palette: WettyPalette = WettyPalette.Rose,
    val animateWetty: Boolean = true,
    val hideRecentPreview: Boolean = false,
    val diaryReminder: Boolean = false,
    val reminderMinute: Int = DEFAULT_REMINDER_MINUTE,
    val calendarForecast: Boolean = false,
    val cycleReminders: Set<CycleReminder> = emptySet(),
    val endCheckStart: LocalDate? = null,
    val endCheckAfter: LocalDate? = null
)

internal val LocalWettyPalette = staticCompositionLocalOf { WettyPalette.Rose }
