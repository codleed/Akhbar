package com.example.feature.epaper.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.core.util.DocumentActions
import com.example.feature.epaper.model.EditionStatus
import com.example.feature.epaper.model.EpaperEdition
import com.example.feature.epaper.util.EpaperDateHelper
import com.example.feature.home.HomeUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpaperScreen(
    uiState: HomeUiState,
    onSelectDate: (String) -> Unit,
    onFetchOrOpen: (EpaperEdition) -> Unit,
    onForceRetry: (String) -> Unit,
    onCheckPreviousDay: (String) -> Unit,
    onOpenBrowser: (String) -> Unit,
    onToggleAutoPrefetch: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    val s = LocalAppStrings.current

    val dateKeys = remember(uiState.todayKey, uiState.selectedDateKey) {
        val recent = EpaperDateHelper.recentCanonicalDates(count = 14)
        if (uiState.selectedDateKey in recent) recent else listOf(uiState.selectedDateKey) + recent
    }
    val editionMap = remember(uiState.recentEditions) {
        uiState.recentEditions.associateBy { it.editionDate }
    }
    val selectedEdition = editionMap[uiState.selectedDateKey] ?: EpaperEdition(
        editionDate = uiState.selectedDateKey,
        displayDate = EpaperDateHelper.toDisplayDate(uiState.selectedDateKey),
        editionUrl = EpaperDateHelper.buildEditionUrlFromCanonical(uiState.selectedDateKey),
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
    val isReady = selectedEdition.status == EditionStatus.READY_PDF ||
        selectedEdition.status == EditionStatus.READY_PAGES
    val isNotPublished = selectedEdition.status == EditionStatus.NOT_PUBLISHED

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 640.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    Text(
                        text = s.dailyJang,
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = s.quettaPickAnyDate,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("epaper_pick_date_button"),
                ) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.date, maxLines = 1)
                }
            }
        }

        // Quick Date Switcher Strip
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                items(dateKeys, key = { it }) { dateKey ->
                    val ed = editionMap[dateKey]
                    DateSwitcherChip(
                        canonicalDate = dateKey,
                        isToday = dateKey == uiState.todayKey,
                        isSelected = dateKey == uiState.selectedDateKey,
                        status = ed?.status ?: EditionStatus.PENDING,
                        onClick = { onSelectDate(dateKey) },
                    )
                }
            }
        }

        // Selected Edition Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("epaper_selected_card"),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = EpaperDateHelper.toReadableDate(selectedEdition.editionDate),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = selectedEdition.displayDate +
                                    if (selectedEdition.pageCount > 0) " • ${s.pagesCountFormat(selectedEdition.pageCount)}" else "",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        EpaperStatusBadge(status = selectedEdition.status)
                    }

                    // Friendly Holiday / Not Published Notice Card
                    if (isNotPublished) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.EventBusy,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text(
                                        text = s.newspaperNotFound,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                }
                                Text(
                                    text = selectedEdition.lastError
                                        ?: s.defaultMissingDateMessage(selectedEdition.displayDate),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = { onCheckPreviousDay(selectedEdition.editionDate) },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(s.previousDay, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { showDatePicker = true },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(s.pickDate, maxLines = 1)
                                    }
                                }
                            }
                        }
                    } else if (!selectedEdition.lastError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                        ) {
                            Text(
                                text = selectedEdition.lastError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { onFetchOrOpen(selectedEdition) },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("epaper_primary_action"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                imageVector = if (isReady) Icons.Rounded.AutoStories else Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                when {
                                    isReady -> s.readPaper
                                    isNotPublished -> s.checkAgain
                                    else -> s.getPaper
                                },
                                maxLines = 1,
                            )
                        }
                        if (isReady) {
                            OutlinedButton(
                                onClick = { onForceRetry(selectedEdition.editionDate) },
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("epaper_retry_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = s.refetchFullEdition, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { onOpenBrowser(selectedEdition.editionUrl) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("epaper_open_browser_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Outlined.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.openInBrowser, maxLines = 1)
                    }
                }
            }
        }

        // Compact Morning Prefetch Row
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Column {
                            Text(s.autoFetch8Am, style = MaterialTheme.typography.titleMedium)
                            Text(
                                s.cacheHistoryFormat(DocumentActions.formatBytes(uiState.totalCachedBytes), uiState.preferences.retentionDays),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Switch(
                        checked = uiState.preferences.autoPrefetch8AmPkt,
                        onCheckedChange = onToggleAutoPrefetch,
                        modifier = Modifier.testTag("epaper_prefetch_switch"),
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = EpaperDateHelper.toUtcMidnightMillis(uiState.selectedDateKey),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = EpaperDateHelper.canonicalKeyFromUtcMillis(millis)
                            onSelectDate(picked)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text(s.select)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(s.cancel) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun DateSwitcherChip(
    canonicalDate: String,
    isToday: Boolean,
    isSelected: Boolean,
    status: EditionStatus,
    onClick: () -> Unit,
) {
    val bg = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow
    val fg = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(
        modifier = Modifier
            .width(62.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("date_chip_$canonicalDate"),
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = if (isToday) LocalAppStrings.current.todayShort else EpaperDateHelper.toShortDayLabel(canonicalDate).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = if (isSelected) 0.9f else 0.7f),
                maxLines = 1,
            )
            Text(
                text = EpaperDateHelper.toDayNumber(canonicalDate),
                style = MaterialTheme.typography.headlineMedium,
                color = fg,
            )
            Text(
                text = EpaperDateHelper.toMonthLabel(canonicalDate),
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.8f),
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(
                        color = if (isSelected) fg else statusDotColor(status),
                        shape = CircleShape,
                    ),
            )
        }
    }
}
