package com.example.feature.epaper.model

enum class EditionStatus {
    PENDING,
    FETCHING,
    READY_PDF,
    READY_PAGES,
    NOT_PUBLISHED,
    FAILED_TRANSIENT,
    FAILED_PERMANENT,
}

enum class EpaperSourceKind {
    DIRECT_PDF,
    PAGE_SEQUENCE,
    BROWSER_FALLBACK,
}

enum class ReadingPreset {
    STANDARD,
    LARGE_PRINT,
    HIGH_CONTRAST,
}

data class EpaperEdition(
    val editionDate: String,          // YYYY-MM-DD (Asia/Karachi canonical key)
    val displayDate: String,          // DD-MM-YYYY (used in Jang URL)
    val editionUrl: String,           // https://e.jang.com.pk/quetta/{DD-MM-YYYY}/page1#_
    val status: EditionStatus,
    val sourceKind: EpaperSourceKind?,
    val localPdfPath: String?,        // Absolute app-private cache path
    val pageCount: Int,
    val bytesTotal: Long,
    val etag: String?,
    val lastModified: String?,
    val attempts: Int,
    val lastError: String?,
    val nextRetryAt: Long?,           // Unix epoch ms
    val fetchedAt: Long?,             // Unix epoch ms
    val lastOpenedAt: Long?,          // Unix epoch ms
)

data class EpaperPage(
    val editionDate: String,
    val pageNumber: Int,              // 1-indexed
    val remoteUrl: String,
    val localPath: String?,
    val checksumSha256: String?,
    val status: String,               // "pending" | "downloaded" | "failed"
)
