package com.example.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.feature.epaper.model.EditionStatus
import com.example.feature.epaper.model.EpaperEdition
import com.example.feature.epaper.model.EpaperPage
import com.example.feature.epaper.model.EpaperSourceKind

@Entity(
    tableName = "epaper_editions",
    indices = [
        Index(name = "idx_epaper_status_retry", value = ["status", "next_retry_at"]),
        Index(name = "idx_epaper_last_opened", value = ["last_opened_at"]),
    ],
)
data class EpaperEditionEntity(
    @PrimaryKey @ColumnInfo(name = "edition_date") val editionDate: String,
    @ColumnInfo(name = "display_date") val displayDate: String,
    @ColumnInfo(name = "edition_url") val editionUrl: String,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "source_kind") val sourceKind: String? = null,
    @ColumnInfo(name = "local_pdf_path") val localPdfPath: String? = null,
    @ColumnInfo(name = "page_count") val pageCount: Int = 0,
    @ColumnInfo(name = "bytes_total") val bytesTotal: Long = 0L,
    @ColumnInfo(name = "etag") val etag: String? = null,
    @ColumnInfo(name = "last_modified") val lastModified: String? = null,
    @ColumnInfo(name = "attempts") val attempts: Int = 0,
    @ColumnInfo(name = "last_error") val lastError: String? = null,
    @ColumnInfo(name = "next_retry_at") val nextRetryAt: Long? = null,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long? = null,
    @ColumnInfo(name = "last_opened_at") val lastOpenedAt: Long? = null,
) {
    fun toDomain(): EpaperEdition = EpaperEdition(
        editionDate = editionDate,
        displayDate = displayDate,
        editionUrl = editionUrl,
        status = runCatching { EditionStatus.valueOf(status) }.getOrDefault(EditionStatus.PENDING),
        sourceKind = sourceKind?.let { runCatching { EpaperSourceKind.valueOf(it) }.getOrNull() },
        localPdfPath = localPdfPath,
        pageCount = pageCount,
        bytesTotal = bytesTotal,
        etag = etag,
        lastModified = lastModified,
        attempts = attempts,
        lastError = lastError,
        nextRetryAt = nextRetryAt,
        fetchedAt = fetchedAt,
        lastOpenedAt = lastOpenedAt,
    )
}

fun EpaperEdition.toEntity(): EpaperEditionEntity = EpaperEditionEntity(
    editionDate = editionDate,
    displayDate = displayDate,
    editionUrl = editionUrl,
    status = status.name,
    sourceKind = sourceKind?.name,
    localPdfPath = localPdfPath,
    pageCount = pageCount,
    bytesTotal = bytesTotal,
    etag = etag,
    lastModified = lastModified,
    attempts = attempts,
    lastError = lastError,
    nextRetryAt = nextRetryAt,
    fetchedAt = fetchedAt,
    lastOpenedAt = lastOpenedAt,
)

@Entity(
    tableName = "epaper_pages",
    primaryKeys = ["edition_date", "page_number"],
    foreignKeys = [
        ForeignKey(
            entity = EpaperEditionEntity::class,
            parentColumns = ["edition_date"],
            childColumns = ["edition_date"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class EpaperPageEntity(
    @ColumnInfo(name = "edition_date") val editionDate: String,
    @ColumnInfo(name = "page_number") val pageNumber: Int,
    @ColumnInfo(name = "remote_url") val remoteUrl: String,
    @ColumnInfo(name = "local_path") val localPath: String? = null,
    @ColumnInfo(name = "checksum_sha256") val checksumSha256: String? = null,
    @ColumnInfo(name = "status") val status: String = "pending",
) {
    fun toDomain(): EpaperPage = EpaperPage(
        editionDate = editionDate,
        pageNumber = pageNumber,
        remoteUrl = remoteUrl,
        localPath = localPath,
        checksumSha256 = checksumSha256,
        status = status,
    )
}
