package com.example.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.database.entity.DocumentStateEntity
import com.example.core.i18n.LocalAppStrings
import com.example.core.util.DocumentActions
import com.example.feature.epaper.model.EditionStatus
import com.example.feature.epaper.model.EpaperEdition
import com.example.feature.epaper.ui.EpaperStatusBadge
import com.example.feature.epaper.util.EpaperDateHelper

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onOpenTodayPaper: (EpaperEdition) -> Unit,
    onOpenBrowser: (String) -> Unit,
    onNavigateToEpaper: () -> Unit,
    onNavigateToLibrary: () -> Unit,
    onOpenPdfPicker: () -> Unit,
    onOpenDocument: (String) -> Unit,
    onToggleStar: (DocumentStateEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val todayEdition = uiState.todayEdition ?: EpaperEdition(
        editionDate = uiState.todayKey,
        displayDate = EpaperDateHelper.toDisplayDate(uiState.todayKey),
        editionUrl = EpaperDateHelper.buildEditionUrlFromCanonical(uiState.todayKey),
        status = EditionStatus.PENDING,
        sourceKind = null,
        localPdfPath = null,
        pageCount = 0,
        bytesTotal = 0L,
        etag = null,
        lastModified = null,
        attempts = 0,
        lastError = null,
        nextRetryAt = null,
        fetchedAt = null,
        lastOpenedAt = null,
    )
    val recentDocs = uiState.documents.take(4)
    val s = LocalAppStrings.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 640.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Minimal Masthead
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    Text(
                        text = s.appName,
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = EpaperDateHelper.toReadableDate(uiState.todayKey),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Surface(
                    modifier = Modifier.size(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_akhbar_logo_white),
                        contentDescription = s.appName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(2.dp),
                    )
                }
            }
        }

        // Single Focused Hero Card — Today's Paper
        item {
            MinimalTodayPaperCard(
                edition = todayEdition,
                onPrimaryAction = { onOpenTodayPaper(todayEdition) },
                onOpenBrowser = { onOpenBrowser(todayEdition.editionUrl) },
                onBrowseDates = onNavigateToEpaper,
            )
        }

        // Single Primary File Action
        item {
            OutlinedButton(
                onClick = onOpenPdfPicker,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("home_open_pdf_button"),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = s.openPdfFromDevice,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        // Clean Recent Section
        if (recentDocs.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = s.recent,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (uiState.documents.size > recentDocs.size) {
                        TextButton(onClick = onNavigateToLibrary) {
                            Text(s.seeAll)
                        }
                    }
                }
            }

            items(recentDocs, key = { it.docId }) { doc ->
                DocumentListCard(
                    doc = doc,
                    onClick = { onOpenDocument(doc.docId) },
                    onToggleStar = { onToggleStar(doc) },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun MinimalTodayPaperCard(
    edition: EpaperEdition,
    onPrimaryAction: () -> Unit,
    onOpenBrowser: () -> Unit,
    onBrowseDates: () -> Unit,
) {
    val isReady = edition.status == EditionStatus.READY_PDF || edition.status == EditionStatus.READY_PAGES
    val isNotPublished = edition.status == EditionStatus.NOT_PUBLISHED
    val s = LocalAppStrings.current
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_quetta_morning_1798319301152)
    } else null

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("todays_paper_hero_card"),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clickable(onClick = onPrimaryAction),
            ) {
                AsyncImage(
                    model = R.drawable.img_quetta_morning_1798319301152,
                    contentDescription = stringResource(R.string.cd_quetta_morning_banner),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Black.copy(alpha = 0.12f),
                                    Color.Black.copy(alpha = 0.78f),
                                ),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp),
                ) {
                    EpaperStatusBadge(status = edition.status)
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = s.todaysPaper,
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White,
                    )
                    Text(
                        text = s.dailyJangQuetta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.90f),
                    )
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (isNotPublished) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Outlined.EventBusy,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = edition.lastError ?: s.defaultNotPublishedHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = if (isNotPublished) onBrowseDates else onPrimaryAction,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("todays_paper_primary_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    ) {
                        Icon(
                            imageVector = when {
                                isReady -> Icons.AutoMirrored.Rounded.ArrowForward
                                isNotPublished -> Icons.Outlined.Newspaper
                                else -> Icons.Rounded.Download
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                isReady -> s.readPaper
                                isNotPublished -> s.otherDates
                                edition.status == EditionStatus.FETCHING -> s.loading
                                edition.status == EditionStatus.FAILED_PERMANENT ||
                                    edition.status == EditionStatus.FAILED_TRANSIENT -> s.tryAgain
                                else -> s.getPaper
                            },
                            maxLines = 1,
                        )
                    }
                    IconButton(
                        onClick = onOpenBrowser,
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("todays_paper_browser_button"),
                    ) {
                        Icon(
                            Icons.Outlined.Language,
                            contentDescription = s.cdOpenBrowser,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DocumentListCard(
    doc: DocumentStateEntity,
    onClick: () -> Unit,
    onToggleStar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val progress = if (doc.pageCount > 0) ((doc.lastPage + 1).toFloat() / doc.pageCount).coerceIn(0f, 1f) else 0f
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("doc_card_${doc.docId}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                modifier = Modifier.size(width = 44.dp, height = 56.dp),
                shape = RoundedCornerShape(8.dp),
                color = if (doc.sourceType == "EPAPER") {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (doc.sourceType == "EPAPER") Icons.Outlined.Newspaper else Icons.Outlined.Description,
                        contentDescription = null,
                        tint = if (doc.sourceType == "EPAPER") {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = s.pageOfFormat(doc.lastPage + 1, doc.pageCount) +
                        if (doc.bytesSize > 0L) " • ${DocumentActions.formatBytes(doc.bytesSize)}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            }

            IconButton(
                onClick = onToggleStar,
                modifier = Modifier.testTag("star_doc_${doc.docId}"),
            ) {
                Icon(
                    imageVector = if (doc.isStarred) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                    contentDescription = if (doc.isStarred) s.unstarDocument else s.starDocument,
                    tint = if (doc.isStarred) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
