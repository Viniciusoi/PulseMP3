package com.vinicius.pulsemp3.data

import com.vinicius.pulsemp3.RustBridge
import java.text.Normalizer

object SearchNormalizer {
    private val combiningMarks = Regex("\\p{Mn}+")
    private val cache = object : LinkedHashMap<String, String>(512, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > 512
    }

    fun normalize(value: String): String = synchronized(cache) {
        cache[value] ?: (RustBridge.normalizeOrNull(value) ?: normalizeKotlin(value))
            .also { cache[value] = it }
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
