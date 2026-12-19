package com.vinicius.pulsemp3.data

import java.text.Normalizer

object SearchNormalizer {
    private val combiningMarks = Regex("\\p{Mn}+")

    fun normalize(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(combiningMarks, "")
            .lowercase()

    fun matches(track: TrackEntity, query: String): Boolean =
        matchesNormalized(track, normalize(query))

    fun matchesNormalized(track: TrackEntity, normalizedQuery: String): Boolean {
        if (normalizedQuery.isBlank()) return true
        return track.title.containsNormalized(normalizedQuery) ||
            track.artist.containsNormalized(normalizedQuery) ||
            track.album.containsNormalized(normalizedQuery) ||
            track.folderPath.containsNormalized(normalizedQuery)
    }

    private fun String.containsNormalized(query: String): Boolean =
        normalize(this).contains(query)
}
