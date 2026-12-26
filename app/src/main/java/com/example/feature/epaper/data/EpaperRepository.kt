package com.example.feature.epaper.data

import android.content.Context
import com.example.core.database.dao.EpaperDao
import com.example.core.database.dao.ReaderDao
import com.example.core.database.entity.toEntity
import com.example.feature.epaper.model.EditionStatus
import com.example.feature.epaper.model.EpaperEdition
import com.example.feature.epaper.model.EpaperPage
import com.example.feature.epaper.network.EpaperFetcher
import com.example.feature.epaper.network.EpaperRetryPolicy
import com.example.feature.epaper.util.EpaperDateHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class EpaperRepository(
    context: Context,
    private val epaperDao: EpaperDao,
    private val readerDao: ReaderDao,
    private val fetcher: EpaperFetcher,
) {
    private val appContext = context.applicationContext

    @Volatile
    var currentlyOpenEditionDate: String? = null

    fun observeAllEditions(): Flow<List<EpaperEdition>> =
        epaperDao.observeAllEditions().map { list -> list.map { it.toDomain() } }

    fun observeEdition(editionDate: String): Flow<EpaperEdition?> =
        epaperDao.observeEdition(editionDate).map { it?.toDomain() }

    fun observePages(editionDate: String): Flow<List<EpaperPage>> =
        epaperDao.observePages(editionDate).map { list -> list.map { it.toDomain() } }

    fun observeTotalCachedBytes(): Flow<Long> = epaperDao.observeTotalCachedBytes()

    suspend fun ensureEditionSeeded(canonicalDate: String): EpaperEdition {
        val existing = epaperDao.getEdition(canonicalDate)?.toDomain()
        if (existing != null) return existing
        val display = EpaperDateHelper.toDisplayDate(canonicalDate)
        val fresh = EpaperEdition(
            editionDate = canonicalDate,
            displayDate = display,
            editionUrl = EpaperDateHelper.buildEditionUrl(display),
            status = EditionStatus.PENDING,
            sourceKind = null,
            localPdfPath = null,
            pageCount = 0,
            bytesTotal = 0L,
            etag = null,
            lastModified = null,
            attempts = 0,
            lastError = null,
            nextRetryAt = null,
            fetchedAt = null,
            lastOpenedAt = null,
        )
        epaperDao.upsertEdition(fresh.toEntity())
        return fresh
    }

    suspend fun seedRecentDays(days: Int = 7) {
        EpaperDateHelper.recentCanonicalDates(days).forEach { date ->
            ensureEditionSeeded(date)
        }
    }

    suspend fun fetchEdition(canonicalDate: String, forceRefresh: Boolean = false): EpaperEdition {
        val current = ensureEditionSeeded(canonicalDate)
        val fetching = current.copy(status = EditionStatus.FETCHING, lastError = null)
        epaperDao.upsertEdition(fetching.toEntity())

        val outcome = fetcher.fetchEdition(current, forceRefresh = forceRefresh)
        epaperDao.upsertEdition(outcome.edition.toEntity())
        if (outcome.pages.isNotEmpty()) {
            epaperDao.deletePagesForEdition(canonicalDate)
            epaperDao.upsertPages(outcome.pages)
        }

        if (outcome.edition.status == EditionStatus.READY_PDF ||
            outcome.edition.status == EditionStatus.READY_PAGES
        ) {
            runCacheEviction()
        }
        return outcome.edition
    }

    /**
     * Clears stale PAGE_SEQUENCE editions assembled by older parser versions so they
     * re-fetch cleanly with all broadsheet pages and proper aspect ratio.
     */
    suspend fun invalidateLegacyPageSequenceCache() = withContext(Dispatchers.IO) {
        epaperDao.getCachedEditionsNewestFirst()
            .filter { it.status == EditionStatus.READY_PAGES.name }
            .forEach { entity ->
                val editionDir = File(File(appContext.cacheDir, "epaper"), entity.editionDate)
                if (editionDir.exists()) editionDir.deleteRecursively()
                epaperDao.deletePagesForEdition(entity.editionDate)
                epaperDao.upsertEdition(
                    entity.copy(
                        status = EditionStatus.PENDING.name,
                        sourceKind = null,
                        localPdfPath = null,
                        bytesTotal = 0L,
                        pageCount = 0,
                        etag = null,
                        lastModified = null,
                        fetchedAt = null,
                    ),
                )
            }
    }

    suspend fun markEditionOpened(canonicalDate: String) {
        currentlyOpenEditionDate = canonicalDate
        epaperDao.markOpened(canonicalDate, System.currentTimeMillis())
    }

    suspend fun getDueRetries(nowMs: Long = System.currentTimeMillis()): List<EpaperEdition> =
        epaperDao.getEditionsDueForRetry(nowMs).map { it.toDomain() }

    /**
     * Retains the latest [retentionDays] full cached editions by default.
     * Never evicts the currently open edition or explicitly starred/bookmarked issues.
     */
    suspend fun runCacheEviction(retentionDays: Int = EpaperRetryPolicy.DEFAULT_RETENTION_DAYS): Int =
        withContext(Dispatchers.IO) {
            val cached = epaperDao.getCachedEditionsNewestFirst()
            if (cached.size <= retentionDays) return@withContext 0

            val protectedDates = buildSet {
                currentlyOpenEditionDate?.let { add(it) }
                addAll(readerDao.getStarredEpaperDates())
                addAll(readerDao.getBookmarkedEpaperDates())
            }

            var evicted = 0
            cached.drop(retentionDays).forEach { entity ->
                if (entity.editionDate in protectedDates) return@forEach
                val editionDir = File(File(appContext.cacheDir, "epaper"), entity.editionDate)
                if (editionDir.exists()) editionDir.deleteRecursively()
                epaperDao.deletePagesForEdition(entity.editionDate)
                epaperDao.upsertEdition(
                    entity.copy(
                        status = EditionStatus.PENDING.name,
                        localPdfPath = null,
                        bytesTotal = 0L,
                        pageCount = 0,
                        fetchedAt = null,
                    ),
                )
                evicted++
            }
            evicted
        }

    suspend fun clearAllCachedEditions(): Int = withContext(Dispatchers.IO) {
        val protectedDates = buildSet {
            currentlyOpenEditionDate?.let { add(it) }
            addAll(readerDao.getStarredEpaperDates())
            addAll(readerDao.getBookmarkedEpaperDates())
        }
        var cleared = 0
        epaperDao.getCachedEditionsNewestFirst().forEach { entity ->
            if (entity.editionDate in protectedDates) return@forEach
            val editionDir = File(File(appContext.cacheDir, "epaper"), entity.editionDate)
            if (editionDir.exists()) editionDir.deleteRecursively()
            epaperDao.deletePagesForEdition(entity.editionDate)
            epaperDao.upsertEdition(
                entity.copy(
                    status = EditionStatus.PENDING.name,
                    localPdfPath = null,
                    bytesTotal = 0L,
                    pageCount = 0,
                    fetchedAt = null,
                ),
            )
            cleared++
        }
        cleared
    }
}
