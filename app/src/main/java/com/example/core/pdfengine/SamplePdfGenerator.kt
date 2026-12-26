package com.example.core.pdfengine

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.feature.reader.model.AcroFormField
import com.example.feature.reader.model.TocEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class SampleDocumentMeta(
    val docId: String,
    val title: String,
    val filePath: String,
    val pageCount: Int,
    val bytesSize: Long,
    val toc: List<TocEntry>,
    val searchablePageText: Map<Int, String>,
    val formFields: List<AcroFormField>,
)

/**
 * Generates a real multi-page PDF document on device using android.graphics.pdf.PdfDocument
 * so users can immediately explore tile rendering, RTL reading, search, TOC, annotations,
 * and AcroForm-style inputs without waiting for an external download.
 */
object SamplePdfGenerator {
    const val SAMPLE_DOC_ID = "sample_qalam_guide"
    private const val FILE_NAME = "qalam_reader_guide.pdf"

    suspend fun ensureSampleDocument(context: Context): SampleDocumentMeta =
        withContext(Dispatchers.IO) {
            val docsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val pdfFile = File(docsDir, FILE_NAME)
            val tmpFile = File(docsDir, "$FILE_NAME.tmp")

            val toc = listOf(
                TocEntry("1. Cover — Akhbar", 0, 0),
                TocEntry("2. Tile-Based Rendering & LRU Cache", 1, 0),
                TocEntry("3. Daily Jang (Quetta) E-Paper Spec", 2, 0),
                TocEntry("4. RTL Reading & Urdu Broadsheet Sample", 3, 0),
                TocEntry("5. Reader Preference Form (AcroForm)", 4, 0),
                TocEntry("6. NDK / CMake PDFium Integration", 5, 0),
            )

            val searchIndex = mapOf(
                0 to "Akhbar Native Android PDF Viewer Daily Jang Quetta Edition Tile Rendering Jetpack Compose NDK PDFium",
                1 to "Tile-Based Rendering Viewport Culling Predictive Prefetching LRU Cache 60fps 120fps OOM Prevention 100MB Documents",
                2 to "Daily Jang Quetta Asia/Karachi WorkManager 8:00 AM PKT OkHttp Retry Backoff ETag If-None-Match 14-day Cache Eviction",
                3 to "RTL Reading Order Urdu Arabic Broadsheet کوئٹہ روزنامہ جنگ مطالعہ Large Print High Contrast",
                4 to "AcroForm Form Filling Reader Name Preferred Edition Morning Prefetch Time Reading Preset Notes",
                5 to "CMakeLists.txt libpdfium.so JNI pdfium_engine.cpp FPDF_RenderPageBitmap Thread Safety Mutex",
            )

            val formFields = listOf(
                AcroFormField("reader_name", "Reader Name", 4, AcroFormField.FieldKind.TEXT, "e.g., Ahmed Khan"),
                AcroFormField("edition_city", "Preferred Edition", 4, AcroFormField.FieldKind.CHOICE, options = listOf("Quetta", "Karachi", "Lahore", "Islamabad")),
                AcroFormField("large_print_pref", "Default to Large Print", 4, AcroFormField.FieldKind.CHECKBOX),
                AcroFormField("reading_notes", "Morning Reading Note", 4, AcroFormField.FieldKind.TEXT, "Notes saved locally in Room SQLite"),
            )

            if (!pdfFile.exists() || pdfFile.length() < 1000L) {
                val doc = PdfDocument()
                try {
                    drawCoverPage(doc)
                    drawArchitecturePage(doc)
                    drawEpaperWorkflowPage(doc)
                    drawRtlBroadsheetPage(doc)
                    drawFormSamplePage(doc)
                    drawNdkGuidePage(doc)

                    FileOutputStream(tmpFile).use { doc.writeTo(it) }
                    if (pdfFile.exists()) pdfFile.delete()
                    tmpFile.renameTo(pdfFile)
                } finally {
                    doc.close()
                }
            }

            SampleDocumentMeta(
                docId = SAMPLE_DOC_ID,
                title = "Akhbar & NDK Guide",
                filePath = pdfFile.absolutePath,
                pageCount = 6,
                bytesSize = pdfFile.length(),
                toc = toc,
                searchablePageText = searchIndex,
                formFields = formFields,
            )
        }

