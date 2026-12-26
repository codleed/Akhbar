package com.example.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "document_states",
    indices = [Index(value = ["last_opened_at"])],
)
data class DocumentStateEntity(
    @PrimaryKey @ColumnInfo(name = "doc_id") val docId: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "uri_or_path") val uriOrPath: String,
    @ColumnInfo(name = "source_type") val sourceType: String, // "SAMPLE" | "SAF" | "EPAPER" | "INTENT"
    @ColumnInfo(name = "page_count") val pageCount: Int = 1,
    @ColumnInfo(name = "last_page") val lastPage: Int = 0,
    @ColumnInfo(name = "zoom_level") val zoomLevel: Float = 1.0f,
    @ColumnInfo(name = "scroll_offset") val scrollOffset: Float = 0f,
    @ColumnInfo(name = "reading_mode") val readingMode: String = "CONTINUOUS", // "CONTINUOUS" | "SINGLE" | "DOUBLE"
    @ColumnInfo(name = "is_rtl") val isRtl: Boolean = false,
    @ColumnInfo(name = "theme_mode") val themeMode: String = "LIGHT", // "LIGHT" | "SEPIA" | "OLED_DARK" | "SCAN_TINT"
    @ColumnInfo(name = "is_starred") val isStarred: Boolean = false,
    @ColumnInfo(name = "bytes_size") val bytesSize: Long = 0L,
    @ColumnInfo(name = "epaper_edition_date") val epaperEditionDate: String? = null,
    @ColumnInfo(name = "last_opened_at") val lastOpenedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["doc_id", "page_number"])],
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "doc_id") val docId: String,
    @ColumnInfo(name = "page_number") val pageNumber: Int,
    @ColumnInfo(name = "label") val label: String,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "annotations",
    indices = [Index(value = ["doc_id", "page_number"])],
)
data class AnnotationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "doc_id") val docId: String,
    @ColumnInfo(name = "page_number") val pageNumber: Int,
    @ColumnInfo(name = "kind") val kind: String, // "HIGHLIGHT" | "UNDERLINE" | "STRIKE" | "INK" | "NOTE"
    @ColumnInfo(name = "color_argb") val colorArgb: Long,
    @ColumnInfo(name = "points_json") val pointsJson: String, // normalized [0..1] coords or rect
    @ColumnInfo(name = "note_text") val noteText: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "form_entries",
    primaryKeys = ["doc_id", "field_key"],
)
data class FormEntryEntity(
    @ColumnInfo(name = "doc_id") val docId: String,
    @ColumnInfo(name = "field_key") val fieldKey: String,
    @ColumnInfo(name = "field_value") val fieldValue: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
)
