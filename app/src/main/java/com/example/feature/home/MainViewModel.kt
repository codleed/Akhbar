package com.example.feature.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.core.database.UserPreferences
import com.example.core.database.entity.DocumentStateEntity
import com.example.core.firebase.CloudSyncUiState
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.EnglishStrings
import com.example.core.i18n.UrduStrings
import com.example.core.pdfengine.SamplePdfGenerator
import com.example.feature.epaper.model.EditionStatus
import com.example.feature.epaper.model.EpaperEdition
import com.example.feature.epaper.model.ReadingPreset
import com.example.feature.epaper.util.EpaperDateHelper
import com.example.feature.epaper.worker.EpaperPrefetchWorker
import com.example.feature.reader.model.ReaderThemeMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class HomeUiState(
    val todayKey: String = EpaperDateHelper.todayCanonicalKey(),
    val todayEdition: EpaperEdition? = null,
    val selectedDateKey: String = EpaperDateHelper.todayCanonicalKey(),
    val recentEditions: List<EpaperEdition> = emptyList(),
    val documents: List<DocumentStateEntity> = emptyList(),
    val totalCachedBytes: Long = 0L,
    val preferences: UserPreferences = UserPreferences(),
    val isFetchingToday: Boolean = false,
    val statusMessage: String? = null,
)

