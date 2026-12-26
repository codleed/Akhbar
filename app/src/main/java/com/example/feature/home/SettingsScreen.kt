package com.example.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.firebase.CloudSyncUiState
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.pdfengine.PdfiumNativeBridge
import com.example.core.util.DocumentActions
import com.example.feature.epaper.model.ReadingPreset
import com.example.feature.reader.model.ReaderThemeMode
import com.example.ui.theme.NotoNastaliqUrduFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: HomeUiState,
    cloudSyncState: CloudSyncUiState,
    userDisplayLabel: String,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectPreset: (ReadingPreset) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onSelectDefaultTheme: (ReaderThemeMode) -> Unit,
    onToggleAutoPrefetch: (Boolean) -> Unit,
    onSelectRetentionDays: (Int) -> Unit,
    onClearCache: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val isUrdu = uiState.preferences.appLanguage == AppLanguage.URDU

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(s.settingsTitle, style = MaterialTheme.typography.displayMedium)
                Text(
                    s.settingsSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Account & Cloud Sync
        item {
            SettingsCard(title = s.accountSyncTitle) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudSync,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.signedInAsFormat(userDisplayLabel),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        val syncText = when (cloudSyncState) {
                            CloudSyncUiState.Loading -> s.syncLoading
                            is CloudSyncUiState.Ready -> s.syncStatsFormat(
                                cloudSyncState.starredCount,
                                cloudSyncState.bookmarkCount,
                            )
                            is CloudSyncUiState.Error -> cloudSyncState.message
                        }
                        Text(
                            text = syncText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (cloudSyncState is CloudSyncUiState.Error) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onSyncNow,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_sync_now_button"),
                    ) {
                        Text(s.syncNowButton, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_sign_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null,
                        )
                        Text(s.signOutButton, maxLines = 1)
                    }
                }
            }
        }

        // Language Selection (English / Urdu Nastaliq)
        item {
            SettingsCard(title = s.languageSectionTitle) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Translate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(s.languageToggleTitle, style = MaterialTheme.typography.titleSmall)
                            Text(
                                s.languageToggleSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = isUrdu,
                        onCheckedChange = { enabled ->
                            onSelectLanguage(if (enabled) AppLanguage.URDU else AppLanguage.ENGLISH)
                        },
                        modifier = Modifier.testTag("settings_urdu_toggle"),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isUrdu,
                        onClick = { onSelectLanguage(AppLanguage.ENGLISH) },
                        label = { Text(s.languageEnglish, maxLines = 1) },
                        modifier = Modifier.testTag("settings_lang_english"),
                    )
                    FilterChip(
                        selected = isUrdu,
                        onClick = { onSelectLanguage(AppLanguage.URDU) },
                        label = {
                            Text(
                                s.languageUrdu,
                                fontFamily = NotoNastaliqUrduFontFamily,
                                maxLines = 1,
                            )
                        },
                        modifier = Modifier.testTag("settings_lang_urdu"),
                    )
                }
            }
        }

        // Reading & Accessibility
        item {
            SettingsCard(title = s.readingComfortTitle) {
                Text(s.accessibilityPreset, style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ReadingPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = uiState.preferences.readingPreset == preset,
                            onClick = { onSelectPreset(preset) },
                            label = { Text(s.presetLabel(preset), maxLines = 1) },
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.oledDarkMode, style = MaterialTheme.typography.titleSmall)
                        Text(
                            s.oledDarkModeSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = uiState.preferences.darkMode,
                        onCheckedChange = onToggleDarkMode,
                        modifier = Modifier.testTag("settings_dark_mode_switch"),
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(s.defaultPdfTheme, style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ReaderThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = uiState.preferences.defaultReaderTheme == mode,
                            onClick = { onSelectDefaultTheme(mode) },
                            label = { Text(s.themeLabel(mode), maxLines = 1) },
                        )
                    }
                }
            }
        }

        // E-Paper Cache & WorkManager
        item {
            SettingsCard(title = s.cacheSectionTitle) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.morningPrefetchTitle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            s.morningPrefetchSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = uiState.preferences.autoPrefetch8AmPkt,
                        onCheckedChange = onToggleAutoPrefetch,
                        modifier = Modifier.testTag("settings_prefetch_switch"),
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(s.retentionWindow, style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(7, 14, 30).forEach { days ->
                        FilterChip(
                            selected = uiState.preferences.retentionDays == days,
                            onClick = { onSelectRetentionDays(days) },
                            label = { Text(s.daysFormat(days), maxLines = 1) },
                        )
                    }
                }
                Text(
                    s.cacheUsageFormat(DocumentActions.formatBytes(uiState.totalCachedBytes)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onClearCache,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_clear_cache_button"),
                ) {
                    Text(s.clearCacheButton)
                }
            }
        }

        // Engine Telemetry & NDK Info
        item {
            SettingsCard(title = s.nativeEngineTitle) {
                val engineLabel = if (PdfiumNativeBridge.isNativeLibraryLoaded) {
                    s.engineNativeLabel
                } else {
                    s.engineFallbackLabel
                }
                Text(s.activeBackendLabel, style = MaterialTheme.typography.titleSmall)
                Text(
                    engineLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    s.engineDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            content()
        }
    }
}
