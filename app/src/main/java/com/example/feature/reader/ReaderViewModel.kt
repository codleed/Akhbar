package com.example.feature.reader

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.core.database.entity.AnnotationEntity
import com.example.core.database.entity.BookmarkEntity
import com.example.core.database.entity.DocumentStateEntity
import com.example.core.pdfengine.EngineTelemetry
import com.example.core.pdfengine.SamplePdfGenerator
import com.example.feature.reader.model.AcroFormField
import com.example.feature.reader.model.AnnotationTool
import com.example.feature.reader.model.PageDimension
import com.example.feature.reader.model.PdfPasswordRequiredException
import com.example.feature.reader.model.ReaderThemeMode
import com.example.feature.reader.model.ReadingMode
import com.example.feature.reader.model.SearchMatch
import com.example.feature.reader.model.TocEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReaderUiState(
    val isLoading: Boolean = true,
    val docId: String = "",
    val title: String = "",
    val uriOrPath: String = "",
    val pageCount: Int = 0,
    val currentPage: Int = 0,
    val zoomLevel: Float = 1.0f,
    val readingMode: ReadingMode = ReadingMode.CONTINUOUS,
    val isRtl: Boolean = false,
    val themeMode: ReaderThemeMode = ReaderThemeMode.LIGHT,
    val isStarred: Boolean = false,
    val activeTool: AnnotationTool = AnnotationTool.NONE,
    val activeColorArgb: Long = 0x80F5C542L,
    val showChrome: Boolean = true,
    val showThumbnails: Boolean = false,
    val errorMessage: String? = null,
    val passwordRequired: Boolean = false,
    val bookmarks: List<BookmarkEntity> = emptyList(),
    val annotations: List<AnnotationEntity> = emptyList(),
    val tocEntries: List<TocEntry> = emptyList(),
    val formFields: List<AcroFormField> = emptyList(),
    val formValues: Map<String, String> = emptyMap(),
    val searchQuery: String = "",
    val searchMatches: List<SearchMatch> = emptyList(),
    val telemetry: EngineTelemetry? = null,
    val selectedPageText: String = "",
) {
    val isCurrentPageBookmarked: Boolean
        get() = bookmarks.any { it.pageNumber == currentPage }
}

