package app.wetty

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenMotionTest {
    private val today = ScreenPosition(MainTab.Today, null, false)
    private val library = today.copy(tab = MainTab.ForYou)
    private val groups = today.copy(settings = SettingsPage.Groups)

    @Test fun distantTabsUseTheSameTravelAsAdjacentTabs() {
        assertEquals(1, library.directionFrom(today))
        assertEquals(-1, today.directionFrom(library))
        assertEquals(0, today.directionFrom(today))
    }

    @Test fun navigationDepthTakesPriorityOverTabOrder() {
        val diary = today.copy(diary = true)
        val notifications = groups.copy(settings = SettingsPage.Notifications)
        assertEquals(1, diary.directionFrom(library))
        assertEquals(-1, library.directionFrom(diary))
        assertEquals(1, notifications.directionFrom(groups))
        assertEquals(-1, groups.directionFrom(notifications))
        assertEquals(-1, today.directionFrom(groups))
    }
}
