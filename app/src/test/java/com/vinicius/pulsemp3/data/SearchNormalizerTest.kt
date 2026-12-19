package com.vinicius.pulsemp3.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchNormalizerTest {
    private val track = TrackEntity(
        mediaStoreId = 42L,
        contentUri = "content://media/42",
        title = "Coração de Aço",
        artist = "Música Brasileira",
        album = "Canções de São Paulo",
        albumId = 7L,
        durationMs = 180_000L,
        dateModifiedSeconds = 1L,
        sizeBytes = 1024L,
        mimeType = "audio/mpeg",
        folderPath = "Music/MPB"
    )

    @Test
    fun removesAccentsAndIgnoresCase() {
        assertTrue(SearchNormalizer.matches(track, "coracao"))
        assertTrue(SearchNormalizer.matches(track, "MUSICA BRASILEIRA"))
        assertTrue(SearchNormalizer.matches(track, "sao paulo"))
    }

    @Test
    fun searchesAcrossFolderAndAlbum() {
        assertTrue(SearchNormalizer.matches(track, "mpb"))
        assertTrue(SearchNormalizer.matches(track, "canções"))
    }

    @Test
    fun blankQueryMatchesEverythingAndUnknownQueryDoesNotMatch() {
        assertTrue(SearchNormalizer.matches(track, "   "))
        assertFalse(SearchNormalizer.matches(track, "rock inexistente"))
    }
}
