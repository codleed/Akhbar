package com.example.feature.epaper.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object EpaperDateHelper {
    val PKT_TIME_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Karachi")
    const val BASE_URL = "https://e.jang.com.pk/quetta"
    const val PUBLISH_CUTOFF_HOUR_PKT = 11
    const val PREFETCH_HOUR_PKT = 8
    const val PREFETCH_MINUTE_PKT = 0

    private fun canonicalFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = PKT_TIME_ZONE }

    private fun displayFormat(): SimpleDateFormat =
        SimpleDateFormat("dd-MM-yyyy", Locale.US).apply { timeZone = PKT_TIME_ZONE }

    private fun readableFormat(): SimpleDateFormat =
        SimpleDateFormat("EEE, d MMM yyyy", Locale.US).apply { timeZone = PKT_TIME_ZONE }

    private fun shortDayFormat(): SimpleDateFormat =
        SimpleDateFormat("EEE", Locale.US).apply { timeZone = PKT_TIME_ZONE }

    private fun dayNumFormat(): SimpleDateFormat =
        SimpleDateFormat("d", Locale.US).apply { timeZone = PKT_TIME_ZONE }

    private fun monthShortFormat(): SimpleDateFormat =
        SimpleDateFormat("MMM", Locale.US).apply { timeZone = PKT_TIME_ZONE }

    fun todayCanonicalKey(nowMs: Long = System.currentTimeMillis()): String =
        canonicalFormat().format(Date(nowMs))

    fun toDisplayDate(canonicalDate: String): String {
        val parsed = runCatching { canonicalFormat().parse(canonicalDate) }.getOrNull()
        return if (parsed != null) displayFormat().format(parsed) else canonicalDate
    }

    fun toReadableDate(canonicalDate: String): String {
        val parsed = runCatching { canonicalFormat().parse(canonicalDate) }.getOrNull()
        return if (parsed != null) readableFormat().format(parsed) else canonicalDate
    }

    fun toShortDayLabel(canonicalDate: String): String {
        val parsed = runCatching { canonicalFormat().parse(canonicalDate) }.getOrNull()
        return if (parsed != null) shortDayFormat().format(parsed) else ""
    }

    fun toDayNumber(canonicalDate: String): String {
        val parsed = runCatching { canonicalFormat().parse(canonicalDate) }.getOrNull()
        return if (parsed != null) dayNumFormat().format(parsed) else canonicalDate.takeLast(2)
    }

    fun toMonthLabel(canonicalDate: String): String {
        val parsed = runCatching { canonicalFormat().parse(canonicalDate) }.getOrNull()
        return if (parsed != null) monthShortFormat().format(parsed) else ""
    }

    fun buildEditionUrl(displayDate: String): String =
        "$BASE_URL/$displayDate/page1#_"

    fun buildEditionUrlFromCanonical(canonicalDate: String): String =
        buildEditionUrl(toDisplayDate(canonicalDate))

    fun recentCanonicalDates(count: Int = 14, nowMs: Long = System.currentTimeMillis()): List<String> {
        val cal = Calendar.getInstance(PKT_TIME_ZONE).apply { timeInMillis = nowMs }
        val fmt = canonicalFormat()
        return buildList(count) {
            for (i in 0 until count) {
                add(fmt.format(cal.time))
                cal.add(Calendar.DAY_OF_MONTH, -1)
            }
        }
    }

    fun isBeforePublishCutoffPkt(nowMs: Long = System.currentTimeMillis()): Boolean {
        val cal = Calendar.getInstance(PKT_TIME_ZONE).apply { timeInMillis = nowMs }
        return cal.get(Calendar.HOUR_OF_DAY) < PUBLISH_CUTOFF_HOUR_PKT
    }

    fun currentPktHour(nowMs: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance(PKT_TIME_ZONE).apply { timeInMillis = nowMs }
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    fun formattedPktTime(nowMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("h:mm a 'PKT'", Locale.US).apply { timeZone = PKT_TIME_ZONE }
        return fmt.format(Date(nowMs))
    }

    /**
     * Computes initial delay in milliseconds until the next 8:00 AM Asia/Karachi run.
     */
    fun millisUntilNextPrefetchPkt(nowMs: Long = System.currentTimeMillis()): Long {
        val now = Calendar.getInstance(PKT_TIME_ZONE).apply { timeInMillis = nowMs }
        val target = Calendar.getInstance(PKT_TIME_ZONE).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, PREFETCH_HOUR_PKT)
            set(Calendar.MINUTE, PREFETCH_MINUTE_PKT)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }
        return (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
    }

    fun canonicalKeyFromUtcMillis(utcMillis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(utcMillis))
    }

    fun toUtcMidnightMillis(canonicalDate: String): Long {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return runCatching { fmt.parse(canonicalDate)?.time }.getOrNull() ?: System.currentTimeMillis()
    }

    fun previousCanonicalDate(canonicalDate: String): String {
        val parsed = runCatching { canonicalFormat().parse(canonicalDate) }.getOrNull() ?: return canonicalDate
        val cal = Calendar.getInstance(PKT_TIME_ZONE).apply {
            time = parsed
            add(Calendar.DAY_OF_MONTH, -1)
        }
        return canonicalFormat().format(cal.time)
    }

    /**
     * Optional human-friendly hint for known Pakistan newspaper non-publishing holidays.
     */
    fun holidayHint(canonicalDate: String): String? = when (canonicalDate) {
        "2026-06-26", "2026-06-27" -> "Ashura (9th–10th Muharram) holiday"
        "2026-03-20", "2026-03-21", "2026-03-22" -> "Eid-ul-Fitr holiday"
        "2026-05-27", "2026-05-28", "2026-05-29" -> "Eid-ul-Adha holiday"
        "2026-08-14" -> "Independence Day holiday"
        "2025-07-05", "2025-07-06" -> "Ashura (9th–10th Muharram) holiday"
        else -> null
    }
}
