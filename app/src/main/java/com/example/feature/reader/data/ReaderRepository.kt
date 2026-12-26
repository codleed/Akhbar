package com.example.feature.reader.data

import com.example.core.database.dao.ReaderDao
import com.example.core.database.entity.AnnotationEntity
import com.example.core.database.entity.BookmarkEntity
import com.example.core.database.entity.DocumentStateEntity
import com.example.core.database.entity.FormEntryEntity
import kotlinx.coroutines.flow.Flow

class ReaderRepository(
    private val readerDao: ReaderDao,
) {
    fun observeAllDocuments(): Flow<List<DocumentStateEntity>> = readerDao.observeAllDocuments()

    fun observeDocument(docId: String): Flow<DocumentStateEntity?> = readerDao.observeDocument(docId)

    suspend fun getDocument(docId: String): DocumentStateEntity? = readerDao.getDocument(docId)

    suspend fun upsertDocument(doc: DocumentStateEntity) = readerDao.upsertDocument(doc)

    suspend fun setStarred(docId: String, starred: Boolean) = readerDao.setStarred(docId, starred)

    suspend fun deleteDocument(docId: String) = readerDao.deleteDocument(docId)

    fun observeBookmarks(docId: String): Flow<List<BookmarkEntity>> = readerDao.observeBookmarks(docId)

    suspend fun toggleBookmark(docId: String, pageNumber: Int, label: String): Boolean {
        val existing = readerDao.findBookmark(docId, pageNumber)
        return if (existing != null) {
            readerDao.deleteBookmark(docId, pageNumber)
            false
        } else {
            readerDao.insertBookmark(
                BookmarkEntity(docId = docId, pageNumber = pageNumber, label = label),
            )
            true
        }
    }

    fun observeAnnotations(docId: String): Flow<List<AnnotationEntity>> =
        readerDao.observeAnnotations(docId)

    suspend fun addAnnotation(annotation: AnnotationEntity): Long =
        readerDao.insertAnnotation(annotation)

    suspend fun deleteAnnotation(id: Long) = readerDao.deleteAnnotation(id)

    suspend fun clearPageAnnotations(docId: String, pageNumber: Int) =
        readerDao.clearPageAnnotations(docId, pageNumber)

    fun observeFormEntries(docId: String): Flow<List<FormEntryEntity>> =
        readerDao.observeFormEntries(docId)

    suspend fun saveFormEntry(docId: String, key: String, value: String) =
        readerDao.upsertFormEntry(
            FormEntryEntity(docId = docId, fieldKey = key, fieldValue = value),
        )
}
