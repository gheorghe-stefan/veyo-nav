package com.veyo.nav.nativecore

/**
 * Minimal JNI smoke-test bridge to the C++17 `veyo_native_core` library.
 */
object NativeCoreBridge {

    private val libraryLoaded: Boolean = try {
        System.loadLibrary("veyo_native_core")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    /**
     * Returns the native health/version string when the shared library is loaded,
     * or a clear diagnostic string if invoked outside an Android/NDK runtime.
     */
    fun healthCheck(): String =
        if (libraryLoaded) nativeHealthCheck() else "veyo-native-core unavailable (library not loaded)"

    private external fun nativeHealthCheck(): String
}
