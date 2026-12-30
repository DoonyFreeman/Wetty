package app.wetty

import org.junit.Assert.*
import org.junit.Test

class AppLockStateTest {
    @Test fun `enabled lock starts closed and disabled lock starts open`() {
        assertTrue(AppLockState(enabled = true).locked)
        assertFalse(AppLockState(enabled = false).locked)
    }

    @Test fun `authentication opens only the matching request`() {
        val requested = AppLockState(enabled = true).request(AppLockPurpose.Unlock)
        assertTrue(requested.finish(requested.generation - 1, true).locked)
        assertFalse(requested.finish(requested.generation, true).locked)
    }

    @Test fun `cancellation and failure leave enabled lock closed`() {
        val requested = AppLockState(enabled = true).request(AppLockPurpose.Unlock)
        val cancelled = requested.finish(requested.generation, false)
        assertTrue(cancelled.locked)
        assertNull(cancelled.pending)
    }

    @Test fun `enabling and disabling require successful authentication`() {
        val enable = AppLockState(enabled = false).request(AppLockPurpose.Enable)
        assertFalse(enable.enabled)
        assertFalse(enable.finish(enable.generation, false).enabled)
        val enabled = enable.finish(enable.generation, true)
        assertTrue(enabled.enabled)
        assertFalse(enabled.locked)
        val disable = enabled.request(AppLockPurpose.Disable)
        assertTrue(disable.finish(disable.generation, false).enabled)
        assertFalse(disable.finish(disable.generation, true).enabled)
    }

    @Test fun `background locks an authenticated session without disabling it`() {
        val request = AppLockState(enabled = true).request(AppLockPurpose.Unlock)
        val open = request.finish(request.generation, true)
        assertFalse(open.locked)
        assertTrue(open.background().locked)
        assertTrue(open.background().enabled)
    }

    @Test fun `background preserves an ongoing system credential request`() {
        val request = AppLockState(enabled = true).request(AppLockPurpose.Unlock)
        val background = request.background()
        assertEquals(AppLockPurpose.Unlock, background.pending)
        assertFalse(background.finish(request.generation, true).locked)
    }

    @Test fun `duplicate requests cannot replace an authentication in progress`() {
        val request = AppLockState(enabled = true).request(AppLockPurpose.Unlock)
        assertEquals(request, request.request(AppLockPurpose.Disable))
    }

    @Test fun `profile deletion clears protection and invalidates outstanding callbacks`() {
        val request = AppLockState(enabled = true).request(AppLockPurpose.Disable)
        val cleared = request.reset()
        assertFalse(cleared.enabled)
        assertFalse(cleared.locked)
        assertNull(cleared.pending)
        assertEquals(cleared, cleared.finish(request.generation, true))
    }

    @Test fun `fresh session never inherits an unlocked session from the settings`() {
        val request = AppLockState(enabled = true).request(AppLockPurpose.Unlock)
        val open = request.finish(request.generation, true)
        assertTrue(AppLockState(enabled = open.enabled).locked)
    }

    @Test fun graceOnlyAppliesToAnAlreadyOpenSessionWithinThirtySeconds() {
        val request = AppLockState(true).request(AppLockPurpose.Unlock)
        val session = request.finish(request.generation, true).background(1000)
        assertTrue(session.locked)
        assertFalse(session.foreground(30999, true).locked)
        assertTrue(session.foreground(31000, true).locked)
        assertTrue(session.foreground(2000, false).locked)
        assertTrue(session.foreground(999, true).locked)
        assertTrue(AppLockState(true).background(1000).foreground(2000, true).locked)
        assertTrue(session.foreground(32000, true).background(33000).foreground(33001, true).locked)
    }

    @Test fun protectionEnabledElsewhereRequiresFreshAuthentication() {
        val stale = AppLockState(false).request(AppLockPurpose.Enable)
        val protected = stale.foreground(1000, grace = true, protected = true)
        assertTrue(protected.locked)
        assertTrue(protected.finish(stale.generation, true).locked)
    }
}