    private fun drawCoverPage(doc: PdfDocument) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 1).create())
        val c = page.canvas
        c.drawColor(Color.parseColor("#FBF7F1"))

        val crimson = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#88161E") }
        c.drawRect(0f, 0f, 612f, 22f, crimson)
        c.drawRect(44f, 96f, 118f, 102f, crimson)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#88161E")
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        c.drawText("ARCHITECTURE & READER EDITION  •  QUETTA", 44f, 82f, labelPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B1917")
            textSize = 46f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        c.drawText("Akhbar", 44f, 188f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#534D45")
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        c.drawText("Native tile-rendered PDF viewer & Daily Jang (Quetta)", 44f, 274f, subPaint)
        c.drawText("e-paper companion engineered for crisp 60–120fps reading.", 44f, 298f, subPaint)

        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1E9DD") }
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D5C8B6")
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val box = RectF(44f, 356f, 568f, 616f)
        c.drawRoundRect(box, 14f, 14f, cardBg)
        c.drawRoundRect(box, 14f, 14f, cardBorder)

        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E4D45")
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        c.drawText("INCLUDED IN THIS SAMPLE PDF", 68f, 392f, sectionPaint)

        val itemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B1917")
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val items = listOf(
            "01   Viewport-culled tile rendering & bounded LRU cache",
            "02   Daily Jang (Quetta) OkHttp + WorkManager 8 AM PKT pipeline",
            "03   Right-to-Left (RTL) Urdu/Arabic broadsheet reading layout",
            "04   AcroForm-style interactive fields backed by Room SQLite",
            "05   CMake / NDK C++ JNI bridge blueprint for PDFium",
            "06   Light, Sepia, True-Dark (OLED), & Scan-Tint color matrices",
        )
        items.forEachIndexed { idx, line ->
            c.drawText(line, 68f, 430f + idx * 30f, itemPaint)
        }

        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7B7368")
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        c.drawText("PAGE 1 OF 6   •   TRY PINCH-ZOOM, ANNOTATIONS, SEARCH & RTL TOGGLE", 44f, 742f, footPaint)
        doc.finishPage(page)
    }

    private fun drawArchitecturePage(doc: PdfDocument) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 2).create())
        val c = page.canvas
        drawHeader(c, "02 / ENGINE", "Tile-Based Rendering & LRU Cache")

        val body = listOf(
            "Rendering 100MB+ scanned newspapers into full-resolution bitmaps",
            "quickly triggers OutOfMemoryError on mid-range Android devices.",
            "Akhbar avoids this with three layered defenses:",
            "",
            "1. Matrix Viewport Culling",
            "   Only the visible sub-rectangle is rasterized during deep zoom",
            "   using PdfRenderer.render(..., Matrix, RENDER_MODE_FOR_DISPLAY).",
            "",
            "2. Bounded Bitmap LRU Cache",
            "   Cache size scales to 1/8th of JVM maxMemory() (clamped between",
            "   16 MB and 64 MB), automatically evicting least-recently-used",
            "   tiles so scrolling stays smooth at 60–120fps.",
            "",
            "3. Predictive Prefetching",
            "   Background IO coroutines warm pages N+1, N-1, and N+2 before",
            "   the reader swipes or scrolls past the fold.",
        )
        drawParagraphs(c, body, 152f)

        val diagramBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EDE5D8") }
        c.drawRoundRect(RectF(44f, 490f, 568f, 678f), 12f, 12f, diagramBg)
        val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E4D45")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val activeTile = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#4488161E") }
        for (r in 0..2) {
            for (col in 0..3) {
                val left = 84f + col * 110f
                val top = 524f + r * 44f
                val rect = RectF(left, top, left + 102f, top + 38f)
                if ((r == 1 && col in 1..2)) c.drawRect(rect, activeTile)
                c.drawRect(rect, tilePaint)
            }
        }
        val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B1917")
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        c.drawText("ACTIVE VIEWPORT TILES (SHADED) RASTERIZED FIRST", 84f, 660f, capPaint)

        drawFooter(c, 2)
        doc.finishPage(page)
    }

    private fun drawEpaperWorkflowPage(doc: PdfDocument) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 3).create())
        val c = page.canvas
        drawHeader(c, "03 / E-PAPER", "Daily Jang (Quetta) Pipeline")

        val body = listOf(
            "Endpoint pattern (Asia/Karachi local date in DD-MM-YYYY):",
            "  https://e.jang.com.pk/quetta/{DD-MM-YYYY}/page1#_",
            "",
            "Timeout & Retry Policy:",
            "• Connect timeout: 10s   |   Read timeout: 25s",
            "• Total edition ingest budget: 180 seconds",
            "• Transient errors (429, 5xx, timeout): exponential backoff",
            "  with jitter: 30s -> 2m -> 5m -> 15m -> 30m (max 5 retries)",
            "• HTTP 404 before 11:00 AM PKT: NOT_PUBLISHED (re-check 20m)",
            "• HTTP 401/403 or bot wall: FAILED_PERMANENT + Open in Browser",
            "",
            "Atomic Caching & Eviction:",
            "• Downloads write to .tmp, verify %PDF- header, then rename",
            "• Conditional If-None-Match / If-Modified-Since revalidation",
            "• WorkManager morning prefetch scheduled at 8:00 AM PKT",
            "• Retains latest 14 cached days; never evicts starred issues",
        )
        drawParagraphs(c, body, 152f)
        drawFooter(c, 3)
        doc.finishPage(page)
    }

    private fun drawRtlBroadsheetPage(doc: PdfDocument) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 4).create())
        val c = page.canvas
        drawHeader(c, "04 / RTL LAYOUT", "Urdu & Arabic Broadsheet Sample")

        val mastheadBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1B1917") }
        c.drawRect(44f, 148f, 568f, 224f, mastheadBg)

        val mastPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FBF7F1")
            textSize = 28f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        c.drawText("روزنامہ کوئٹہ — صبح کا ایڈیشن", 306f, 194f, mastPaint)

        val rtlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B1917")
            textSize = 18f
            textAlign = Paint.Align.RIGHT
        }
        val lines = listOf(
            "کوئٹہ: مطالعہ کی سہولت کے لیے دائیں سے بائیں (RTL) صفحہ پلٹنے کا نظام",
            "قلم ریڈر پرانے اور کمزور نظر قارئین کے لیے بڑے حروف (Large Print)",
            "اور ہائی کنٹراسٹ (High Contrast) موڈ کی مکمل سہولت فراہم کرتا ہے۔",
            "آپ نیچے دیے گئے بٹن سے صفحات کو دائیں سے بائیں یا ڈبل اسپریڈ میں دیکھ سکتے ہیں۔",
        )
        lines.forEachIndexed { idx, line ->
            c.drawText(line, 560f, 276f + idx * 42f, rtlPaint)
        }

        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#88161E")
            strokeWidth = 2f
        }
        c.drawLine(44f, 456f, 568f, 456f, rulePaint)

        val note = listOf(
            "Reading Presets for Older Readers:",
            "• Large Print: scaled typography + generous touch targets (48dp+)",
            "• High Contrast: pure black ink on bright paper with bold borders",
            "• Scan Tint: soft archival sage tint that eases eye strain on scans",
        )
        drawParagraphs(c, note, 496f)
        drawFooter(c, 4)
        doc.finishPage(page)
    }

    private fun drawFormSamplePage(doc: PdfDocument) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 5).create())
        val c = page.canvas
        drawHeader(c, "05 / ACROFORM", "Interactive Reader Preference Form")

        val intro = listOf(
            "Tap the Form icon in the reader toolbar to fill and persist",
            "these fields locally inside Room SQLite.",
        )
        drawParagraphs(c, intro, 152f)

        val fieldLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#534D45")
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val boxBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val boxStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#88161E")
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }

        val fields = listOf(
            "READER NAME" to 240f,
            "PREFERRED EDITION CITY" to 330f,
            "DEFAULT TO LARGE PRINT (CHECKBOX)" to 420f,
            "MORNING READING NOTE" to 510f,
        )
        fields.forEach { (label, top) ->
            c.drawText(label, 44f, top, fieldLabel)
            val rect = RectF(44f, top + 12f, 568f, top + 58f)
            c.drawRoundRect(rect, 8f, 8f, boxBg)
            c.drawRoundRect(rect, 8f, 8f, boxStroke)
        }

        drawFooter(c, 5)
        doc.finishPage(page)
    }

    private fun drawNdkGuidePage(doc: PdfDocument) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 6).create())
        val c = page.canvas
        drawHeader(c, "06 / NDK BRIDGE", "PDFium / MuPDF C++ Setup")

        val body = listOf(
            "Bundled JNI files ready under app/src/main/cpp/:",
            "• CMakeLists.txt (links prebuilt libpdfium.so + jnigraphics)",
            "• pdfium_engine.cpp (mutex-guarded PDFium tile renderer)",
            "• PdfiumNativeBridge.kt (safe UnsatisfiedLinkError fallback)",
            "",
            "Memory & OOM Prevention Trade-offs:",
            "• Guard all FPDF_* calls with a single std::mutex (PDFium is",
            "  not re-entrant across worker threads).",
            "• Decode scanned broadsheets with inSampleSize <= 2048px width.",
            "• Pass Bitmap.Config.ARGB_8888 directly via AndroidBitmap_lockPixels",
            "  to avoid double-copying megabytes over JNI.",
            "• Call trimMemory() in onTrimMemory(TRIM_MEMORY_RUNNING_LOW).",
        )
        drawParagraphs(c, body, 152f)
        drawFooter(c, 6)
        doc.finishPage(page)
    }

    private fun drawHeader(c: android.graphics.Canvas, kicker: String, title: String) {
        c.drawColor(Color.parseColor("#FBF7F1"))
        val crimson = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#88161E") }
        c.drawRect(0f, 0f, 612f, 10f, crimson)
        val kickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#88161E")
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.1f
        }
        c.drawText(kicker, 44f, 62f, kickerPaint)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B1917")
            textSize = 26f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        c.drawText(title, 44f, 102f, titlePaint)
        val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D5C8B6")
            strokeWidth = 1f
        }
        c.drawLine(44f, 120f, 568f, 120f, divider)
    }

    private fun drawParagraphs(c: android.graphics.Canvas, lines: List<String>, startY: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A2622")
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        lines.forEachIndexed { idx, line ->
            c.drawText(line, 44f, startY + idx * 24f, paint)
        }
    }

    private fun drawFooter(c: android.graphics.Canvas, pageNum: Int) {
        val foot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7B7368")
            textSize = 10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        c.drawText("QALAM READER  •  PAGE $pageNum OF 6", 44f, 750f, foot)
    }
}
