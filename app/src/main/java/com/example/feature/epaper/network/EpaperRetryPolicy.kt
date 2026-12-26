package com.example.feature.epaper.network

import com.example.feature.epaper.util.EpaperDateHelper
import kotlin.math.roundToLong
import kotlin.random.Random

object EpaperRetryPolicy {
    const val CONNECT_TIMEOUT_SECONDS = 10L
    const val READ_TIMEOUT_SECONDS = 25L
    const val TOTAL_BUDGET_MS = 180_000L
    const val MAX_AUTO_RETRIES = 5
    const val NOT_PUBLISHED_RECHECK_MS = 20L * 60L * 1000L // 20 minutes
    const val DEFAULT_RETENTION_DAYS = 14

    // 30s -> 2m -> 5m -> 15m -> 30m
    private val BACKOFF_STEPS_MS = longArrayOf(
        30_000L,
        120_000L,
        300_000L,
        900_000L,
        1_800_000L,
    )

    fun isTransientHttpCode(code: Int): Boolean =
        code == 429 || code == 500 || code == 502 || code == 503 || code == 504

    fun isPermanentHttpCode(code: Int): Boolean =
        code == 401 || code == 403

    fun nextTransientBackoffMs(
        attemptIndex: Int,
        retryAfterHeaderSeconds: Long? = null,
        jitterFraction: Double = Random.nextDouble(-0.15, 0.15),
    ): Long {
        if (retryAfterHeaderSeconds != null && retryAfterHeaderSeconds > 0L) {
            return (retryAfterHeaderSeconds * 1000L).coerceAtMost(30L * 60L * 1000L)
        }
        val idx = (attemptIndex - 1).coerceIn(0, BACKOFF_STEPS_MS.lastIndex)
        val base = BACKOFF_STEPS_MS[idx]
        return (base * (1.0 + jitterFraction)).roundToLong().coerceAtLeast(10_000L)
    }

    fun nextNotPublishedRetryAt(editionDate: String, nowMs: Long = System.currentTimeMillis()): Long? {
        val isToday = editionDate == EpaperDateHelper.todayCanonicalKey(nowMs)
        return if (isToday && EpaperDateHelper.isBeforePublishCutoffPkt(nowMs)) {
            nowMs + NOT_PUBLISHED_RECHECK_MS
        } else {
            null // Transition to manual retry after 11:00 AM PKT or for archive dates
        }
    }

    fun looksLikeBotWall(bodySnippet: String): Boolean {
        val lower = bodySnippet.lowercase()
        return listOf(
            "captcha",
            "cf-browser-verification",
            "just a moment...",
            "attention required! | cloudflare",
            "access denied",
            "verify you are human",
            "enable javascript and cookies",
        ).any { lower.contains(it) }
    }

    fun formatRetryCountdown(nextRetryAt: Long?, nowMs: Long = System.currentTimeMillis()): String? {
        if (nextRetryAt == null) return null
        val diffMs = nextRetryAt - nowMs
        if (diffMs <= 0L) return "Due now"
        val totalSec = diffMs / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
    }
}
