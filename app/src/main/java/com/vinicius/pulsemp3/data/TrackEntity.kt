package com.vinicius.pulsemp3.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tracks",
    indices = [Index("title"), Index("artist"), Index("albumId")]
)
data class TrackEntity(
    @PrimaryKey val mediaStoreId: Long,
    val contentUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val dateModifiedSeconds: Long,
    val sizeBytes: Long,
    val mimeType: String,
    val folderPath: String,
    @ColumnInfo(defaultValue = "0") val isFavorite: Boolean = false
)
