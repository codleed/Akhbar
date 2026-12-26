package com.example

import com.example.feature.epaper.network.EpaperHtmlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpaperHtmlParserTest {

    @Test
    fun broadsheetValidation_rejectsStretchedDateStripAndTinyImages() {
        // Wide thin Hijri/Gregorian date banner like the one shown in screenshot
        assertFalse(EpaperHtmlParser.isBroadsheetPageCandidate(width = 480, height = 64))
        assertFalse(EpaperHtmlParser.isBroadsheetPageCandidate(width = 240, height = 360))
        // Valid portrait broadsheet scan
        assertTrue(EpaperHtmlParser.isBroadsheetPageCandidate(width = 960, height = 1520))
        assertTrue(EpaperHtmlParser.isBroadsheetPageCandidate(width = 1200, height = 1850))
    }

    @Test
    fun computePreservedPageDimensions_neverDistortsAspectRatio() {
        val (w, h) = EpaperHtmlParser.computePreservedPageDimensions(bitmapWidth = 600, bitmapHeight = 100, maxWidth = 1080)
        assertEquals(600, w)
        assertEquals(100, h)

        val (pw, ph) = EpaperHtmlParser.computePreservedPageDimensions(bitmapWidth = 2480, bitmapHeight = 3720, maxWidth = 1240)
        assertEquals(1240, pw)
        assertEquals(1860, ph)
    }

    @Test
    fun imageCandidates_excludesDateStripsAndPrefersFullPageImage() {
        val html = """
            <html>
              <body>
                <img src="/quetta/25-12-2026/date_banner.png" />
                <img src="/images/epaper-logo.png" />
                <img src="/quetta/25-12-2026/thumbs/page1_thumb.jpg" />
                <img src="/quetta/25-12-2026/page1_full.jpg" />
                <a href="/quetta/25-12-2026/page2">Page 2</a>
                <a href="/quetta/25-12-2026/page3">Page 3</a>
                <a href="/quetta/25-12-2026/page6">Page 6</a>
              </body>
            </html>
        """.trimIndent()

        val candidates = EpaperHtmlParser.extractImageCandidatesForPage(
            html = html,
            baseUrl = "https://e.jang.com.pk/quetta/25-12-2026/page1",
            pageNumber = 1,
            displayDate = "25-12-2026",
        )
        assertTrue(candidates.isNotEmpty())
        assertEquals("https://e.jang.com.pk/quetta/25-12-2026/page1_full.jpg", candidates.first())
        assertFalse(candidates.any { it.contains("date_banner") })
        assertFalse(candidates.any { it.contains("epaper-logo") })

        val linked = EpaperHtmlParser.extractEditionPageUrls(
            html = html,
            baseUrl = "https://e.jang.com.pk/quetta/25-12-2026/page1",
            displayDate = "25-12-2026",
        )
        assertEquals(listOf(2, 3, 6), linked.keys.toList())
    }

    @Test
    fun siblingPageUrl_incrementsPageNumber() {
        val p2 = EpaperHtmlParser.buildSiblingPageUrl("https://e.jang.com.pk/quetta/25-12-2026/page1#_", 2)
        assertEquals("https://e.jang.com.pk/quetta/25-12-2026/page2", p2)
        val p6 = EpaperHtmlParser.buildSiblingPageUrl("https://e.jang.com.pk/quetta/25-12-2026/page1", 6)
        assertEquals("https://e.jang.com.pk/quetta/25-12-2026/page6", p6)
    }
}
