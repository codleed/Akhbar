package com.example.core.pdfengine

/**
 * JNI/C++ bridge contract for optional prebuilt PDFium or MuPDF shared library.
 * When `libqalam_pdfium.so` is bundled into jniLibs/, NativePdfEngine automatically
 * routes heavy tile/text/search/AcroForm operations through C++ instead of PdfRenderer.
 */
object PdfiumNativeBridge {
    val isNativeLibraryLoaded: Boolean = try {
        System.loadLibrary("qalam_pdfium")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    external fun nativeOpenDocument(fd: Int, password: String?): Long
    external fun nativeCloseDocument(docHandle: Long)
    external fun nativeGetPageCount(docHandle: Long): Int
    external fun nativeGetPageWidth(docHandle: Long, pageIndex: Int): Int
    external fun nativeGetPageHeight(docHandle: Long, pageIndex: Int): Int
    external fun nativeRenderTile(
        docHandle: Long,
        pageIndex: Int,
        bitmap: Any,
        offsetX: Float,
        offsetY: Float,
        scale: Float,
    ): Boolean
    external fun nativeExtractPageText(docHandle: Long, pageIndex: Int): String
}
