package com.example.feature.epaper.network

import java.net.URI
import java.util.regex.Pattern

object EpaperHtmlParser {

    private val EXCLUDED_URL_TOKENS = listOf(
        "logo", "icon", "favicon", "banner", "header", "footer", "sprite",
        "date", "hijri", "urdu_date", "epaper_date", "top-date", "topdate",
        "calendar", "weather", "loading", "spinner", "placeholder", "avatar",
        "pixel", "spacer", "blank", "arrow", "btn", "button", "close",
        "social", "facebook", "twitter", "whatsapp", "youtube", "instagram",
        "linkedin", "telegram", "share", "print", "download", "zoom",
        "advert", "/ads/", "_ad_", "-ad-", "google", "doubleclick",
        "epaper-logo", "jang-logo", "janglogo", "masthead", "strip",
    )

    private val THUMB_TOKENS = listOf(
        "/thumb/", "/thumbs/", "/thumbnail/", "/thumbnails/",
        "_thumb", "-thumb", "thumb_", "small_", "_small", "-small",
    )

    /**
     * Validates decoded image dimensions to ensure only real portrait broadsheet pages
     * are assembled into the PDF (rejects date strips, logos, ads, and tiny icons).
     */
    fun isBroadsheetPageCandidate(width: Int, height: Int): Boolean {
        if (width < 320 || height < 420) return false
        val ratio = height.toFloat() / width.toFloat()
        // Newspaper broadsheet / tabloid pages are taller than wide (typically ~1.25 - 1.95)
        return ratio in 1.12f..2.35f
    }

    /**
     * Calculates PDF page height preserving the exact aspect ratio of the source bitmap.
     */
    fun computePreservedPageDimensions(bitmapWidth: Int, bitmapHeight: Int, maxWidth: Int = 1240): Pair<Int, Int> {
        val safeW = bitmapWidth.coerceAtLeast(1)
        val safeH = bitmapHeight.coerceAtLeast(1)
        val targetW = safeW.coerceAtMost(maxWidth)
        val targetH = ((targetW.toFloat() / safeW) * safeH).toInt().coerceAtLeast(1)
        return targetW to targetH
    }

