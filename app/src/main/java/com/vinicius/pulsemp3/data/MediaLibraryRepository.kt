package com.vinicius.pulsemp3.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

private val Context.scanPreferences by preferencesDataStore(name = "library_scan")
private val LAST_SCAN_KEY = longPreferencesKey("last_scan_seconds")
private const val MIN_TRACK_DURATION_MS = 80_000L

class MediaLibraryRepository(
    private val context: Context,
    private val trackDao: TrackDao
) {
    val tracks: Flow<List<TrackEntity>> = trackDao.observeAll()

    fun searchTracks(query: String): Flow<List<TrackEntity>> = tracks.map { allTracks ->
        val normalizedQuery = normalizeSearchText(query)
        if (normalizedQuery.isBlank()) allTracks else allTracks.filter { track ->
            listOf(track.title, track.artist, track.album, track.folderPath)
                .any { normalizeSearchText(it).contains(normalizedQuery) }
        }
    }

    private fun normalizeSearchText(value: String): String =
        java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
            .lowercase()

    fun lastScanTime(): Flow<Long> =
        context.scanPreferences.data.map { preferences ->
            preferences[LAST_SCAN_KEY] ?: 0L
        }

    suspend fun scanAudioFiles(): Int = withContext(Dispatchers.IO) {
        checkAudioPermission()

        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection += MediaStore.MediaColumns.RELATIVE_PATH
        } else {
            projection += MediaStore.MediaColumns.DATA
        }

        val favoriteIds = trackDao.getFavoriteIds().toSet()
        val found = mutableListOf<TrackEntity>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val cursor = context.contentResolver.query(
            collection,
            projection.toTypedArray(),
            "${MediaStore.Audio.Media.DURATION} > ?",
            arrayOf(MIN_TRACK_DURATION_MS.toString()),
            "${MediaStore.Audio.Media.DATE_MODIFIED} ASC"
        ) ?: error("Não foi possível consultar os arquivos de áudio.")
        cursor.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.longValue(MediaStore.Audio.Media._ID)
                val title = cursor.stringValue(MediaStore.Audio.Media.TITLE)
                    .ifBlank { cursor.stringValue(MediaStore.MediaColumns.DISPLAY_NAME) }
                if (title.isBlank()) continue

                val folderPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.stringValue(MediaStore.MediaColumns.RELATIVE_PATH)
                } else {
                    cursor.stringValue(MediaStore.MediaColumns.DATA)
                        .let { path -> if (path.isBlank()) "" else File(path).parent.orEmpty() }
                }

                found += TrackEntity(
                    mediaStoreId = id,
                    contentUri = ContentUris.withAppendedId(collection, id).toString(),
                    title = title,
                    artist = cursor.stringValue(MediaStore.Audio.Media.ARTIST)
                        .ifBlank { "Artista desconhecido" },
                    album = cursor.stringValue(MediaStore.Audio.Media.ALBUM)
                        .ifBlank { "Álbum desconhecido" },
                    albumId = cursor.longValue(MediaStore.Audio.Media.ALBUM_ID),
                    durationMs = cursor.longValue(MediaStore.Audio.Media.DURATION),
                    dateModifiedSeconds = cursor.longValue(MediaStore.Audio.Media.DATE_MODIFIED),
                    sizeBytes = cursor.longValue(MediaStore.Audio.Media.SIZE),
                    mimeType = cursor.stringValue(MediaStore.Audio.Media.MIME_TYPE),
                    folderPath = folderPath,
                    isFavorite = id in favoriteIds
                )
            }
        }

        if (found.isNotEmpty()) {
            trackDao.upsertAll(found)
            trackDao.deleteMissing(found.map { it.mediaStoreId })
        } else {
            trackDao.clearAll()
        }
        context.scanPreferences.edit { preferences ->
            preferences[LAST_SCAN_KEY] = System.currentTimeMillis() / 1000L
        }
        found.size
    }

    private fun checkAudioPermission() {
        val permission = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        check(
            ContextCompat.checkSelfPermission(context, permission) ==
                PackageManager.PERMISSION_GRANTED
        ) {
            "Permissão para acessar arquivos de áudio não concedida."
        }
    }

    private fun Cursor.stringValue(column: String): String {
        val index = getColumnIndex(column)
        return if (index >= 0 && !isNull(index)) getString(index).orEmpty() else ""
    }

    private fun Cursor.longValue(column: String): Long {
        val index = getColumnIndex(column)
        return if (index >= 0 && !isNull(index)) getLong(index) else 0L
    }
}
