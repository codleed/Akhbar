package com.example.feature.reader.model

import androidx.compose.ui.graphics.ColorMatrix

enum class ReadingMode(val label: String) {
    CONTINUOUS("Vertical"),
    SINGLE("Single"),
    DOUBLE("Spread"),
}

enum class ReaderThemeMode(val label: String) {
    LIGHT("Light"),
    SEPIA("Sepia"),
    OLED_DARK("OLED"),
    SCAN_TINT("Scan Tint"),
}

enum class AnnotationTool(val label: String) {
    NONE("Pan"),
    HIGHLIGHT("Highlight"),
    UNDERLINE("Underline"),
    STRIKE("Strike"),
    INK("Draw"),
    NOTE("Note"),
}

data class PageDimension(
    val widthPx: Int,
    val heightPx: Int,
)

data class TocEntry(
    val title: String,
    val pageIndex: Int,
    val level: Int = 0,
)

data class SearchMatch(
    val pageIndex: Int,
    val snippet: String,
    val query: String,
    val matchRectNormalized: FloatArray = floatArrayOf(0.08f, 0.25f, 0.92f, 0.31f),
)

data class AcroFormField(
    val key: String,
    val label: String,
    val pageIndex: Int,
    val kind: FieldKind = FieldKind.TEXT,
    val placeholder: String = "",
    val options: List<String> = emptyList(),
) {
    enum class FieldKind { TEXT, CHECKBOX, CHOICE }
}

class PdfPasswordRequiredException(message: String = "Password required") : Exception(message)

object ReaderColorMatrices {
    fun forTheme(theme: ReaderThemeMode, highContrast: Boolean = false): ColorMatrix? {
        val base = when (theme) {
            ReaderThemeMode.LIGHT -> if (highContrast) contrastMatrix(1.38f, -45f) else null
            ReaderThemeMode.SEPIA -> ColorMatrix(
                floatArrayOf(
                    0.96f, 0f, 0f, 0f, 2f,
                    0f, 0.92f, 0f, 0f, -2f,
                    0f, 0f, 0.80f, 0f, -8f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            ReaderThemeMode.OLED_DARK -> ColorMatrix(
                floatArrayOf(
                    -0.94f, 0f, 0f, 0f, 240f,
                    0f, -0.92f, 0f, 0f, 234f,
                    0f, 0f, -0.88f, 0f, 224f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            ReaderThemeMode.SCAN_TINT -> ColorMatrix(
                floatArrayOf(
                    0.96f, 0f, 0f, 0f, -10f,
                    0f, 1.02f, 0f, 0f, -4f,
                    0f, 0f, 0.95f, 0f, -8f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
        }
        return base
    }

    private fun contrastMatrix(scale: Float, translate: Float): ColorMatrix = ColorMatrix(
        floatArrayOf(
            scale, 0f, 0f, 0f, translate,
            0f, scale, 0f, 0f, translate,
            0f, 0f, scale, 0f, translate,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
}