class MainViewModel(
    private val appContext: Context,
    private val container: AppContainer,
) : ViewModel() {

    private val selectedDateKey = MutableStateFlow(EpaperDateHelper.todayCanonicalKey())
    private val isFetching = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    private val _openReaderDocId = MutableStateFlow<String?>(null)
    val openReaderDocId: StateFlow<String?> = _openReaderDocId.asStateFlow()

    private val _notFoundNotice = MutableStateFlow<EpaperEdition?>(null)
    val notFoundNotice: StateFlow<EpaperEdition?> = _notFoundNotice.asStateFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        container.epaperRepository.observeAllEditions(),
        container.readerRepository.observeAllDocuments(),
        container.epaperRepository.observeTotalCachedBytes(),
        container.preferencesRepository.preferencesFlow,
        selectedDateKey,
    ) { editions, docs, cachedBytes, prefs, selectedKey ->
        val today = EpaperDateHelper.todayCanonicalKey()
        val todayEd = editions.firstOrNull { it.editionDate == today }
        HomeUiState(
            todayKey = today,
            todayEdition = todayEd,
            selectedDateKey = selectedKey,
            recentEditions = editions,
            documents = docs,
            totalCachedBytes = cachedBytes,
            preferences = prefs,
            isFetchingToday = todayEd?.status == EditionStatus.FETCHING,
            statusMessage = statusMessage.value,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    val cloudSyncState: StateFlow<CloudSyncUiState> = combine(
        container.cloudSyncRepository.observeStarredEditions(),
        container.cloudSyncRepository.observeBookmarks(),
    ) { starred, bookmarks ->
        CloudSyncUiState.Ready(
            starredCount = starred.count { it.starred },
            bookmarkCount = bookmarks.size,
        ) as CloudSyncUiState
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        emit(CloudSyncUiState.Error(rootError.message ?: activeStrings().syncFailed))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CloudSyncUiState.Loading,
    )

    init {
        viewModelScope.launch {
            ensureSampleDocumentRegistered()
        }
    }

    private suspend fun ensureSampleDocumentRegistered(): DocumentStateEntity {
        val sample = SamplePdfGenerator.ensureSampleDocument(appContext)
        val existing = container.readerRepository.getDocument(sample.docId)
        if (existing != null) {
            if (existing.title == "Qalam Reader & NDK Guide") {
                val renamed = existing.copy(title = sample.title)
                container.readerRepository.upsertDocument(renamed)
                return renamed
            }
            return existing
        }
        val entity = DocumentStateEntity(
            docId = sample.docId,
            title = sample.title,
            uriOrPath = sample.filePath,
            sourceType = "SAMPLE",
            pageCount = sample.pageCount,
            readingMode = "CONTINUOUS",
            isRtl = false,
            themeMode = ReaderThemeMode.LIGHT.name,
            bytesSize = sample.bytesSize,
            lastOpenedAt = System.currentTimeMillis(),
        )
        container.readerRepository.upsertDocument(entity)
        return entity
    }

    fun selectEpaperDate(canonicalDate: String) {
        selectedDateKey.value = canonicalDate
        viewModelScope.launch {
            container.epaperRepository.ensureEditionSeeded(canonicalDate)
        }
    }

    fun fetchEdition(canonicalDate: String, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            isFetching.value = true
            statusMessage.value = null
            val result = container.epaperRepository.fetchEdition(canonicalDate, forceRefresh = forceRefresh)
            isFetching.value = false
            val s = activeStrings()
            when (result.status) {
                EditionStatus.READY_PDF -> statusMessage.value = s.editionReadyFormat(result.displayDate)
                EditionStatus.READY_PAGES -> statusMessage.value = s.loadedPagesFormat(result.pageCount, result.displayDate)
                EditionStatus.NOT_PUBLISHED -> _notFoundNotice.value = result
                EditionStatus.FAILED_TRANSIENT -> statusMessage.value = s.connectionIssue
                EditionStatus.FAILED_PERMANENT -> statusMessage.value = s.blockedByPublisher
                else -> Unit
            }
        }
    }

    fun dismissNotFoundNotice() {
        _notFoundNotice.value = null
    }

    fun checkPreviousDay(canonicalDate: String) {
        val prev = EpaperDateHelper.previousCanonicalDate(canonicalDate)
        _notFoundNotice.value = null
        selectEpaperDate(prev)
        fetchEdition(prev)
    }

    fun openEditionInReaderOrFetch(edition: EpaperEdition) {
        val localPath = edition.localPdfPath
        if ((edition.status == EditionStatus.READY_PDF || edition.status == EditionStatus.READY_PAGES) &&
            !localPath.isNullOrBlank() && File(localPath).exists()
        ) {
            viewModelScope.launch {
                val docId = "epaper_${edition.editionDate}"
                val prefs = container.preferencesRepository.preferencesFlow
                val existing = container.readerRepository.getDocument(docId)
                val entity = existing?.copy(
                    uriOrPath = localPath,
                    pageCount = edition.pageCount.coerceAtLeast(existing.pageCount),
                    lastOpenedAt = System.currentTimeMillis(),
                ) ?: DocumentStateEntity(
                    docId = docId,
                    title = "Daily Jang Quetta • ${edition.displayDate}",
                    uriOrPath = localPath,
                    sourceType = "EPAPER",
                    pageCount = edition.pageCount.coerceAtLeast(1),
                    readingMode = "SINGLE",
                    isRtl = true,
                    themeMode = ReaderThemeMode.SCAN_TINT.name,
                    epaperEditionDate = edition.editionDate,
                    bytesSize = edition.bytesTotal,
                    lastOpenedAt = System.currentTimeMillis(),
                )
                container.readerRepository.upsertDocument(entity)
                container.epaperRepository.markEditionOpened(edition.editionDate)
                _openReaderDocId.value = docId
            }
        } else {
            fetchEdition(edition.editionDate)
        }
    }

    fun openSampleGuide() {
        viewModelScope.launch {
            val doc = ensureSampleDocumentRegistered()
            _openReaderDocId.value = doc.docId
        }
    }

    fun importAndOpenPdfUri(uri: Uri, sourceType: String = "SAF") {
        viewModelScope.launch {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val displayName = queryDisplayName(uri) ?: "Document.pdf"
            val docId = "pdf_${UUID.nameUUIDFromBytes(uri.toString().toByteArray())}"
            val existing = container.readerRepository.getDocument(docId)
            val entity = existing?.copy(lastOpenedAt = System.currentTimeMillis()) ?: DocumentStateEntity(
                docId = docId,
                title = displayName.removeSuffix(".pdf"),
                uriOrPath = uri.toString(),
                sourceType = sourceType,
                pageCount = 1,
                readingMode = "CONTINUOUS",
                isRtl = false,
                themeMode = uiState.value.preferences.defaultReaderTheme.name,
                bytesSize = queryFileSize(uri),
                lastOpenedAt = System.currentTimeMillis(),
            )
            container.readerRepository.upsertDocument(entity)
            _openReaderDocId.value = docId
        }
    }

    fun consumeOpenReaderEvent() {
        _openReaderDocId.value = null
    }

    fun toggleDocumentStar(doc: DocumentStateEntity) {
        viewModelScope.launch {
            val newStarred = !doc.isStarred
            container.readerRepository.setStarred(doc.docId, newStarred)
            val edDate = doc.epaperEditionDate
            if (!edDate.isNullOrBlank()) {
                if (newStarred) {
                    container.cloudSyncRepository.syncStarredEdition(
                        editionDate = edDate,
                        displayDate = EpaperDateHelper.toDisplayDate(edDate),
                        title = doc.title,
                        lastPage = doc.lastPage,
                        pageCount = doc.pageCount,
                        starred = true,
                    )
                } else {
                    container.cloudSyncRepository.deleteStarredEdition(edDate)
                }
            }
        }
    }

    fun removeDocument(doc: DocumentStateEntity) {
        viewModelScope.launch {
            container.readerRepository.deleteDocument(doc.docId)
        }
    }

    fun setReadingPreset(preset: ReadingPreset) {
        viewModelScope.launch {
            container.preferencesRepository.setReadingPreset(preset)
            container.cloudSyncRepository.syncPreferences(
                uiState.value.preferences.copy(readingPreset = preset),
            )
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setDarkMode(enabled)
            container.cloudSyncRepository.syncPreferences(
                uiState.value.preferences.copy(darkMode = enabled),
            )
        }
    }

    fun setDefaultReaderTheme(theme: ReaderThemeMode) {
        viewModelScope.launch {
            container.preferencesRepository.setDefaultReaderTheme(theme)
            container.cloudSyncRepository.syncPreferences(
                uiState.value.preferences.copy(defaultReaderTheme = theme),
            )
        }
    }

    fun setAutoPrefetch(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setAutoPrefetch(enabled)
            if (enabled) {
                EpaperPrefetchWorker.scheduleMorningPrefetch(appContext)
            } else {
                EpaperPrefetchWorker.cancelMorningPrefetch(appContext)
            }
        }
    }

    fun setRetentionDays(days: Int) {
        viewModelScope.launch {
            container.preferencesRepository.setRetentionDays(days)
            container.epaperRepository.runCacheEviction(days)
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            container.preferencesRepository.setAppLanguage(language)
            container.cloudSyncRepository.syncPreferences(
                uiState.value.preferences.copy(appLanguage = language),
            )
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            val prefsResult = container.cloudSyncRepository.syncPreferences(uiState.value.preferences)
            uiState.value.documents
                .filter { it.isStarred && !it.epaperEditionDate.isNullOrBlank() }
                .forEach { doc ->
                    val edDate = doc.epaperEditionDate ?: return@forEach
                    container.cloudSyncRepository.syncStarredEdition(
                        editionDate = edDate,
                        displayDate = EpaperDateHelper.toDisplayDate(edDate),
                        title = doc.title,
                        lastPage = doc.lastPage,
                        pageCount = doc.pageCount,
                        starred = true,
                    )
                }
            statusMessage.value = if (prefsResult.isSuccess) {
                activeStrings().syncedSuccess
            } else {
                activeStrings().syncFailed
            }
        }
    }

    private fun activeStrings() =
        if (uiState.value.preferences.appLanguage == AppLanguage.URDU) UrduStrings else EnglishStrings

    fun clearEpaperCache() {
        viewModelScope.launch {
            val cleared = container.epaperRepository.clearAllCachedEditions()
            statusMessage.value = activeStrings().clearedCacheFormat(cleared)
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    private fun queryFileSize(uri: Uri): Long = runCatching {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else 0L
            } ?: 0L
    }.getOrDefault(0L)

    class Factory(
        private val context: Context,
        private val container: AppContainer,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(context.applicationContext, container) as T
        }
    }
}
