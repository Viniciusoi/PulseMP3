package com.vinicius.pulsemp3.data

import java.text.Normalizer

object SearchNormalizer {
    fun normalize(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
            .lowercase()

    fun matches(track: TrackEntity, query: String): Boolean {
        val normalizedQuery = normalize(query)
        if (normalizedQuery.isBlank()) return true
        return listOf(track.title, track.artist, track.album, track.folderPath)
            .any { normalize(it).contains(normalizedQuery) }
    }
}