class ReaderViewModel(
    private val appContext: Context,
    private val container: AppContainer,
    private val docId: String,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReaderUiState(docId = docId))
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private var documentEntity: DocumentStateEntity? = null
    private var searchableIndex: Map<Int, String> = emptyMap()

    init {
        loadDocument()
        observeSidecars()
    }

    private fun observeSidecars() {
        viewModelScope.launch {
            container.readerRepository.observeBookmarks(docId).collect { list ->
                _uiState.update { it.copy(bookmarks = list) }
            }
        }
        viewModelScope.launch {
            container.readerRepository.observeAnnotations(docId).collect { list ->
                _uiState.update { it.copy(annotations = list) }
            }
        }
        viewModelScope.launch {
            container.readerRepository.observeFormEntries(docId).collect { list ->
                _uiState.update { it.copy(formValues = list.associate { e -> e.fieldKey to e.fieldValue }) }
            }
        }
    }

    fun loadDocument(passwordAttempt: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, passwordRequired = false) }
            val entity = container.readerRepository.getDocument(docId)
            if (entity == null) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Document record not found.")
                }
                return@launch
            }
            documentEntity = entity

            // Populate TOC/Search/Form metadata when viewing the bundled sample architecture guide
            var toc: List<TocEntry> = emptyList()
            var forms: List<AcroFormField> = emptyList()
            if (docId == SamplePdfGenerator.SAMPLE_DOC_ID) {
                val meta = SamplePdfGenerator.ensureSampleDocument(appContext)
                toc = meta.toc
                forms = meta.formFields
                searchableIndex = meta.searchablePageText
            }

            val result = container.pdfEngine.open(entity.uriOrPath)
            result.onSuccess { count ->
                if (toc.isEmpty()) {
                    toc = List(count) { idx -> TocEntry("Page ${idx + 1}", idx, 0) }
                }
                val mode = runCatching { ReadingMode.valueOf(entity.readingMode) }
                    .getOrDefault(ReadingMode.CONTINUOUS)
                val theme = runCatching { ReaderThemeMode.valueOf(entity.themeMode) }
                    .getOrDefault(ReaderThemeMode.LIGHT)
                val restoredPage = entity.lastPage.coerceIn(0, (count - 1).coerceAtLeast(0))

                container.readerRepository.upsertDocument(
                    entity.copy(pageCount = count, lastOpenedAt = System.currentTimeMillis()),
                )

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        title = entity.title,
                        uriOrPath = entity.uriOrPath,
                        pageCount = count,
                        currentPage = restoredPage,
                        zoomLevel = entity.zoomLevel.coerceIn(1f, 4f),
                        readingMode = mode,
                        isRtl = entity.isRtl,
                        themeMode = theme,
                        isStarred = entity.isStarred,
                        tocEntries = toc,
                        formFields = forms,
                        telemetry = container.pdfEngine.getTelemetry(),
                        selectedPageText = searchableIndex[restoredPage]
                            ?: "Selectable text extraction requires bundled native libpdfium.so or embedded PDF text stream for page ${restoredPage + 1}.",
                    )
                }
                container.pdfEngine.prefetchAround(restoredPage, 960)
            }.onFailure { err ->
                if (err is PdfPasswordRequiredException) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            title = entity.title,
                            passwordRequired = true,
                            errorMessage = if (passwordAttempt != null) {
                                "Incorrect password. Android's PdfRenderer cannot unlock encrypted PDFs until libpdfium.so is bundled."
                            } else {
                                "This PDF is password protected."
                            },
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            title = entity.title,
                            errorMessage = err.message ?: "Unable to open PDF document.",
                        )
                    }
                }
            }
        }
    }

    fun getPageDimension(pageIndex: Int): PageDimension =
        container.pdfEngine.getPageDimension(pageIndex)

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int, highQuality: Boolean = false): Bitmap? {
        val bmp = container.pdfEngine.renderPage(pageIndex, targetWidthPx, highQuality)
        _uiState.update { it.copy(telemetry = container.pdfEngine.getTelemetry()) }
        return bmp
    }

    suspend fun renderTile(
        pageIndex: Int,
        tileWidthPx: Int,
        tileHeightPx: Int,
        normLeft: Float,
        normTop: Float,
        normRight: Float,
        normBottom: Float,
    ): Bitmap? {
        val bmp = container.pdfEngine.renderTile(
            pageIndex,
            tileWidthPx,
            tileHeightPx,
            normLeft,
            normTop,
            normRight,
            normBottom,
        )
        _uiState.update { it.copy(telemetry = container.pdfEngine.getTelemetry()) }
        return bmp
    }

    suspend fun renderThumbnail(pageIndex: Int): Bitmap? =
        container.pdfEngine.renderThumbnail(pageIndex)

    fun setCurrentPage(pageIndex: Int) {
        val maxPage = (_uiState.value.pageCount - 1).coerceAtLeast(0)
        val clamped = pageIndex.coerceIn(0, maxPage)
        if (_uiState.value.currentPage == clamped) return
        _uiState.update {
            it.copy(
                currentPage = clamped,
                selectedPageText = searchableIndex[clamped]
                    ?: "Page ${clamped + 1} of ${it.pageCount} — ${it.title}",
            )
        }
        container.pdfEngine.prefetchAround(clamped, 960)
        persistState()
    }

    fun setZoomLevel(zoom: Float) {
        val clamped = zoom.coerceIn(1f, 4f)
        _uiState.update { it.copy(zoomLevel = clamped) }
        persistState()
    }

    fun setReadingMode(mode: ReadingMode) {
        _uiState.update { it.copy(readingMode = mode) }
        persistState()
    }

    fun toggleRtl() {
        _uiState.update { it.copy(isRtl = !it.isRtl) }
        persistState()
    }

    fun setThemeMode(mode: ReaderThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
        persistState()
    }

    fun setActiveTool(tool: AnnotationTool) {
        _uiState.update { it.copy(activeTool = tool) }
    }

    fun setActiveColor(colorArgb: Long) {
        _uiState.update { it.copy(activeColorArgb = colorArgb) }
    }

    fun toggleChrome() {
        _uiState.update { it.copy(showChrome = !it.showChrome) }
    }

    fun toggleThumbnails() {
        _uiState.update { it.copy(showThumbnails = !it.showThumbnails) }
    }

    fun toggleBookmark() {
        val state = _uiState.value
        viewModelScope.launch {
            container.readerRepository.toggleBookmark(
                docId = state.docId,
                pageNumber = state.currentPage,
                label = "Page ${state.currentPage + 1}",
            )
        }
    }

    fun toggleStar() {
        val next = !_uiState.value.isStarred
        _uiState.update { it.copy(isStarred = next) }
        viewModelScope.launch {
            container.readerRepository.setStarred(docId, next)
        }
    }

    fun addAnnotation(
        pageIndex: Int,
        kind: AnnotationTool,
        colorArgb: Long,
        pointsJson: String,
        noteText: String = "",
    ) {
        if (kind == AnnotationTool.NONE) return
        viewModelScope.launch {
            container.readerRepository.addAnnotation(
                AnnotationEntity(
                    docId = docId,
                    pageNumber = pageIndex,
                    kind = kind.name,
                    colorArgb = colorArgb,
                    pointsJson = pointsJson,
                    noteText = noteText,
                ),
            )
        }
    }

    fun deleteAnnotation(id: Long) {
        viewModelScope.launch {
            container.readerRepository.deleteAnnotation(id)
        }
    }

    fun clearPageAnnotations(pageIndex: Int) {
        viewModelScope.launch {
            container.readerRepository.clearPageAnnotations(docId, pageIndex)
        }
    }

    fun saveFormValue(fieldKey: String, value: String) {
        viewModelScope.launch {
            container.readerRepository.saveFormEntry(docId, fieldKey, value)
        }
    }

    fun updateSearchQuery(query: String) {
        val trimmed = query.trim()
        val matches = if (trimmed.length < 2) {
            emptyList()
        } else {
            val lower = trimmed.lowercase()
            searchableIndex.entries.mapNotNull { (pageIdx, content) ->
                val hitIdx = content.lowercase().indexOf(lower)
                if (hitIdx >= 0) {
                    val start = (hitIdx - 24).coerceAtLeast(0)
                    val end = (hitIdx + trimmed.length + 38).coerceAtMost(content.length)
                    SearchMatch(
                        pageIndex = pageIdx,
                        snippet = content.substring(start, end),
                        query = trimmed,
                    )
                } else null
            }
        }
        _uiState.update { it.copy(searchQuery = query, searchMatches = matches) }
    }

    private fun persistState() {
        val existing = documentEntity ?: return
        val s = _uiState.value
        val updated = existing.copy(
            lastPage = s.currentPage,
            zoomLevel = s.zoomLevel,
            readingMode = s.readingMode.name,
            isRtl = s.isRtl,
            themeMode = s.themeMode.name,
            isStarred = s.isStarred,
            lastOpenedAt = System.currentTimeMillis(),
        )
        documentEntity = updated
        viewModelScope.launch {
            container.readerRepository.upsertDocument(updated)
        }
    }

    override fun onCleared() {
        super.onCleared()
        persistState()
        documentEntity?.epaperEditionDate?.let {
            if (container.epaperRepository.currentlyOpenEditionDate == it) {
                container.epaperRepository.currentlyOpenEditionDate = null
            }
        }
    }

    class Factory(
        private val context: Context,
        private val container: AppContainer,
        private val docId: String,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReaderViewModel(context.applicationContext, container, docId) as T
        }
    }
}
