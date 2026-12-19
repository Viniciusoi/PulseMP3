package com.vinicius.pulsemp3.data

import com.vinicius.pulsemp3.RustBridge
import java.text.Normalizer

object SearchNormalizer {
    private val combiningMarks = Regex("\\p{Mn}+")
    private val cache = java.util.concurrent.ConcurrentHashMap<String, String>()

    fun normalize(value: String): String = cache.getOrPut(value) {
        RustBridge.normalizeOrNull(value) ?: normalizeKotlin(value)
    }

    private fun normalizeKotlin(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(combiningMarks, "")
            .lowercase()

    fun matches(track: TrackEntity, query: String): Boolean =
        matchesNormalized(track, normalize(query))

    fun matchesNormalized(track: TrackEntity, normalizedQuery: String): Boolean {
        if (normalizedQuery.isBlank()) return true
        return normalize(track.title).contains(normalizedQuery) ||
            normalize(track.artist).contains(normalizedQuery) ||
            normalize(track.album).contains(normalizedQuery) ||
            normalize(track.folderPath).contains(normalizedQuery)
    }
}
