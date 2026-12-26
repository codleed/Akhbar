package com.example.feature.reader.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowLeft
import androidx.compose.material.icons.automirrored.rounded.ArrowRight
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.DynamicForm
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.database.entity.AnnotationEntity
import com.example.core.util.DocumentActions
import com.example.feature.reader.ReaderViewModel
import com.example.feature.reader.model.AnnotationTool
import com.example.feature.reader.model.ReaderColorMatrices
import com.example.feature.reader.model.ReaderThemeMode
import com.example.feature.reader.model.ReadingMode
import kotlinx.coroutines.launch
import kotlin.math.ceil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    viewModel: ReaderViewModel,
    highContrastPreset: Boolean,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showOutlineSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showFormSheet by remember { mutableStateOf(false) }
    var showTextSheet by remember { mutableStateOf(false) }
    var showAnnotToolbar by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var pendingNoteCoords by remember { mutableStateOf<Pair<Int, Offset>?>(null) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    val backdropColor = when (state.themeMode) {
        ReaderThemeMode.LIGHT -> Color(0xFFE7E2D8)
        ReaderThemeMode.SEPIA -> Color(0xFFE4D8BE)
        ReaderThemeMode.OLED_DARK -> Color.Black
        ReaderThemeMode.SCAN_TINT -> Color(0xFFD5E1D6)
    }

    val colorFilter = remember(state.themeMode, highContrastPreset) {
        ReaderColorMatrices.forTheme(state.themeMode, highContrastPreset)?.let {
            ColorFilter.colorMatrix(it)
        }
    }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = state.currentPage)
    val spreadCount = remember(state.pageCount, state.readingMode) {
        if (state.readingMode == ReadingMode.DOUBLE) ceil(state.pageCount / 2f).toInt().coerceAtLeast(1)
        else state.pageCount.coerceAtLeast(1)
    }
    val pagerState = rememberPagerState(
        initialPage = (if (state.readingMode == ReadingMode.DOUBLE) state.currentPage / 2 else state.currentPage)
            .coerceIn(0, (spreadCount - 1).coerceAtLeast(0)),
        pageCount = { spreadCount },
    )

    // Keep ViewModel currentPage synchronized with scroll/pager
    LaunchedEffect(listState.firstVisibleItemIndex, state.readingMode) {
        if (state.readingMode == ReadingMode.CONTINUOUS && state.pageCount > 0) {
            viewModel.setCurrentPage(listState.firstVisibleItemIndex)
        }
    }
    LaunchedEffect(pagerState.currentPage, state.readingMode) {
        if (state.readingMode != ReadingMode.CONTINUOUS && state.pageCount > 0) {
            val target = if (state.readingMode == ReadingMode.DOUBLE) pagerState.currentPage * 2 else pagerState.currentPage
            viewModel.setCurrentPage(target)
        }
    }

    fun jumpToPage(pageIndex: Int) {
        val clamped = pageIndex.coerceIn(0, (state.pageCount - 1).coerceAtLeast(0))
        viewModel.setCurrentPage(clamped)
        scope.launch {
            when (state.readingMode) {
                ReadingMode.CONTINUOUS -> listState.animateScrollToItem(clamped)
                ReadingMode.SINGLE -> pagerState.animateScrollToPage(clamped)
                ReadingMode.DOUBLE -> pagerState.animateScrollToPage(clamped / 2)
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = backdropColor,
        topBar = {
            AnimatedVisibility(visible = state.showChrome, enter = fadeIn(), exit = fadeOut()) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    ),
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("reader_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = state.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (state.pageCount > 0) {
                                Text(
                                    text = "Page ${state.currentPage + 1} of ${state.pageCount}" +
                                        if (state.isRtl) " • RTL" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { viewModel.toggleBookmark() },
                            modifier = Modifier.testTag("reader_bookmark_button"),
                        ) {
                            Icon(
                                imageVector = if (state.isCurrentPageBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Toggle bookmark",
                                tint = if (state.isCurrentPageBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(
                            onClick = { showSearchSheet = true },
                            modifier = Modifier.testTag("reader_search_button"),
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search")
                        }
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("reader_more_button"),
                            ) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "More actions")
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (state.isStarred) "Unstar Issue" else "Star / Pin Offline") },
                                    leadingIcon = {
                                        Icon(
                                            if (state.isStarred) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.toggleStar()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Table of Contents & Bookmarks") },
                                    leadingIcon = { Icon(Icons.Outlined.MenuBook, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showOutlineSheet = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Form Fields (AcroForm)") },
                                    leadingIcon = { Icon(Icons.Outlined.DynamicForm, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showFormSheet = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Select / Copy Page Text") },
                                    leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showTextSheet = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Share PDF") },
                                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        DocumentActions.sharePdf(context, state.uriOrPath, state.title)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Print PDF") },
                                    leadingIcon = { Icon(Icons.Outlined.Print, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        DocumentActions.printPdf(context, state.uriOrPath, state.title)
                                    },
                                )
                            }
                        }
                    },
                )
            }
        },
        bottomBar = {
            Column(modifier = Modifier.navigationBarsPadding()) {
                AnimatedVisibility(visible = showAnnotToolbar) {
                    AnnotationToolbar(
                        activeTool = state.activeTool,
                        activeColorArgb = state.activeColorArgb,
                        onSelectTool = viewModel::setActiveTool,
                        onSelectColor = viewModel::setActiveColor,
                        onClearPage = { viewModel.clearPageAnnotations(state.currentPage) },
                    )
                }
                AnimatedVisibility(visible = state.showThumbnails && state.pageCount > 0) {
                    ThumbnailStrip(
                        pageCount = state.pageCount,
                        currentPage = state.currentPage,
                        isRtl = state.isRtl,
                        viewModel = viewModel,
                        onSelectPage = ::jumpToPage,
                    )
                }
                AnimatedVisibility(visible = state.showChrome && state.pageCount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        tonalElevation = 6.dp,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                IconButton(
                                    onClick = { jumpToPage(state.currentPage - 1) },
                                    enabled = state.currentPage > 0,
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowLeft, contentDescription = "Previous page")
                                }
                                Slider(
                                    value = state.currentPage.toFloat(),
                                    onValueChange = { jumpToPage(it.toInt()) },
                                    valueRange = 0f..(state.pageCount - 1).coerceAtLeast(1).toFloat(),
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { jumpToPage(state.currentPage + 1) },
                                    enabled = state.currentPage < state.pageCount - 1,
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowRight, contentDescription = "Next page")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = { viewModel.toggleThumbnails() },
                                    modifier = Modifier.testTag("reader_thumbnails_button"),
                                ) {
                                    Icon(Icons.Outlined.GridView, contentDescription = "Page thumbnails")
                                }
                                IconButton(
                                    onClick = { showOutlineSheet = true },
                                    modifier = Modifier.testTag("reader_outline_button"),
                                ) {
                                    Icon(Icons.Outlined.MenuBook, contentDescription = "Outline")
                                }
                                IconButton(
                                    onClick = {
                                        showAnnotToolbar = !showAnnotToolbar
                                        if (!showAnnotToolbar) viewModel.setActiveTool(AnnotationTool.NONE)
                                    },
                                    modifier = Modifier.testTag("reader_annotate_button"),
                                ) {
                                    Icon(
                                        Icons.Outlined.Draw,
                                        contentDescription = "Annotations",
                                        tint = if (showAnnotToolbar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                IconButton(
                                    onClick = { showSettingsSheet = true },
                                    modifier = Modifier.testTag("reader_settings_button"),
                                ) {
                                    Icon(Icons.Outlined.Tune, contentDescription = "Mode & Theme")
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .pointerInput(state.activeTool) {
                    if (state.activeTool == AnnotationTool.NONE) {
                        detectTapGestures(
                            onTap = { viewModel.toggleChrome() },
                            onDoubleTap = {
                                if (scale > 1.25f) {
                                    scale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                } else {
                                    scale = 2.25f
                                }
                                viewModel.setZoomLevel(scale)
                            },
                        )
                    }
                }
                .pointerInput(state.activeTool) {
                    if (state.activeTool == AnnotationTool.NONE) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = nextScale
                            if (nextScale > 1.02f) {
                                val maxOffset = (nextScale - 1f) * 600f
                                offsetX = (offsetX + pan.x).coerceIn(-maxOffset, maxOffset)
                                offsetY = (offsetY + pan.y).coerceIn(-maxOffset, maxOffset)
                            } else {
                                offsetX = 0f
                                offsetY = 0f
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            when {
                state.isLoading -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator()
                        Text("Opening native PDF renderer…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                state.passwordRequired -> {
                    PasswordUnlockDialog(
                        errorMessage = state.errorMessage,
                        onUnlock = { viewModel.loadDocument(it) },
                        onDismiss = onBack,
                    )
                }
                state.errorMessage != null && state.pageCount == 0 -> {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Could not open PDF", style = MaterialTheme.typography.headlineMedium)
                        Text(state.errorMessage ?: "", style = MaterialTheme.typography.bodySmall)
                    }
                }
                else -> {
                    val zoomModifier = Modifier.graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offsetX,
                        translationY = offsetY,
                    )
                    val layoutDir = if (state.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                        when (state.readingMode) {
                            ReadingMode.CONTINUOUS -> {
                                LazyColumn(
                                    state = listState,
                                    modifier = zoomModifier.fillMaxSize(),
                                    contentPadding = PaddingValues(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(state.pageCount, key = { it }) { pageIdx ->
                                        PdfTilePageSurface(
                                            pageIndex = pageIdx,
                                            viewModel = viewModel,
                                            zoomScale = scale,
                                            colorFilter = colorFilter,
                                            annotations = state.annotations.filter { it.pageNumber == pageIdx },
                                            activeTool = state.activeTool,
                                            activeColorArgb = state.activeColorArgb,
                                            onAddStroke = { kind, json ->
                                                viewModel.addAnnotation(pageIdx, kind, state.activeColorArgb, json)
                                            },
                                            onRequestNote = { normPos ->
                                                pendingNoteCoords = pageIdx to normPos
                                            },
                                        )
                                    }
                                }
                            }
                            ReadingMode.SINGLE -> {
                                HorizontalPager(
                                    state = pagerState,
                                    modifier = zoomModifier.fillMaxSize(),
                                    contentPadding = PaddingValues(12.dp),
                                    pageSpacing = 12.dp,
                                ) { pageIdx ->
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        PdfTilePageSurface(
                                            pageIndex = pageIdx,
                                            viewModel = viewModel,
                                            zoomScale = scale,
                                            fitViewport = true,
                                            colorFilter = colorFilter,
                                            annotations = state.annotations.filter { it.pageNumber == pageIdx },
                                            activeTool = state.activeTool,
                                            activeColorArgb = state.activeColorArgb,
                                            onAddStroke = { kind, json ->
                                                viewModel.addAnnotation(pageIdx, kind, state.activeColorArgb, json)
                                            },
                                            onRequestNote = { normPos ->
                                                pendingNoteCoords = pageIdx to normPos
                                            },
                                        )
                                    }
                                }
                            }
                            ReadingMode.DOUBLE -> {
                                HorizontalPager(
                                    state = pagerState,
                                    modifier = zoomModifier.fillMaxSize(),
                                    contentPadding = PaddingValues(8.dp),
                                    pageSpacing = 8.dp,
                                ) { spreadIdx ->
                                    val firstIdx = spreadIdx * 2
                                    val secondIdx = firstIdx + 1
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                            PdfTilePageSurface(
                                                pageIndex = firstIdx,
                                                viewModel = viewModel,
                                                zoomScale = scale,
                                                fitViewport = true,
                                                colorFilter = colorFilter,
                                                annotations = state.annotations.filter { it.pageNumber == firstIdx },
                                                activeTool = state.activeTool,
                                                activeColorArgb = state.activeColorArgb,
                                                onAddStroke = { kind, json ->
                                                    viewModel.addAnnotation(firstIdx, kind, state.activeColorArgb, json)
                                                },
                                                onRequestNote = { normPos ->
                                                    pendingNoteCoords = firstIdx to normPos
                                                },
                                            )
                                        }
                                        if (secondIdx < state.pageCount) {
                                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                                PdfTilePageSurface(
                                                    pageIndex = secondIdx,
                                                    viewModel = viewModel,
                                                    zoomScale = scale,
                                                    fitViewport = true,
                                                    colorFilter = colorFilter,
                                                    annotations = state.annotations.filter { it.pageNumber == secondIdx },
                                                    activeTool = state.activeTool,
                                                    activeColorArgb = state.activeColorArgb,
                                                    onAddStroke = { kind, json ->
                                                        viewModel.addAnnotation(secondIdx, kind, state.activeColorArgb, json)
                                                    },
                                                    onRequestNote = { normPos ->
                                                        pendingNoteCoords = secondIdx to normPos
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Floating zoom pill indicator when zoomed in
                    val showZoomPill by remember { derivedStateOf { scale > 1.05f } }
                    if (showZoomPill) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .clickable {
                                    scale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                },
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.85f),
                        ) {
                            Text(
                                text = "${"%.1f".format(scale)}×  •  Tap to reset",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.inverseOnSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        ReaderSettingsSheet(
            state = state,
            onDismiss = { showSettingsSheet = false },
            onSelectMode = viewModel::setReadingMode,
            onToggleRtl = viewModel::toggleRtl,
            onSelectTheme = viewModel::setThemeMode,
        )
    }
    if (showOutlineSheet) {
        OutlineAndBookmarksSheet(
            state = state,
            onDismiss = { showOutlineSheet = false },
            onJumpToPage = ::jumpToPage,
        )
    }
    if (showSearchSheet) {
        SearchSheet(
            state = state,
            onQueryChange = viewModel::updateSearchQuery,
            onJumpToPage = ::jumpToPage,
            onDismiss = { showSearchSheet = false },
        )
    }
    if (showFormSheet) {
        AcroFormSheet(
            fields = state.formFields,
            values = state.formValues,
            onSaveValue = viewModel::saveFormValue,
            onDismiss = { showFormSheet = false },
        )
    }
    if (showTextSheet) {
        SelectableTextSheet(
            text = state.selectedPageText,
            pageNumber = state.currentPage + 1,
            onCopy = { DocumentActions.copyToClipboard(context, state.title, state.selectedPageText) },
            onShare = { DocumentActions.shareText(context, state.selectedPageText, state.title) },
            onDismiss = { showTextSheet = false },
        )
    }
    pendingNoteCoords?.let { (pageIdx, normPos) ->
        StickyNoteDialog(
            onConfirm = { noteText ->
                viewModel.addAnnotation(
                    pageIndex = pageIdx,
                    kind = AnnotationTool.NOTE,
                    colorArgb = state.activeColorArgb,
                    pointsJson = "${normPos.x},${normPos.y}",
                    noteText = noteText,
                )
                pendingNoteCoords = null
            },
            onDismiss = { pendingNoteCoords = null },
        )
    }
}

@Composable
private fun PdfTilePageSurface(
    pageIndex: Int,
    viewModel: ReaderViewModel,
    zoomScale: Float,
    colorFilter: ColorFilter?,
    annotations: List<AnnotationEntity>,
    activeTool: AnnotationTool,
    activeColorArgb: Long,
    onAddStroke: (AnnotationTool, String) -> Unit,
    onRequestNote: (Offset) -> Unit,
    fitViewport: Boolean = false,
) {
    val dim = remember(pageIndex) { viewModel.getPageDimension(pageIndex) }
    val aspect = (dim.widthPx.toFloat() / dim.heightPx.coerceAtLeast(1).toFloat()).coerceIn(0.35f, 3.0f)
    var baseBitmap by remember(pageIndex) { mutableStateOf<Bitmap?>(null) }
    var hiResBitmap by remember(pageIndex, zoomScale > 1.5f) { mutableStateOf<Bitmap?>(null) }
    val livePoints = remember { mutableStateListOf<Offset>() }

    LaunchedEffect(pageIndex) {
        baseBitmap = viewModel.renderPage(pageIndex, targetWidthPx = 960, highQuality = false)
    }
    LaunchedEffect(pageIndex, zoomScale > 1.5f) {
        if (zoomScale > 1.5f) {
            hiResBitmap = viewModel.renderTile(
                pageIndex = pageIndex,
                tileWidthPx = 1280,
                tileHeightPx = (1280 / aspect).toInt().coerceIn(256, 1280),
                normLeft = 0f,
                normTop = 0f,
                normRight = 1f,
                normBottom = 1f,
            )
        }
    }

    val renderContent: @Composable (Modifier) -> Unit = { surfaceModifier ->
        Surface(
            modifier = surfaceModifier,
            shape = RoundedCornerShape(6.dp),
            color = Color.White,
            shadowElevation = 4.dp,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val activeBmp = hiResBitmap ?: baseBitmap
                if (activeBmp != null && !activeBmp.isRecycled) {
                    Image(
                        bitmap = activeBmp.asImageBitmap(),
                        contentDescription = "PDF page ${pageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        colorFilter = colorFilter,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                }
            }

            // Persistent annotation + live ink overlay
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(activeTool, pageIndex) {
                        if (activeTool == AnnotationTool.NOTE) {
                            detectTapGestures { pos ->
                                val nx = (pos.x / size.width).coerceIn(0f, 1f)
                                val ny = (pos.y / size.height).coerceIn(0f, 1f)
                                onRequestNote(Offset(nx, ny))
                            }
                        } else if (activeTool != AnnotationTool.NONE) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    livePoints.clear()
                                    livePoints.add(Offset(start.x / size.width, start.y / size.height))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    livePoints.add(
                                        Offset(
                                            (change.position.x / size.width).coerceIn(0f, 1f),
                                            (change.position.y / size.height).coerceIn(0f, 1f),
                                        ),
                                    )
                                },
                                onDragEnd = {
                                    if (livePoints.size >= 2) {
                                        val encoded = livePoints.joinToString(";") { "${it.x},${it.y}" }
                                        onAddStroke(activeTool, encoded)
                                    }
                                    livePoints.clear()
                                },
                            )
                        }
                    },
            ) {
                annotations.forEach { annot ->
                    val col = Color(annot.colorArgb.toInt())
                    val pts = parsePoints(annot.pointsJson)
                    when (annot.kind) {
                        AnnotationTool.INK.name -> {
                            if (pts.size >= 2) {
                                val path = Path().apply {
                                    moveTo(pts.first().x * size.width, pts.first().y * size.height)
                                    pts.drop(1).forEach { p -> lineTo(p.x * size.width, p.y * size.height) }
                                }
                                drawPath(
                                    path = path,
                                    color = col,
                                    style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                )
                            }
                        }
                        AnnotationTool.HIGHLIGHT.name -> {
                            if (pts.size >= 2) {
                                val first = pts.first()
                                val last = pts.last()
                                val left = minOf(first.x, last.x) * size.width
                                val right = maxOf(first.x, last.x) * size.width
                                val centerY = ((first.y + last.y) * 0.5f) * size.height
                                drawRect(
                                    color = col.copy(alpha = 0.35f),
                                    topLeft = Offset(left, centerY - 14f),
                                    size = Size((right - left).coerceAtLeast(18f), 28f),
                                )
                            }
                        }
                        AnnotationTool.UNDERLINE.name -> {
                            if (pts.size >= 2) {
                                val y = pts.last().y * size.height
                                drawLine(
                                    color = col.copy(alpha = 0.95f),
                                    start = Offset(minOf(pts.first().x, pts.last().x) * size.width, y),
                                    end = Offset(maxOf(pts.first().x, pts.last().x) * size.width, y),
                                    strokeWidth = 4f,
                                )
                            }
                        }
                        AnnotationTool.STRIKE.name -> {
                            if (pts.size >= 2) {
                                val y = ((pts.first().y + pts.last().y) * 0.5f) * size.height
                                drawLine(
                                    color = col.copy(alpha = 0.95f),
                                    start = Offset(minOf(pts.first().x, pts.last().x) * size.width, y),
                                    end = Offset(maxOf(pts.first().x, pts.last().x) * size.width, y),
                                    strokeWidth = 4f,
                                )
                            }
                        }
                        AnnotationTool.NOTE.name -> {
                            val pt = pts.firstOrNull() ?: return@forEach
                            drawCircle(
                                color = Color(0xFFB5651D),
                                radius = 14f,
                                center = Offset(pt.x * size.width, pt.y * size.height),
                            )
                        }
                    }
                }

                // Live gesture preview
                if (livePoints.size >= 2 && activeTool != AnnotationTool.NONE) {
                    val col = Color(activeColorArgb.toInt())
                    val path = Path().apply {
                        moveTo(livePoints.first().x * size.width, livePoints.first().y * size.height)
                        livePoints.drop(1).forEach { p -> lineTo(p.x * size.width, p.y * size.height) }
                    }
                    drawPath(
                        path = path,
                        color = col.copy(alpha = if (activeTool == AnnotationTool.HIGHLIGHT) 0.4f else 0.9f),
                        style = Stroke(
                            width = if (activeTool == AnnotationTool.HIGHLIGHT) 22f else 6f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
            }

            // Sticky note badge pills
            annotations.filter { it.kind == AnnotationTool.NOTE.name && it.noteText.isNotBlank() }.forEachIndexed { idx, note ->
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = (8 + idx * 34).dp, end = 8.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.StickyNote2, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.tertiary)
                        Text(
                            text = note.noteText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
    }

    if (fitViewport) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            val maxW = maxWidth
            val maxH = maxHeight
            val computedModifier = if (maxH > 0.dp && maxW / maxH > aspect) {
                Modifier
                    .width(maxH * aspect)
                    .height(maxH)
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect)
            }
            renderContent(computedModifier)
        }
    } else {
        renderContent(
            Modifier
                .fillMaxWidth()
                .aspectRatio(aspect),
        )
    }
}

@Composable
private fun ThumbnailStrip(
    pageCount: Int,
    currentPage: Int,
    isRtl: Boolean,
    viewModel: ReaderViewModel,
    onSelectPage: (Int) -> Unit,
) {
    val indices = remember(pageCount, isRtl) {
        if (isRtl) (pageCount - 1 downTo 0).toList() else (0 until pageCount).toList()
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(indices.size, key = { indices[it] }) { i ->
                val pageIdx = indices[i]
                var thumb by remember(pageIdx) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(pageIdx) {
                    thumb = viewModel.renderThumbnail(pageIdx)
                }
                val selected = pageIdx == currentPage
                Surface(
                    modifier = Modifier
                        .size(width = 58.dp, height = 78.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onSelectPage(pageIdx) },
                    shape = RoundedCornerShape(6.dp),
                    color = Color.White,
                    border = BorderStroke(
                        if (selected) 2.5.dp else 1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Box(contentAlignment = Alignment.BottomCenter) {
                        thumb?.takeIf { !it.isRecycled }?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Thumbnail page ${pageIdx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                        ) {
                            Text(
                                text = "${pageIdx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun parsePoints(encoded: String): List<Offset> {
    if (encoded.isBlank()) return emptyList()
    return encoded.split(";").mapNotNull { pair ->
        val parts = pair.split(",")
        if (parts.size != 2) return@mapNotNull null
        val x = parts[0].toFloatOrNull() ?: return@mapNotNull null
        val y = parts[1].toFloatOrNull() ?: return@mapNotNull null
        Offset(x, y)
    }
}
