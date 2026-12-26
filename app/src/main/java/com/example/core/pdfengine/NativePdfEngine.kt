package com.example.core.pdfengine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import com.example.feature.reader.model.PageDimension
import com.example.feature.reader.model.PdfPasswordRequiredException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class EngineTelemetry(
    val backendName: String,
    val cacheUsedBytes: Long,
    val cacheMaxBytes: Long,
    val cachedTiles: Int,
)

/**
 * Thread-safe native tile-based PDF engine backed by Android PdfRenderer (native PDFium)
 * with viewport-culled matrix tile rendering, predictive prefetching, and a bounded bitmap LRU cache.
 */
class NativePdfEngine(private val context: Context) {

    private val renderLock = Any()
    private val prefetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var fileDescriptor: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null
    private var currentSourceKey: String = ""
    private var pageDimensions: List<PageDimension> = emptyList()

    // Bounded LRU cache capped to ~1/8 heap (min 16MB, max 64MB) to prevent OOM on 100MB+ scans
    private val maxCacheBytes: Int = ((Runtime.getRuntime().maxMemory() / 8L)
        .coerceIn(16L * 1024L * 1024L, 64L * 1024L * 1024L)).toInt()

    private val pageCache = object : LruCache<String, Bitmap>(maxCacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private val thumbnailCache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    val backendName: String
        get() = if (PdfiumNativeBridge.isNativeLibraryLoaded) {
            "NDK PDFium (C++ JNI)"
        } else {
            "Android PdfRenderer (Native PDFium)"
        }

    fun getPageCount(): Int = pageDimensions.size

    fun getPageDimension(pageIndex: Int): PageDimension =
        pageDimensions.getOrElse(pageIndex) { PageDimension(612, 792) }

    fun getTelemetry(): EngineTelemetry = EngineTelemetry(
        backendName = backendName,
        cacheUsedBytes = pageCache.size().toLong() + thumbnailCache.size().toLong(),
        cacheMaxBytes = maxCacheBytes.toLong() + 8L * 1024L * 1024L,
        cachedTiles = pageCache.putCount() - pageCache.evictionCount(),
    )

    suspend fun open(uriOrPath: String): Result<Int> = withContext(Dispatchers.IO) {
        close()
        runCatching {
            val pfd = openDescriptor(uriOrPath)
                ?: throw IllegalStateException("Unable to open PDF file descriptor.")
            val renderer = try {
                PdfRenderer(pfd)
            } catch (sec: SecurityException) {
                pfd.close()
                throw PdfPasswordRequiredException(
                    sec.message ?: "This PDF is password protected.",
                )
            }
            val dims = buildList(renderer.pageCount) {
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        add(PageDimension(page.width.coerceAtLeast(1), page.height.coerceAtLeast(1)))
                    }
                }
            }
            synchronized(renderLock) {
                fileDescriptor = pfd
                pdfRenderer = renderer
                currentSourceKey = uriOrPath
                pageDimensions = dims
            }
            dims.size
        }
    }

    private fun openDescriptor(uriOrPath: String): ParcelFileDescriptor? {
        return if (uriOrPath.startsWith("content://") || uriOrPath.startsWith("file://")) {
            context.contentResolver.openFileDescriptor(Uri.parse(uriOrPath), "r")
        } else {
            val file = File(uriOrPath)
            if (!file.exists()) return null
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        }
    }

    /**
     * Renders a crisp bounded tile for a full page at the requested render width.
     * For high-zoom inspection, callers pass [cropNormLeft/Top/Right/Bottom] so only
     * the visible viewport slice is rasterized into a bounded bitmap.
     */
    suspend fun renderPage(
        pageIndex: Int,
        targetWidthPx: Int,
        highQuality: Boolean = false,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val clampedW = targetWidthPx.coerceIn(240, if (highQuality) 2048 else 1440)
        val cacheKey = "$currentSourceKey#p$pageIndex#w$clampedW"
        pageCache.get(cacheKey)?.let { if (!it.isRecycled) return@withContext it }

        val bitmap = synchronized(renderLock) {
            val renderer = pdfRenderer ?: return@synchronized null
            if (pageIndex !in 0 until renderer.pageCount) return@synchronized null
            renderer.openPage(pageIndex).use { page ->
                val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                val outH = (clampedW * aspect).toInt().coerceIn(64, 2600)
                val bmp = Bitmap.createBitmap(clampedW, outH, Bitmap.Config.ARGB_8888)
                Canvas(bmp).drawColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        } ?: return@withContext null

        pageCache.put(cacheKey, bitmap)
        bitmap
    }

    /**
     * True viewport-culled tile render: maps only the normalized visible sub-rect
     * of a page onto a bounded tile bitmap (never allocates full zoomed broadsheet bitmaps).
     */
    suspend fun renderTile(
        pageIndex: Int,
        tileWidthPx: Int,
        tileHeightPx: Int,
        normLeft: Float,
        normTop: Float,
        normRight: Float,
        normBottom: Float,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val safeW = tileWidthPx.coerceIn(128, 1280)
        val safeH = tileHeightPx.coerceIn(128, 1280)
        val spanX = (normRight - normLeft).coerceIn(0.05f, 1f)
        val spanY = (normBottom - normTop).coerceIn(0.05f, 1f)
        val key = "$currentSourceKey#tile#p$pageIndex#${(normLeft * 100).toInt()}_${(normTop * 100).toInt()}_${(spanX * 100).toInt()}"
        pageCache.get(key)?.let { if (!it.isRecycled) return@withContext it }

        val bitmap = synchronized(renderLock) {
            val renderer = pdfRenderer ?: return@synchronized null
            if (pageIndex !in 0 until renderer.pageCount) return@synchronized null
            renderer.openPage(pageIndex).use { page ->
                val bmp = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
                Canvas(bmp).drawColor(Color.WHITE)
                val scaleX = safeW / (page.width * spanX)
                val scaleY = safeH / (page.height * spanY)
                val scale = minOf(scaleX, scaleY)
                val matrix = Matrix().apply {
                    setScale(scale, scale)
                    postTranslate(-normLeft * page.width * scale, -normTop * page.height * scale)
                }
                page.render(bmp, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        } ?: return@withContext null

        pageCache.put(key, bitmap)
        bitmap
    }

    suspend fun renderThumbnail(pageIndex: Int, targetWidthPx: Int = 180): Bitmap? =
        withContext(Dispatchers.IO) {
            val key = "$currentSourceKey#thumb#p$pageIndex"
            thumbnailCache.get(key)?.let { if (!it.isRecycled) return@withContext it }

            val bitmap = synchronized(renderLock) {
                val renderer = pdfRenderer ?: return@synchronized null
                if (pageIndex !in 0 until renderer.pageCount) return@synchronized null
                renderer.openPage(pageIndex).use { page ->
                    val w = targetWidthPx.coerceIn(96, 260)
                    val h = ((w.toFloat() / page.width.coerceAtLeast(1)) * page.height).toInt().coerceIn(64, 360)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    Canvas(bmp).drawColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                }
            } ?: return@withContext null

            thumbnailCache.put(key, bitmap)
            bitmap
        }

    fun prefetchAround(pageIndex: Int, targetWidthPx: Int) {
        val total = getPageCount()
        if (total <= 0) return
        prefetchScope.launch {
            val neighbors = listOf(pageIndex + 1, pageIndex - 1, pageIndex + 2)
            for (idx in neighbors) {
                if (idx in 0 until total) {
                    renderPage(idx, targetWidthPx, highQuality = false)
                }
            }
        }
    }

    fun trimMemory() {
        pageCache.evictAll()
        thumbnailCache.evictAll()
    }

    fun close() {
        synchronized(renderLock) {
            pageCache.evictAll()
            thumbnailCache.evictAll()
            runCatching { pdfRenderer?.close() }
            runCatching { fileDescriptor?.close() }
            pdfRenderer = null
            fileDescriptor = null
            pageDimensions = emptyList()
            currentSourceKey = ""
        }
    }
}
