package com.example.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.database.entity.DocumentStateEntity
import com.example.core.i18n.AppStrings
import com.example.core.i18n.LocalAppStrings

private enum class LibraryFilter(val labelOf: (AppStrings) -> String) {
    ALL({ it.filterAll }),
    STARRED({ it.filterStarred }),
    EPAPER({ it.filterEpaper }),
    DEVICE({ it.filterDevice }),
}

@Composable
fun LibraryScreen(
    documents: List<DocumentStateEntity>,
    onOpenDocument: (String) -> Unit,
    onToggleStar: (DocumentStateEntity) -> Unit,
    onOpenPdfPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeFilter by remember { mutableStateOf(LibraryFilter.ALL) }
    val s = LocalAppStrings.current

    val filtered = remember(documents, activeFilter) {
        when (activeFilter) {
            LibraryFilter.ALL -> documents
            LibraryFilter.STARRED -> documents.filter { it.isStarred }
            LibraryFilter.EPAPER -> documents.filter { it.sourceType == "EPAPER" }
            LibraryFilter.DEVICE -> documents.filter { it.sourceType != "EPAPER" }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = s.libraryTitle,
                    style = MaterialTheme.typography.displayMedium,
                )
                Text(
                    text = s.librarySubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LibraryFilter.entries) { filter ->
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = { Text(filter.labelOf(s), maxLines = 1) },
                        modifier = Modifier.testTag("lib_filter_${filter.name.lowercase()}"),
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_empty_library_1798319300170)
                } else null
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp, horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AsyncImage(
                        model = R.drawable.img_empty_library_1798319300170,
                        contentDescription = stringResource(R.string.cd_empty_library_art),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(20.dp)),
                    )
                    Text(
                        text = s.emptyLibraryTitleFormat(activeFilter.labelOf(s)),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = s.emptyLibrarySubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = onOpenPdfPicker) {
                        Text(s.openPdfFromDevice)
                    }
                }
            }
        } else {
            items(filtered, key = { it.docId }) { doc ->
                DocumentListCard(
                    doc = doc,
                    onClick = { onOpenDocument(doc.docId) },
                    onToggleStar = { onToggleStar(doc) },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}
