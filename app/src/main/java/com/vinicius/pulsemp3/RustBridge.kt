package com.vinicius.pulsemp3

/**
 * Small JNI boundary for performance-sensitive text normalization.
 * The app remains an Android app; Rust handles the reusable native core.
 */
internal object RustBridge {
    private val loaded: Boolean = runCatching {
        System.loadLibrary("pulse_core")
        true
    }.getOrDefault(false)

    @JvmStatic
    external fun normalizeSearch(value: String): String

    fun normalizeOrNull(value: String): String? =
        if (loaded) runCatching { normalizeSearch(value) }.getOrNull() else null
}
