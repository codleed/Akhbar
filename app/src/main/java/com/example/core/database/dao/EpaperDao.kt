package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.example.core.database.entity.EpaperEditionEntity
import com.example.core.database.entity.EpaperPageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EpaperDao {
    @Query("SELECT * FROM epaper_editions ORDER BY edition_date DESC")
    fun observeAllEditions(): Flow<List<EpaperEditionEntity>>

    @Query("SELECT * FROM epaper_editions WHERE edition_date = :editionDate LIMIT 1")
    fun observeEdition(editionDate: String): Flow<EpaperEditionEntity?>

    @Query("SELECT * FROM epaper_editions WHERE edition_date = :editionDate LIMIT 1")
    suspend fun getEdition(editionDate: String): EpaperEditionEntity?

    @Upsert
    suspend fun upsertEdition(edition: EpaperEditionEntity)

    @Query(
        "UPDATE epaper_editions SET last_opened_at = :openedAt WHERE edition_date = :editionDate"
    )
    suspend fun markOpened(editionDate: String, openedAt: Long)

    @Query("SELECT * FROM epaper_pages WHERE edition_date = :editionDate ORDER BY page_number ASC")
    fun observePages(editionDate: String): Flow<List<EpaperPageEntity>>

    @Query("SELECT * FROM epaper_pages WHERE edition_date = :editionDate ORDER BY page_number ASC")
    suspend fun getPages(editionDate: String): List<EpaperPageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPages(pages: List<EpaperPageEntity>)

    @Query("DELETE FROM epaper_pages WHERE edition_date = :editionDate")
    suspend fun deletePagesForEdition(editionDate: String)

    @Query(
        "SELECT * FROM epaper_editions WHERE status IN ('READY_PDF', 'READY_PAGES') " +
            "ORDER BY edition_date DESC"
    )
    suspend fun getCachedEditionsNewestFirst(): List<EpaperEditionEntity>

    @Query("DELETE FROM epaper_editions WHERE edition_date = :editionDate")
    suspend fun deleteEdition(editionDate: String)

    @Query(
        "SELECT COALESCE(SUM(bytes_total), 0) FROM epaper_editions WHERE status IN ('READY_PDF', 'READY_PAGES')"
    )
    fun observeTotalCachedBytes(): Flow<Long>

    @Query(
        "SELECT * FROM epaper_editions WHERE status IN ('FAILED_TRANSIENT', 'NOT_PUBLISHED') " +
            "AND next_retry_at IS NOT NULL AND next_retry_at <= :nowMs ORDER BY next_retry_at ASC"
    )
    suspend fun getEditionsDueForRetry(nowMs: Long): List<EpaperEditionEntity>
}
