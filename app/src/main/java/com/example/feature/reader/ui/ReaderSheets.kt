package com.example.feature.reader.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.core.util.DocumentActions
import com.example.feature.reader.ReaderUiState
import com.example.feature.reader.model.AcroFormField
import com.example.feature.reader.model.AnnotationTool
import com.example.feature.reader.model.ReaderThemeMode
import com.example.feature.reader.model.ReadingMode
import com.example.ui.theme.HighlightAmber
import com.example.ui.theme.HighlightCoral
import com.example.ui.theme.HighlightMint
import com.example.ui.theme.HighlightSky
import com.example.ui.theme.InkBlue
import com.example.ui.theme.InkForest
import com.example.ui.theme.InkRed
import com.example.ui.theme.ReaderPaperLight
import com.example.ui.theme.ReaderPaperOled
import com.example.ui.theme.ReaderPaperScanTint
import com.example.ui.theme.ReaderPaperSepia

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderSettingsSheet(
    state: ReaderUiState,
    onDismiss: () -> Unit,
    onSelectMode: (ReadingMode) -> Unit,
    onToggleRtl: () -> Unit,
    onSelectTheme: (ReaderThemeMode) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Reading Mode & Theme", style = MaterialTheme.typography.headlineMedium)

            Text("Page Layout", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReadingMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.readingMode == mode,
                        onClick = { onSelectMode(mode) },
                        label = { Text(mode.label, maxLines = 1) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mode_${mode.name.lowercase()}"),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Right-to-Left (RTL) Order", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Ideal for Urdu & Arabic newspapers like Daily Jang",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.isRtl,
                    onCheckedChange = { onToggleRtl() },
                    modifier = Modifier.testTag("reader_rtl_switch"),
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text("Paper Theme", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReaderThemeMode.entries.forEach { mode ->
                    val swatch = when (mode) {
                        ReaderThemeMode.LIGHT -> ReaderPaperLight
                        ReaderThemeMode.SEPIA -> ReaderPaperSepia
                        ReaderThemeMode.OLED_DARK -> ReaderPaperOled
                        ReaderThemeMode.SCAN_TINT -> ReaderPaperScanTint
                    }
                    val selected = state.themeMode == mode
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectTheme(mode) }
                            .testTag("theme_${mode.name.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            if (selected) 2.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .background(swatch, CircleShape)
                                    .padding(1.dp),
                            )
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            state.telemetry?.let { t ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = "${t.backendName} • LRU Cache ${DocumentActions.formatBytes(t.cacheUsedBytes)} / ${DocumentActions.formatBytes(t.cacheMaxBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutlineAndBookmarksSheet(
    state: ReaderUiState,
    onDismiss: () -> Unit,
    onJumpToPage: (Int) -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Contents (${state.tocEntries.size})") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Bookmarks (${state.bookmarks.size})") })
            }
            Spacer(modifier = Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (tab == 0) {
                    items(state.tocEntries) { entry ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onJumpToPage(entry.pageIndex)
                                    onDismiss()
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = if (entry.pageIndex == state.currentPage) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(entry.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text("p.${entry.pageIndex + 1}", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                } else {
                    if (state.bookmarks.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Outlined.BookmarkBorder, contentDescription = null, modifier = Modifier.size(32.dp))
                                Text("No bookmarks yet", style = MaterialTheme.typography.titleMedium)
                                Text("Tap the bookmark icon in the toolbar to save any page.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    } else {
                        items(state.bookmarks, key = { it.id }) { bm ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onJumpToPage(bm.pageNumber)
                                        onDismiss()
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(bm.label, style = MaterialTheme.typography.bodyMedium)
                                    Text("Page ${bm.pageNumber + 1}", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchSheet(
    state: ReaderUiState,
    onQueryChange: (String) -> Unit,
    onJumpToPage: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Search Document", style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onQueryChange,
                placeholder = { Text("Search keywords (e.g., Quetta, LRU, PDFium)") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reader_search_input"),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.searchQuery.length >= 2 && state.searchMatches.isEmpty()) {
                    item {
                        Text(
                            "No indexed matches found for \"${state.searchQuery}\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                } else {
                    items(state.searchMatches) { hit ->
                        val highlighted = buildAnnotatedString {
                            val lower = hit.snippet.lowercase()
                            val q = hit.query.lowercase()
                            val idx = lower.indexOf(q)
                            if (idx >= 0) {
                                append(hit.snippet.substring(0, idx))
                                withStyle(
                                    SpanStyle(
                                        background = Color(0x88F5C542),
                                        fontWeight = FontWeight.Bold,
                                    ),
                                ) {
                                    append(hit.snippet.substring(idx, idx + hit.query.length))
                                }
                                append(hit.snippet.substring(idx + hit.query.length))
                            } else {
                                append(hit.snippet)
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onJumpToPage(hit.pageIndex)
                                    onDismiss()
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    "Page ${hit.pageIndex + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(highlighted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AcroFormSheet(
    fields: List<AcroFormField>,
    values: Map<String, String>,
    onSaveValue: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Interactive Form Fields (AcroForm)", style = MaterialTheme.typography.headlineMedium)
            if (fields.isEmpty()) {
                Text(
                    "No interactive AcroForm fields detected in this document.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                fields.forEach { field ->
                    val current = values[field.key].orEmpty()
                    when (field.kind) {
                        AcroFormField.FieldKind.TEXT -> {
                            OutlinedTextField(
                                value = current,
                                onValueChange = { onSaveValue(field.key, it) },
                                label = { Text(field.label) },
                                placeholder = { Text(field.placeholder) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("form_${field.key}"),
                            )
                        }
                        AcroFormField.FieldKind.CHECKBOX -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(field.label, style = MaterialTheme.typography.bodyMedium)
                                Checkbox(
                                    checked = current == "true",
                                    onCheckedChange = { onSaveValue(field.key, it.toString()) },
                                )
                            }
                        }
                        AcroFormField.FieldKind.CHOICE -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(field.label, style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    field.options.forEach { opt ->
                                        FilterChip(
                                            selected = current == opt,
                                            onClick = { onSaveValue(field.key, opt) },
                                            label = { Text(opt, maxLines = 1) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Done — Saved Locally")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectableTextSheet(
    text: String,
    pageNumber: Int,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Selectable Text • Page $pageNumber", style = MaterialTheme.typography.headlineMedium)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                SelectionContainer {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onCopy, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy")
                }
                OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }
    }
}

@Composable
fun StickyNoteDialog(
    initialText: String = "",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var note by remember { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Sticky Note") },
        text = {
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = { Text("Write a note pinned to this page…") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { if (note.isNotBlank()) onConfirm(note.trim()) },
                enabled = note.isNotBlank(),
            ) {
                Text("Pin Note")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun PasswordUnlockDialog(
    errorMessage: String?,
    onUnlock: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var pwd by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Unlock Protected PDF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(errorMessage ?: "Enter the password to open this encrypted PDF.")
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { pwd = it },
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text("PDF Password") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onUnlock(pwd) }, enabled = pwd.isNotEmpty()) {
                Text("Unlock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
fun AnnotationToolbar(
    activeTool: AnnotationTool,
    activeColorArgb: Long,
    onSelectTool: (AnnotationTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onClearPage: () -> Unit,
) {
    val swatches = listOf(
        HighlightAmber to 0x80F5C542L,
        HighlightCoral to 0x75E57373L,
        HighlightMint to 0x7566BB6AL,
        HighlightSky to 0x754FC3F7L,
        InkRed to 0xFFB71C1CL,
        InkBlue to 0xFF0D47A1L,
        InkForest to 0xFF1B5E20L,
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnnotationTool.entries.forEach { tool ->
                    FilterChip(
                        selected = activeTool == tool,
                        onClick = { onSelectTool(tool) },
                        label = { Text(tool.label, maxLines = 1) },
                        modifier = Modifier.testTag("annot_tool_${tool.name.lowercase()}"),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    swatches.forEach { (color, argb) ->
                        val selected = activeColorArgb == argb
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(color.copy(alpha = 1f), CircleShape)
                                .clickable { onSelectColor(argb) }
                                .padding(if (selected) 3.dp else 0.dp),
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .background(Color.Transparent, CircleShape)
                                        .padding(2.dp),
                                )
                            }
                        }
                    }
                }
                IconButton(onClick = onClearPage) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "Clear annotations on this page",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
