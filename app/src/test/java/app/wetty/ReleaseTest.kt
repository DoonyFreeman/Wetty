package app.wetty

import org.junit.Assert.*
import org.junit.Test

class ReleaseTest {
    private val sample = """{"tag_name":"v1.2.0","draft":false,"prerelease":false,
        "assets":[{"name":"Wetty-12.apk","state":"uploaded","browser_download_url":"https://example.org/fake.apk"}]}"""

    @Test fun onlyNewerStableBuildWithKnownAsset() {
        val release = parseRelease(sample, 11)!!
        assertEquals("https://github.com/DoonyFreeman/Wetty/releases/download/v1.2.0/Wetty-12.apk", release.url)
        assertNull(parseRelease(sample, 12))
        assertNull(parseRelease(sample, 13))
        for (invalid in listOf("v1.2.0" to "../bad", "uploaded" to "pending", "12.apk" to "99999999999.apk",
            "Wetty-" to "Test-", "false" to "true")) {
            assertTrue(runCatching { parseRelease(sample.replace(invalid.first, invalid.second), 1) }.isFailure)
        }
    }

    @Test fun consentAndDailyLimit() {
        val day = 86_400_000L
        assertFalse(checkDue(false, 0, day))
        assertTrue(checkDue(true, 0, day))
        assertFalse(checkDue(true, day, 2 * day - 1))
        assertTrue(checkDue(true, day, 2 * day))
        assertTrue(checkDue(true, 2 * day, day))
    }
}
