cmake_minimum_required(VERSION 3.22.1)
project(qalam_pdfium LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Prebuilt PDFium headers & libraries expected under:
# app/src/main/cpp/third_party/pdfium/include
# app/src/main/cpp/third_party/pdfium/lib/${ANDROID_ABI}/libpdfium.so
set(PDFIUM_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/third_party/pdfium")

add_library(pdfium_prebuilt SHARED IMPORTED)
set_target_properties(pdfium_prebuilt PROPERTIES
    IMPORTED_LOCATION "${PDFIUM_ROOT}/lib/${ANDROID_ABI}/libpdfium.so"
)

add_library(qalam_pdfium SHARED
    pdfium_engine.cpp
)

target_include_directories(qalam_pdfium PRIVATE
    "${PDFIUM_ROOT}/include"
)

target_link_libraries(qalam_pdfium
    pdfium_prebuilt
    jnigraphics
    log
    android
)
