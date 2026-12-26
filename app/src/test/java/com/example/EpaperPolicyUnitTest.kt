package com.example

import com.example.feature.epaper.network.EpaperRetryPolicy
import com.example.feature.epaper.util.EpaperDateHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class EpaperPolicyUnitTest {

    @Test
    fun dateHelper_buildsExactJangQuettaUrl() {
        val display = EpaperDateHelper.toDisplayDate("2026-12-27")
        assertEquals("27-12-2026", display)
        assertEquals(
            "https://e.jang.com.pk/quetta/27-12-2026/page1#_",
            EpaperDateHelper.buildEditionUrl(display),
        )
    }

    @Test
    fun retryPolicy_exponentialBackoffAndRetryAfter() {
        assertEquals(30_000L, EpaperRetryPolicy.nextTransientBackoffMs(1, jitterFraction = 0.0))
        assertEquals(120_000L, EpaperRetryPolicy.nextTransientBackoffMs(2, jitterFraction = 0.0))
        assertEquals(300_000L, EpaperRetryPolicy.nextTransientBackoffMs(3, jitterFraction = 0.0))
        assertEquals(900_000L, EpaperRetryPolicy.nextTransientBackoffMs(4, jitterFraction = 0.0))
        assertEquals(1_800_000L, EpaperRetryPolicy.nextTransientBackoffMs(5, jitterFraction = 0.0))
        assertEquals(90_000L, EpaperRetryPolicy.nextTransientBackoffMs(1, retryAfterHeaderSeconds = 90L))
    }

    @Test
    fun retryPolicy_classifiesHttpAndBotWall() {
        assertTrue(EpaperRetryPolicy.isTransientHttpCode(429))
        assertTrue(EpaperRetryPolicy.isTransientHttpCode(503))
        assertFalse(EpaperRetryPolicy.isTransientHttpCode(404))
        assertTrue(EpaperRetryPolicy.isPermanentHttpCode(403))
        assertTrue(EpaperRetryPolicy.isPermanentHttpCode(401))
        assertTrue(EpaperRetryPolicy.looksLikeBotWall("<html>Just a moment... cf-browser-verification</html>"))
        assertFalse(EpaperRetryPolicy.looksLikeBotWall("<html><body>Daily Jang Quetta</body></html>"))
    }

    @Test
    fun notPublishedCutoff_beforeAndAfter11AmPkt() {
        val pkt = TimeZone.getTimeZone("Asia/Karachi")
        val before = Calendar.getInstance(pkt).apply {
            set(2026, Calendar.DECEMBER, 27, 9, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val after = Calendar.getInstance(pkt).apply {
            set(2026, Calendar.DECEMBER, 27, 11, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertNotNull(EpaperRetryPolicy.nextNotPublishedRetryAt("2026-12-27", before))
        assertNull(EpaperRetryPolicy.nextNotPublishedRetryAt("2026-12-27", after))
    }

    @Test
    fun holidayHint_detectsAshuraAndPreviousDay() {
        val hint = EpaperDateHelper.holidayHint("2026-06-27")
        assertNotNull(hint)
        assertTrue(hint!!.contains("Ashura"))
        assertEquals("2026-06-26", EpaperDateHelper.previousCanonicalDate("2026-06-27"))
        val utcMillis = EpaperDateHelper.toUtcMidnightMillis("2026-06-27")
        assertEquals("2026-06-27", EpaperDateHelper.canonicalKeyFromUtcMillis(utcMillis))
    }
}
