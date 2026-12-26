#include <jni.h>
#include <android/bitmap.h>
#include <android/log.h>
#include <mutex>
#include <string>

// Production NDK integration note:
// Include "fpdfview.h", "fpdf_text.h", "fpdf_formfill.h" when prebuilt PDFium is placed
// under third_party/pdfium/. PDFium is not thread-safe, so all calls serialize via g_pdfium_mutex.

static std::mutex g_pdfium_mutex;

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_example_core_pdfengine_PdfiumNativeBridge_nativeOpenDocument(
    JNIEnv* env, jobject /*thiz*/, jint fd, jstring password) {
    std::lock_guard<std::mutex> lock(g_pdfium_mutex);
    // FPDF_InitLibrary();
    // FPDF_DOCUMENT doc = FPDF_LoadCustomDocument(&loader, pwd);
    (void)env; (void)fd; (void)password;
    return 0L;
}

JNIEXPORT void JNICALL
Java_com_example_core_pdfengine_PdfiumNativeBridge_nativeCloseDocument(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong /*docHandle*/) {
    std::lock_guard<std::mutex> lock(g_pdfium_mutex);
    // if (doc) FPDF_CloseDocument(reinterpret_cast<FPDF_DOCUMENT>(docHandle));
}

JNIEXPORT jint JNICALL
Java_com_example_core_pdfengine_PdfiumNativeBridge_nativeGetPageCount(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong /*docHandle*/) {
    std::lock_guard<std::mutex> lock(g_pdfium_mutex);
    return 0;
}

JNIEXPORT jint JNICALL
Java_com_example_core_pdfengine_PdfiumNativeBridge_nativeGetPageWidth(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong /*docHandle*/, jint /*pageIndex*/) {
    std::lock_guard<std::mutex> lock(g_pdfium_mutex);
    return 0;
}

JNIEXPORT jint JNICALL
Java_com_example_core_pdfengine_PdfiumNativeBridge_nativeGetPageHeight(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong /*docHandle*/, jint /*pageIndex*/) {
    std::lock_guard<std::mutex> lock(g_pdfium_mutex);
    return 0;
}

JNIEXPORT jboolean JNICALL
Java_com_example_core_pdfengine_PdfiumNativeBridge_nativeRenderTile(
    JNIEnv* env, jobject /*thiz*/, jlong /*docHandle*/, jint /*pageIndex*/,
    jobject bitmap, jfloat /*offsetX*/, jfloat /*offsetY*/, jfloat /*scale*/) {
    std::lock_guard<std::mutex> lock(g_pdfium_mutex);
    AndroidBitmapInfo info;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS) {
        return JNI_FALSE;
    }
    void* pixels = nullptr;
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) != ANDROID_BITMAP_RESULT_SUCCESS) {
        return JNI_FALSE;
    }
    // FPDF_BITMAP fbmp = FPDFBitmap_CreateEx(info.width, info.height, FPDFBitmap_BGRA, pixels, info.stride);
    // FPDF_RenderPageBitmap(fbmp, page, startX, startY, scaledW, scaledH, 0, FPDF_ANNOT | FPDF_LCD_TEXT);
    AndroidBitmap_unlockPixels(env, bitmap);
    return JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_example_core_pdfengine_PdfiumNativeBridge_nativeExtractPageText(
    JNIEnv* env, jobject /*thiz*/, jlong /*docHandle*/, jint /*pageIndex*/) {
    return env->NewStringUTF("");
}

} // extern "C"
