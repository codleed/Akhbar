package com.example.feature.epaper.network

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import com.example.core.database.entity.EpaperPageEntity
import com.example.feature.epaper.model.EditionStatus
import com.example.feature.epaper.model.EpaperEdition
import com.example.feature.epaper.model.EpaperSourceKind
import com.example.feature.epaper.util.EpaperDateHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class EpaperFetchOutcome(
    val edition: EpaperEdition,
    val pages: List<EpaperPageEntity> = emptyList(),
)

private data class DownloadedBroadsheet(
    val pageNumber: Int,
    val remoteUrl: String,
    val file: File,
    val width: Int,
    val height: Int,
    val bytes: Long,
    val sha256: String,
)

class EpaperFetcher(
    context: Context,
) {
    private val cacheRoot = File(context.cacheDir, "epaper").apply { mkdirs() }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(EpaperRetryPolicy.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(EpaperRetryPolicy.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(EpaperRetryPolicy.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36",
                )
                .header("Accept", "application/pdf,text/html,application/xhtml+xml,image/*;q=0.9,*/*;q=0.8")
                .build()
            chain.proceed(request)
        }
        .build()

    suspend fun fetchEdition(
        existing: EpaperEdition,
        forceRefresh: Boolean = false,
    ): EpaperFetchOutcome = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        val deadlineMs = startedAt + EpaperRetryPolicy.TOTAL_BUDGET_MS
        val attempt = existing.attempts + 1

        // Strip fragment (#_) for HTTP request while preserving original editionUrl for browser fallback
        val requestUrl = existing.editionUrl.substringBefore('#')
        val editionDir = File(cacheRoot, existing.editionDate).apply { mkdirs() }

        try {
            val reqBuilder = Request.Builder().url(requestUrl)
            if (!forceRefresh) {
                existing.etag?.takeIf { it.isNotBlank() }?.let {
                    reqBuilder.header("If-None-Match", it)
                }
                existing.lastModified?.takeIf { it.isNotBlank() }?.let {
                    reqBuilder.header("If-Modified-Since", it)
                }
            }

            client.newCall(reqBuilder.build()).execute().use { response ->
                // 304 Not Modified — keep existing cached copy only when not forcing refresh
                if (!forceRefresh && response.code == 304 && !existing.localPdfPath.isNullOrBlank() &&
                    File(existing.localPdfPath).exists()
                ) {
                    return@withContext EpaperFetchOutcome(
                        edition = existing.copy(
                            status = existing.status.takeIf {
                                it == EditionStatus.READY_PDF || it == EditionStatus.READY_PAGES
                            } ?: EditionStatus.READY_PDF,
                            lastError = null,
                            nextRetryAt = null,
                            fetchedAt = System.currentTimeMillis(),
                        ),
                    )
                }

                if (response.code == 404) {
                    return@withContext buildNotPublishedOutcome(
                        existing,
                        attempt,
                        buildNotFoundMessage(existing),
                    )
                }

                if (EpaperRetryPolicy.isPermanentHttpCode(response.code)) {
                    return@withContext buildPermanentFailureOutcome(
                        existing,
                        attempt,
                        "HTTP ${response.code}: Access blocked by publisher.",
                    )
                }

                if (EpaperRetryPolicy.isTransientHttpCode(response.code)) {
                    val retryAfter = response.header("Retry-After")?.toLongOrNull()
                    return@withContext buildTransientFailureOutcome(
                        existing,
                        attempt,
                        "HTTP ${response.code}: Publisher server busy.",
                        retryAfter,
                    )
                }

                if (!response.isSuccessful) {
                    return@withContext buildPermanentFailureOutcome(
                        existing,
                        attempt,
                        "Unexpected HTTP ${response.code} from e-paper endpoint.",
                    )
                }

                val contentType = response.header("Content-Type").orEmpty().lowercase()
                val etag = response.header("ETag") ?: existing.etag
                val lastModified = response.header("Last-Modified") ?: existing.lastModified

                // Path A: Direct PDF response
                if (contentType.contains("application/pdf")) {
                    val finalPdf = File(editionDir, "edition.pdf")
                    val tmpPdf = File(editionDir, "edition.pdf.tmp")
                    val bytesWritten = writeResponseToFileAtomically(response, tmpPdf, finalPdf)
                    if (bytesWritten == null) {
                        return@withContext buildPermanentFailureOutcome(
                            existing,
                            attempt,
                            "Downloaded file failed PDF magic header (%PDF-) verification.",
                        )
                    }
                    return@withContext EpaperFetchOutcome(
                        edition = existing.copy(
                            status = EditionStatus.READY_PDF,
                            sourceKind = EpaperSourceKind.DIRECT_PDF,
                            localPdfPath = finalPdf.absolutePath,
                            pageCount = existing.pageCount.coerceAtLeast(1),
                            bytesTotal = bytesWritten,
                            etag = etag,
                            lastModified = lastModified,
                            attempts = attempt,
                            lastError = null,
                            nextRetryAt = null,
                            fetchedAt = System.currentTimeMillis(),
                        ),
                    )
                }

                // Path B: HTML viewer endpoint — check bot wall, direct PDF link, or multi-page crawl
                val htmlBody = response.body?.string().orEmpty()
                if (htmlBody.isBlank()) {
                    return@withContext buildNotPublishedOutcome(
                        existing,
                        attempt,
                        buildNotFoundMessage(existing),
                    )
                }
                if (EpaperRetryPolicy.looksLikeBotWall(htmlBody.take(12_000))) {
                    return@withContext buildPermanentFailureOutcome(
                        existing,
                        attempt,
                        "Automated fetch blocked by CAPTCHA or bot verification wall.",
                    )
                }

                val directPdfUrl = EpaperHtmlParser.extractDirectPdfUrl(htmlBody, requestUrl)
                if (directPdfUrl != null && System.currentTimeMillis() < deadlineMs) {
                    val pdfOutcome = tryDownloadDirectPdf(
                        pdfUrl = directPdfUrl,
                        editionDir = editionDir,
                        existing = existing,
                        attempt = attempt,
                        etag = etag,
                        lastModified = lastModified,
                    )
                    if (pdfOutcome != null) return@withContext pdfOutcome
                }

                // Multi-page broadsheet crawler (page1 + linked/probed page2..pageN)
                val crawled = crawlAndAssembleEditionPages(
                    page1Html = htmlBody,
                    page1Url = requestUrl,
                    editionDir = editionDir,
                    existing = existing,
                    attempt = attempt,
                    etag = etag,
                    lastModified = lastModified,
                    deadlineMs = deadlineMs,
                )
                if (crawled != null) return@withContext crawled

                // No broadsheet pages found — treat holiday/placeholder/empty archive dates gracefully as NOT_PUBLISHED
                return@withContext buildNotPublishedOutcome(
                    existing,
                    attempt,
                    buildNotFoundMessage(existing),
                )
            }
        } catch (e: SocketTimeoutException) {
            return@withContext buildTransientFailureOutcome(
                existing,
                attempt,
                "Connection timed out (${EpaperRetryPolicy.READ_TIMEOUT_SECONDS}s read limit).",
            )
        } catch (e: IOException) {
            return@withContext buildTransientFailureOutcome(
                existing,
                attempt,
                e.message ?: "Network error while contacting e.jang.com.pk.",
            )
        } catch (e: Exception) {
            return@withContext buildPermanentFailureOutcome(
                existing,
                attempt,
                e.message ?: "Unexpected error during e-paper ingest.",
            )
        }
    }

    private fun crawlAndAssembleEditionPages(
        page1Html: String,
        page1Url: String,
        editionDir: File,
        existing: EpaperEdition,
        attempt: Int,
        etag: String?,
        lastModified: String?,
        deadlineMs: Long,
    ): EpaperFetchOutcome? {
        val pagesDir = File(editionDir, "pages").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }

        val downloadedPages = mutableListOf<DownloadedBroadsheet>()
        val pageEntities = mutableListOf<EpaperPageEntity>()
        val seenHashes = mutableSetOf<String>()

        // 1. Download Page 1 broadsheet image (strictly validated portrait dimensions)
        val page1Candidates = EpaperHtmlParser.extractImageCandidatesForPage(
            html = page1Html,
            baseUrl = page1Url,
            pageNumber = 1,
            displayDate = existing.displayDate,
        )
        val p1 = downloadBestBroadsheetImage(
            candidates = page1Candidates,
            pagesDir = pagesDir,
            pageNumber = 1,
            refererUrl = page1Url,
            seenHashes = seenHashes,
            deadlineMs = deadlineMs,
        )
        if (p1 != null) {
            downloadedPages.add(p1)
            seenHashes.add(p1.sha256)
            pageEntities.add(
                EpaperPageEntity(
                    editionDate = existing.editionDate,
                    pageNumber = 1,
                    remoteUrl = p1.remoteUrl,
                    localPath = p1.file.absolutePath,
                    checksumSha256 = p1.sha256,
                    status = "downloaded",
                ),
            )
        }

        // 2. Discover sibling page URLs (page2, page3, ..., pageN) from page1 HTML links
        val linkedPages = EpaperHtmlParser.extractEditionPageUrls(page1Html, page1Url, existing.displayDate)
            .filterKeys { it >= 2 }

        val pagesToVisit = linkedMapOf<Int, String>()
        if (linkedPages.isNotEmpty()) {
            pagesToVisit.putAll(linkedPages)
        } else {
            // Probe page2..page20 sequentially when pagination is JS-driven
            for (n in 2..MAX_PROBE_PAGES) {
                val sibling = EpaperHtmlParser.buildSiblingPageUrl(page1Url, n) ?: break
                pagesToVisit[n] = sibling
            }
        }

        var consecutiveMisses = 0
        for ((pageNum, pageUrl) in pagesToVisit) {
            if (System.currentTimeMillis() >= deadlineMs) break
            if (downloadedPages.size >= MAX_EDITION_PAGES) break
            if (consecutiveMisses >= 2 && linkedPages.isEmpty()) break

            val siblingHtml = fetchHtmlSnippet(pageUrl, refererUrl = page1Url)
            if (siblingHtml.isNullOrBlank() || EpaperRetryPolicy.looksLikeBotWall(siblingHtml.take(8_000))) {
                consecutiveMisses++
                continue
            }

            val candidates = EpaperHtmlParser.extractImageCandidatesForPage(
                html = siblingHtml,
                baseUrl = pageUrl,
                pageNumber = pageNum,
                displayDate = existing.displayDate,
            )
            val sheet = downloadBestBroadsheetImage(
                candidates = candidates,
                pagesDir = pagesDir,
                pageNumber = pageNum,
                refererUrl = pageUrl,
                seenHashes = seenHashes,
                deadlineMs = deadlineMs,
            )
            if (sheet != null) {
                consecutiveMisses = 0
                downloadedPages.add(sheet)
                seenHashes.add(sheet.sha256)
                pageEntities.add(
                    EpaperPageEntity(
                        editionDate = existing.editionDate,
                        pageNumber = sheet.pageNumber,
                        remoteUrl = sheet.remoteUrl,
                        localPath = sheet.file.absolutePath,
                        checksumSha256 = sheet.sha256,
                        status = "downloaded",
                    ),
                )
            } else {
                consecutiveMisses++
            }
        }

        // Fallback: if page1 HTML itself embedded multiple distinct broadsheet images (rare single-page viewer)
        if (downloadedPages.size <= 1 && page1Candidates.size > 1 && System.currentTimeMillis() < deadlineMs) {
            val extra = downloadAdditionalBroadsheetsFromPage1(
                candidates = page1Candidates,
                pagesDir = pagesDir,
                refererUrl = page1Url,
                seenHashes = seenHashes,
                startPageNum = downloadedPages.size + 1,
                deadlineMs = deadlineMs,
            )
            extra.forEach { sheet ->
                downloadedPages.add(sheet)
                seenHashes.add(sheet.sha256)
                pageEntities.add(
                    EpaperPageEntity(
                        editionDate = existing.editionDate,
                        pageNumber = sheet.pageNumber,
                        remoteUrl = sheet.remoteUrl,
                        localPath = sheet.file.absolutePath,
                        checksumSha256 = sheet.sha256,
                        status = "downloaded",
                    ),
                )
            }
        }

        if (downloadedPages.isEmpty()) return null

        val sortedPages = downloadedPages.sortedBy { it.pageNumber }
        val finalPdf = File(editionDir, "assembled.pdf")
        val tmpPdf = File(editionDir, "assembled.pdf.tmp")
        val assembledBytes = assembleImagesToPdfAtomically(sortedPages, tmpPdf, finalPdf) ?: return null
        val totalImgBytes = sortedPages.sumOf { it.bytes }

        return EpaperFetchOutcome(
            edition = existing.copy(
                status = EditionStatus.READY_PAGES,
                sourceKind = EpaperSourceKind.PAGE_SEQUENCE,
                localPdfPath = finalPdf.absolutePath,
                pageCount = sortedPages.size,
                bytesTotal = totalImgBytes + assembledBytes,
                etag = etag,
                lastModified = lastModified,
                attempts = attempt,
                lastError = null,
                nextRetryAt = null,
                fetchedAt = System.currentTimeMillis(),
            ),
            pages = pageEntities.sortedBy { it.pageNumber },
        )
    }

    private fun downloadBestBroadsheetImage(
        candidates: List<String>,
        pagesDir: File,
        pageNumber: Int,
        refererUrl: String,
        seenHashes: Set<String>,
        deadlineMs: Long,
    ): DownloadedBroadsheet? {
        var best: DownloadedBroadsheet? = null
        val inspectLimit = candidates.take(8)
        for (url in inspectLimit) {
            if (System.currentTimeMillis() >= deadlineMs) break
            val tmpImg = File(pagesDir, "cand_p${pageNumber}_${System.nanoTime()}.tmp")
            val candidate = downloadAndValidateBroadsheet(url, refererUrl, tmpImg, pageNumber)
            if (candidate == null) {
                tmpImg.delete()
                continue
            }
            if (candidate.sha256 in seenHashes) {
                tmpImg.delete()
                continue
            }
            val currentBest = best
            if (currentBest == null || (candidate.width * candidate.height) > (currentBest.width * currentBest.height)) {
                currentBest?.file?.delete()
                best = candidate
            } else {
                tmpImg.delete()
            }
            // Fast path: once we have a crisp full-size broadsheet (> 800x1100), stop probing extra candidates
            if (best != null && best.width >= 800 && best.height >= 1100) break
        }
        val winner = best ?: return null
        val finalImg = File(pagesDir, "page_$pageNumber.jpg")
        if (finalImg.exists()) finalImg.delete()
        return if (winner.file.renameTo(finalImg)) winner.copy(file = finalImg) else winner
    }

    private fun downloadAdditionalBroadsheetsFromPage1(
        candidates: List<String>,
        pagesDir: File,
        refererUrl: String,
        seenHashes: MutableSet<String>,
        startPageNum: Int,
        deadlineMs: Long,
    ): List<DownloadedBroadsheet> {
        val extras = mutableListOf<DownloadedBroadsheet>()
        var nextNum = startPageNum
        for (url in candidates.take(24)) {
            if (System.currentTimeMillis() >= deadlineMs || extras.size >= MAX_EDITION_PAGES) break
            val tmpImg = File(pagesDir, "extra_${nextNum}_${System.nanoTime()}.tmp")
            val candidate = downloadAndValidateBroadsheet(url, refererUrl, tmpImg, nextNum)
            if (candidate == null || candidate.sha256 in seenHashes) {
                tmpImg.delete()
                continue
            }
            val finalImg = File(pagesDir, "page_$nextNum.jpg")
            if (finalImg.exists()) finalImg.delete()
            if (candidate.file.renameTo(finalImg)) {
                seenHashes.add(candidate.sha256)
                extras.add(candidate.copy(file = finalImg, pageNumber = nextNum))
                nextNum++
            } else {
                candidate.file.delete()
            }
        }
        return extras
    }

    private fun downloadAndValidateBroadsheet(
        url: String,
        refererUrl: String,
        targetTmp: File,
        pageNumber: Int,
    ): DownloadedBroadsheet? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Referer", refererUrl)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val ctype = resp.header("Content-Type").orEmpty().lowercase()
                if (ctype.isNotBlank() && !ctype.startsWith("image/") && !ctype.contains("octet-stream")) {
                    return@runCatching null
                }
                val body = resp.body ?: return@runCatching null
                val digest = MessageDigest.getInstance("SHA-256")
                var written = 0L
                body.byteStream().use { input ->
                    FileOutputStream(targetTmp).use { out ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                            digest.update(buf, 0, read)
                            written += read
                        }
                    }
                }
                // Reject tiny graphics (< 18 KB is almost never a newspaper page scan)
                if (written < 18_000L) {
                    targetTmp.delete()
                    return@runCatching null
                }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(targetTmp.absolutePath, bounds)
                if (!EpaperHtmlParser.isBroadsheetPageCandidate(bounds.outWidth, bounds.outHeight)) {
                    targetTmp.delete()
                    return@runCatching null
                }
                DownloadedBroadsheet(
                    pageNumber = pageNumber,
                    remoteUrl = url,
                    file = targetTmp,
                    width = bounds.outWidth,
                    height = bounds.outHeight,
                    bytes = written,
                    sha256 = digest.digest().joinToString("") { "%02x".format(it) },
                )
            }
        }.getOrNull()
    }

    private fun fetchHtmlSnippet(url: String, refererUrl: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("Referer", refererUrl)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val ctype = resp.header("Content-Type").orEmpty().lowercase()
            if (ctype.isNotBlank() && !ctype.contains("html") && !ctype.contains("text")) {
                return@runCatching null
            }
            resp.body?.string()
        }
    }.getOrNull()

    private fun tryDownloadDirectPdf(
        pdfUrl: String,
        editionDir: File,
        existing: EpaperEdition,
        attempt: Int,
        etag: String?,
        lastModified: String?,
    ): EpaperFetchOutcome? {
        return runCatching {
            val req = Request.Builder().url(pdfUrl).build()
            client.newCall(req).execute().use { pdfResp ->
                if (!pdfResp.isSuccessful) return null
                val finalPdf = File(editionDir, "edition.pdf")
                val tmpPdf = File(editionDir, "edition.pdf.tmp")
                val bytes = writeResponseToFileAtomically(pdfResp, tmpPdf, finalPdf) ?: return null
                EpaperFetchOutcome(
                    edition = existing.copy(
                        status = EditionStatus.READY_PDF,
                        sourceKind = EpaperSourceKind.DIRECT_PDF,
                        localPdfPath = finalPdf.absolutePath,
                        pageCount = existing.pageCount.coerceAtLeast(1),
                        bytesTotal = bytes,
                        etag = pdfResp.header("ETag") ?: etag,
                        lastModified = pdfResp.header("Last-Modified") ?: lastModified,
                        attempts = attempt,
                        lastError = null,
                        nextRetryAt = null,
                        fetchedAt = System.currentTimeMillis(),
                    ),
                )
            }
        }.getOrNull()
    }

    private fun assembleImagesToPdfAtomically(
        pages: List<DownloadedBroadsheet>,
        tmpPdf: File,
        finalPdf: File,
    ): Long? {
        val doc = PdfDocument()
        return try {
            pages.forEachIndexed { index, item ->
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(item.file.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@forEachIndexed

                // Clamp sample size to avoid OOM on huge scanned broadsheet pages
                var sample = 1
                while (bounds.outWidth / sample > 2048 || bounds.outHeight / sample > 2800) {
                    sample *= 2
                }
                val bmp = BitmapFactory.decodeFile(
                    item.file.absolutePath,
                    BitmapFactory.Options().apply { inSampleSize = sample },
                ) ?: return@forEachIndexed

                // Preserve EXACT aspect ratio — never distort with coerceAtLeast!
                val (pageWidth, pageHeight) = EpaperHtmlParser.computePreservedPageDimensions(
                    bitmapWidth = bmp.width,
                    bitmapHeight = bmp.height,
                    maxWidth = 1240,
                )
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create()
                val page = doc.startPage(pageInfo)
                page.canvas.drawBitmap(bmp, null, Rect(0, 0, pageWidth, pageHeight), null)
                doc.finishPage(page)
                bmp.recycle()
            }

            FileOutputStream(tmpPdf).use { doc.writeTo(it) }
            if (!hasPdfMagicHeader(tmpPdf)) {
                tmpPdf.delete()
                return null
            }
            if (finalPdf.exists()) finalPdf.delete()
            if (!tmpPdf.renameTo(finalPdf)) {
                tmpPdf.delete()
                return null
            }
            finalPdf.length()
        } catch (_: Throwable) {
            tmpPdf.delete()
            null
        } finally {
            doc.close()
        }
    }

    private fun writeResponseToFileAtomically(
        response: Response,
        tmpFile: File,
        finalFile: File,
    ): Long? {
        val body = response.body ?: return null
        var written = 0L
        return try {
            body.byteStream().use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        written += read
                    }
                    output.flush()
                }
            }
            if (written <= 5L || !hasPdfMagicHeader(tmpFile)) {
                tmpFile.delete()
                return null
            }
            if (finalFile.exists()) finalFile.delete()
            if (!tmpFile.renameTo(finalFile)) {
                tmpFile.delete()
                return null
            }
            written
        } catch (_: Exception) {
            tmpFile.delete()
            null
        }
    }

    private fun hasPdfMagicHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 5L) return false
        val header = ByteArray(5)
        file.inputStream().use { stream ->
            val read = stream.read(header)
            if (read < 5) return false
        }
        return String(header, Charsets.US_ASCII) == "%PDF-"
    }

    private fun isPlaceholderPage(html: String): Boolean {
        val lower = html.lowercase()
        return lower.contains("coming soon") ||
            lower.contains("not available") ||
            lower.contains("not published") ||
            lower.contains("no edition") ||
            lower.contains("holiday") ||
            lower.contains("under maintenance")
    }

    private fun buildNotFoundMessage(existing: EpaperEdition): String {
        val isToday = existing.editionDate == EpaperDateHelper.todayCanonicalKey()
        val holiday = EpaperDateHelper.holidayHint(existing.editionDate)
        return when {
            holiday != null ->
                "Newspaper not found for ${existing.displayDate}. No paper may have been published due to $holiday."
            isToday && EpaperDateHelper.isBeforePublishCutoffPkt() ->
                "Today's paper (${existing.displayDate}) isn't out yet. We'll check again automatically before 11:00 AM PKT."
            else ->
                "Newspaper not found for ${existing.displayDate}. It may have been a public holiday or non-publishing day."
        }
    }

    private fun buildNotPublishedOutcome(
        existing: EpaperEdition,
        attempt: Int,
        message: String,
    ): EpaperFetchOutcome = EpaperFetchOutcome(
        edition = existing.copy(
            status = EditionStatus.NOT_PUBLISHED,
            sourceKind = EpaperSourceKind.BROWSER_FALLBACK,
            attempts = attempt,
            lastError = message,
            nextRetryAt = EpaperRetryPolicy.nextNotPublishedRetryAt(existing.editionDate),
        ),
    )

    private fun buildTransientFailureOutcome(
        existing: EpaperEdition,
        attempt: Int,
        message: String,
        retryAfterSec: Long? = null,
    ): EpaperFetchOutcome {
        val nextRetry = if (attempt <= EpaperRetryPolicy.MAX_AUTO_RETRIES) {
            System.currentTimeMillis() + EpaperRetryPolicy.nextTransientBackoffMs(attempt, retryAfterSec)
        } else {
            null
        }
        return EpaperFetchOutcome(
            edition = existing.copy(
                status = EditionStatus.FAILED_TRANSIENT,
                sourceKind = EpaperSourceKind.BROWSER_FALLBACK,
                attempts = attempt,
                lastError = message,
                nextRetryAt = nextRetry,
            ),
        )
    }

    private fun buildPermanentFailureOutcome(
        existing: EpaperEdition,
        attempt: Int,
        message: String,
    ): EpaperFetchOutcome = EpaperFetchOutcome(
        edition = existing.copy(
            status = EditionStatus.FAILED_PERMANENT,
            sourceKind = EpaperSourceKind.BROWSER_FALLBACK,
            attempts = attempt,
            lastError = message,
            nextRetryAt = null,
        ),
    )

    companion object {
        private const val MAX_PROBE_PAGES = 20
        private const val MAX_EDITION_PAGES = 24
        const val PARSER_VERSION = 2
    }
}