    /**
     * Returns true if a URL looks like a non-content UI graphic (date strip, logo, ad, icon).
     */
    fun isExcludedAssetUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (lower.startsWith("data:")) return true
        return EXCLUDED_URL_TOKENS.any { lower.contains(it) }
    }

    fun isThumbnailUrl(url: String): Boolean {
        val lower = url.lowercase()
        return THUMB_TOKENS.any { lower.contains(it) }
    }

    /**
     * Extracts a direct PDF link from viewer HTML, if any.
     */
    fun extractDirectPdfUrl(html: String, baseUrl: String): String? {
        val absPattern = Pattern.compile("""https?://[^"'\\s<>]+\.pdf(?:\?[^"'\\s<>]*)?""", Pattern.CASE_INSENSITIVE)
        val absMatcher = absPattern.matcher(html)
        if (absMatcher.find()) return absMatcher.group()

        val relPattern = Pattern.compile("""href=["']([^"']+\.pdf(?:\?[^"']*)?)["']""", Pattern.CASE_INSENSITIVE)
        val relMatcher = relPattern.matcher(html)
        if (relMatcher.find()) {
            return resolveUrl(baseUrl, relMatcher.group(1) ?: return null)
        }
        return null
    }

    /**
     * Extracts all linked edition page URLs (page1, page2, ..., pageN) from the HTML viewer,
     * sorted numerically by page number.
     */
    fun extractEditionPageUrls(html: String, baseUrl: String, displayDate: String): Map<Int, String> {
        val found = sortedMapOf<Int, String>()
        val escapedDate = Pattern.quote(displayDate)
        val patterns = listOf(
            Pattern.compile("""href=["']([^"']*/quetta/$escapedDate/page(\d+)(?:\.[a-z]+)?(?:#[^"']*)?)["']""", Pattern.CASE_INSENSITIVE),
            Pattern.compile("""href=["']([^"']*page(\d+)(?:\.aspx?|\.php|\.html?)?(?:#[^"']*)?)["']""", Pattern.CASE_INSENSITIVE),
            Pattern.compile("""["'](https?://e\.jang\.com\.pk/[^"']*/page(\d+)(?:\.[a-z]+)?)["']""", Pattern.CASE_INSENSITIVE),
        )
        for (pattern in patterns) {
            val matcher = pattern.matcher(html)
            while (matcher.find()) {
                val rawUrl = matcher.group(1)?.substringBefore('#') ?: continue
                val pageNum = matcher.group(2)?.toIntOrNull() ?: continue
                if (pageNum in 1..40 && !found.containsKey(pageNum)) {
                    val lower = rawUrl.lowercase()
                    if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp")) {
                        continue
                    }
                    // Keep URLs that match the edition's date if a date appears in the URL
                    if (Regex("""\d{2}-\d{2}-\d{4}""").containsMatchIn(rawUrl) && !rawUrl.contains(displayDate)) {
                        continue
                    }
                    resolveUrl(baseUrl, rawUrl)?.let { found[pageNum] = it }
                }
            }
        }
        return found
    }

    /**
     * Extracts candidate broadsheet image URLs from a single viewer page HTML,
     * prioritizing likely full-resolution page images and excluding date strips/icons/thumbnails.
     */
    fun extractImageCandidatesForPage(
        html: String,
        baseUrl: String,
        pageNumber: Int,
        displayDate: String,
    ): List<String> {
        val scored = linkedMapOf<String, Int>()

        fun addCandidate(raw: String, baseScore: Int) {
            val cleaned = raw.trim().replace("\\/", "/").substringBefore('#')
            if (cleaned.isBlank() || isExcludedAssetUrl(cleaned)) return
            val resolved = resolveUrl(baseUrl, cleaned) ?: return
            if (isExcludedAssetUrl(resolved)) return

            var score = baseScore
            val lower = resolved.lowercase()

            // Prefer full-res over thumbnails
            if (isThumbnailUrl(lower)) score -= 40

            // Prefer images mentioning the exact page number
            val pageRegex = Regex("""(?:^|[/_.\-])(?:page|p|pg)?0*$pageNumber(?:[/_.\-]|$|\?)""", RegexOption.IGNORE_CASE)
            val wrongPageRegex = Regex("""(?:page|p|pg)0*(\d+)(?:[/_.\-]|$|\?)""", RegexOption.IGNORE_CASE)
            val wrongMatch = wrongPageRegex.find(lower)
            val matchedPageNum = wrongMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (matchedPageNum != null) {
                if (matchedPageNum == pageNumber) score += 60
                else score -= 35 // Probably a sidebar/thumbnail link to another page
            } else if (pageRegex.containsMatchIn(lower)) {
                score += 25
            }

            if (lower.contains("full") || lower.contains("large") || lower.contains("big") || lower.contains("high") || lower.contains("zoom")) {
                score += 30
            }
            if (lower.contains("jang") || lower.contains("quetta") || lower.contains("epaper")) {
                score += 15
            }
            if (lower.contains(displayDate)) {
                score += 10
            }
            // Newspaper scans are almost always JPEG or WebP; date strips are often tiny PNG/GIF
            if (lower.contains(".jpg") || lower.contains(".jpeg")) score += 20
            if (lower.contains(".png")) score -= 5
            if (lower.contains(".gif") || lower.contains(".svg")) score -= 50

            val existing = scored[resolved]
            if (existing == null || score > existing) {
                scored[resolved] = score
            }
        }

        // 1. HTML img/source attributes
        val attrPattern = Pattern.compile(
            """(?:src|data-src|data-original|data-lazy|data-zoom-image|data-full|data-large)=["']([^"']+\.(?:jpe?g|png|webp)(?:\?[^"']*)?)["']""",
            Pattern.CASE_INSENSITIVE,
        )
        val attrMatcher = attrPattern.matcher(html)
        while (attrMatcher.find()) {
            addCandidate(attrMatcher.group(1) ?: continue, baseScore = 40)
        }

        // 2. Quoted absolute/relative image URLs inside JS / JSON blobs
        val jsPattern = Pattern.compile(
            """["']((?:https?:)?//[^"'\\s<>]+\.(?:jpe?g|png|webp)(?:\?[^"'\\s<>]*)?)["']""",
            Pattern.CASE_INSENSITIVE,
        )
        val jsMatcher = jsPattern.matcher(html)
        while (jsMatcher.find()) {
            addCandidate(jsMatcher.group(1) ?: continue, baseScore = 30)
        }

        // 3. OpenGraph og:image fallback
        val ogPattern = Pattern.compile(
            """<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""",
            Pattern.CASE_INSENSITIVE,
        )
        val ogMatcher = ogPattern.matcher(html)
        while (ogMatcher.find()) {
            addCandidate(ogMatcher.group(1) ?: continue, baseScore = 25)
        }

        return scored.entries
            .sortedByDescending { it.value }
            .filter { it.value > -20 }
            .map { it.key }
    }

    /**
     * Constructs a sibling edition page URL (e.g., `/quetta/25-12-2026/page1` -> `/quetta/25-12-2026/page2`).
     */
    fun buildSiblingPageUrl(page1Url: String, pageNumber: Int): String? {
        val clean = page1Url.substringBefore('#')
        val replaced = clean.replace(Regex("""(/page)1(\b|\.[a-z]+)?$""", RegexOption.IGNORE_CASE)) {
            "${it.groupValues[1]}$pageNumber${it.groupValues[2]}"
        }
        return if (replaced != clean) replaced else null
    }

    fun resolveUrl(base: String, target: String): String? {
        val fixed = if (target.startsWith("//")) "https:$target" else target
        return runCatching { URI(base).resolve(fixed).toString() }.getOrNull()
    }
}
