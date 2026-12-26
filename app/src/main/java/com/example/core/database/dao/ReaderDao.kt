package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.example.core.database.entity.AnnotationEntity
import com.example.core.database.entity.BookmarkEntity
import com.example.core.database.entity.DocumentStateEntity
import com.example.core.database.entity.FormEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReaderDao {
    @Query("SELECT * FROM document_states ORDER BY last_opened_at DESC")
    fun observeAllDocuments(): Flow<List<DocumentStateEntity>>

    @Query("SELECT * FROM document_states WHERE doc_id = :docId LIMIT 1")
    fun observeDocument(docId: String): Flow<DocumentStateEntity?>

    @Query("SELECT * FROM document_states WHERE doc_id = :docId LIMIT 1")
    suspend fun getDocument(docId: String): DocumentStateEntity?

    @Upsert
    suspend fun upsertDocument(document: DocumentStateEntity)

    @Query("SELECT epaper_edition_date FROM document_states WHERE is_starred = 1 AND epaper_edition_date IS NOT NULL")
    suspend fun getStarredEpaperDates(): List<String>

    @Query("UPDATE document_states SET is_starred = :starred WHERE doc_id = :docId")
    suspend fun setStarred(docId: String, starred: Boolean)

    @Query("DELETE FROM document_states WHERE doc_id = :docId")
    suspend fun deleteDocument(docId: String)

    // Bookmarks
    @Query("SELECT * FROM bookmarks WHERE doc_id = :docId ORDER BY page_number ASC")
    fun observeBookmarks(docId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE doc_id = :docId AND page_number = :pageNumber LIMIT 1")
    suspend fun findBookmark(docId: String, pageNumber: Int): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE doc_id = :docId AND page_number = :pageNumber")
    suspend fun deleteBookmark(docId: String, pageNumber: Int)

    @Query("SELECT DISTINCT d.epaper_edition_date FROM bookmarks b INNER JOIN document_states d ON b.doc_id = d.doc_id WHERE d.epaper_edition_date IS NOT NULL")
    suspend fun getBookmarkedEpaperDates(): List<String>

    // Annotations
    @Query("SELECT * FROM annotations WHERE doc_id = :docId ORDER BY created_at ASC")
    fun observeAnnotations(docId: String): Flow<List<AnnotationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnnotation(annotation: AnnotationEntity): Long

    @Query("DELETE FROM annotations WHERE id = :id")
    suspend fun deleteAnnotation(id: Long)

    @Query("DELETE FROM annotations WHERE doc_id = :docId AND page_number = :pageNumber")
    suspend fun clearPageAnnotations(docId: String, pageNumber: Int)

    // AcroForm entries
    @Query("SELECT * FROM form_entries WHERE doc_id = :docId")
    fun observeFormEntries(docId: String): Flow<List<FormEntryEntity>>

    @Upsert
    suspend fun upsertFormEntry(entry: FormEntryEntity)
}
