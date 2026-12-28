cmake_minimum_required(VERSION 3.18.1)
project(xdelta3jni C)

# El codigo de xdelta3 se copia aqui en la compilacion (ver el workflow de GitHub Actions).
set(XD3_DIR ${CMAKE_CURRENT_SOURCE_DIR}/xdelta3)

# xdelta3 comprueba estos tamaños en tiempo de compilacion. Android ARM64 usa
# LP64 (size_t/unsigned long de 8 bytes); ARM32 usa ILP32 (4 bytes).
if(CMAKE_SIZEOF_VOID_P EQUAL 8)
    set(XD3_SIZEOF_SIZE_T 8)
    set(XD3_SIZEOF_UNSIGNED_LONG 8)
elseif(CMAKE_SIZEOF_VOID_P EQUAL 4)
    set(XD3_SIZEOF_SIZE_T 4)
    set(XD3_SIZEOF_UNSIGNED_LONG 4)
else()
    message(FATAL_ERROR "Arquitectura no soportada: sizeof(void*)=${CMAKE_SIZEOF_VOID_P}")
endif()

add_library(xdelta3jni SHARED xdelta3jni.c)

target_include_directories(xdelta3jni PRIVATE ${XD3_DIR})

target_compile_definitions(xdelta3jni PRIVATE
    XD3_MAIN=1
    XD3_DEBUG=0
    XD3_USE_LARGEFILE64=1
    EXTERNAL_COMPRESSION=0
    SECONDARY_DJW=1
    SECONDARY_FGK=1
    SECONDARY_LZMA=0
    SHELL_TESTS=0
    REGRESSION_TEST=0
    # El programa principal de xdelta3 (main) pasa a llamarse xd3_main_cmdline para poder llamarlo desde JNI.
    main=xd3_main_cmdline
    SIZEOF_SIZE_T=${XD3_SIZEOF_SIZE_T}
    SIZEOF_UNSIGNED_INT=4
    SIZEOF_UNSIGNED_LONG=${XD3_SIZEOF_UNSIGNED_LONG}
    SIZEOF_UNSIGNED_LONG_LONG=8)

set_target_properties(xdelta3jni PROPERTIES
    C_STANDARD 11
    C_STANDARD_REQUIRED ON
    C_EXTENSIONS ON)

target_compile_options(xdelta3jni PRIVATE -O2 -w)
target_link_libraries(xdelta3jni log)
