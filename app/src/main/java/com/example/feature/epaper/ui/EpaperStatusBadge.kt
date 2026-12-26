package com.example.feature.epaper.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.feature.epaper.model.EditionStatus

data class StatusVisual(
    val label: String,
    val containerColor: Color,
    val contentColor: Color,
    val icon: ImageVector? = null,
    val showSpinner: Boolean = false,
)

@Composable
fun statusVisualFor(status: EditionStatus): StatusVisual {
    val cs = MaterialTheme.colorScheme
    val label = LocalAppStrings.current.statusLabel(status)
    return when (status) {
        EditionStatus.PENDING -> StatusVisual(
            label = label,
            containerColor = cs.surfaceContainerHigh,
            contentColor = cs.onSurfaceVariant,
            icon = Icons.Outlined.Schedule,
        )
        EditionStatus.FETCHING -> StatusVisual(
            label = label,
            containerColor = cs.secondaryContainer,
            contentColor = cs.onSecondaryContainer,
            showSpinner = true,
        )
        EditionStatus.READY_PDF -> StatusVisual(
            label = label,
            containerColor = cs.secondaryContainer,
            contentColor = cs.onSecondaryContainer,
            icon = Icons.Rounded.CheckCircle,
        )
        EditionStatus.READY_PAGES -> StatusVisual(
            label = label,
            containerColor = cs.secondaryContainer,
            contentColor = cs.onSecondaryContainer,
            icon = Icons.Rounded.CheckCircle,
        )
        EditionStatus.NOT_PUBLISHED -> StatusVisual(
            label = label,
            containerColor = cs.tertiaryContainer,
            contentColor = cs.onTertiaryContainer,
            icon = Icons.Outlined.HourglassTop,
        )
        EditionStatus.FAILED_TRANSIENT -> StatusVisual(
            label = label,
            containerColor = cs.tertiaryContainer,
            contentColor = cs.onTertiaryContainer,
            icon = Icons.Outlined.SyncProblem,
        )
        EditionStatus.FAILED_PERMANENT -> StatusVisual(
            label = label,
            containerColor = cs.errorContainer,
            contentColor = cs.onErrorContainer,
            icon = Icons.Rounded.ErrorOutline,
        )
    }
}

@Composable
fun EpaperStatusBadge(
    status: EditionStatus,
    modifier: Modifier = Modifier,
) {
    val visual = statusVisualFor(status)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = visual.containerColor,
        border = BorderStroke(0.5.dp, visual.contentColor.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (visual.showSpinner) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.8.dp,
                    color = visual.contentColor,
                )
            } else if (visual.icon != null) {
                Icon(
                    imageVector = visual.icon,
                    contentDescription = null,
                    tint = visual.contentColor,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = visual.label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = visual.contentColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun statusDotColor(status: EditionStatus): Color {
    val cs = MaterialTheme.colorScheme
    return when (status) {
        EditionStatus.READY_PDF, EditionStatus.READY_PAGES -> cs.secondary
        EditionStatus.FETCHING -> cs.primary
        EditionStatus.NOT_PUBLISHED, EditionStatus.FAILED_TRANSIENT -> cs.tertiary
        EditionStatus.FAILED_PERMANENT -> cs.error
        EditionStatus.PENDING -> cs.outline
    }
}
