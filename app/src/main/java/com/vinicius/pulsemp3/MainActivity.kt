package com.vinicius.pulsemp3

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.vinicius.pulsemp3.data.TrackEntity
import com.vinicius.pulsemp3.playback.PlaybackViewModel

class MainActivity : ComponentActivity() {
    private val playbackViewModel: PlaybackViewModel by viewModels()

    private val audioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) playbackViewModel.scanLibrary()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PulseMp3App(
                viewModel = playbackViewModel,
                onScanRequested = ::requestAudioPermission
            )
        }
    }

    private fun requestAudioPermission() {
        val permission = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            playbackViewModel.scanLibrary()
        } else {
            audioPermissionLauncher.launch(permission)
        }
    }
}

@Composable
private fun PulseMp3App(
    viewModel: PlaybackViewModel,
    onScanRequested: () -> Unit
) {
    val tracks by viewModel.tracks.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val currentTitle by viewModel.currentTitle.collectAsState()
    val currentArtist by viewModel.currentArtist.collectAsState()
    val scanMessage by viewModel.scanMessage.collectAsState()
    val positionMs by viewModel.positionMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()

    MaterialTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("PulseMP3", style = MaterialTheme.typography.headlineLarge)
                Text("Sua música, offline.", style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onScanRequested, modifier = Modifier.fillMaxWidth()) {
                    Text("Buscar músicas no dispositivo")
                }
                Text(scanMessage, style = MaterialTheme.typography.bodySmall)
                Text("Biblioteca • ${tracks.size} faixa(s)", style = MaterialTheme.typography.titleMedium)

                if (tracks.isEmpty()) {
                    Text("Nenhuma música carregada. Permita o acesso aos áudios e faça uma busca.")
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(tracks, key = { _, track -> track.mediaStoreId }) { index, track ->
                            TrackRow(track = track, onClick = { viewModel.playTrack(index) })
                        }
                    }
                }

                Divider()
                Text(currentTitle, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(currentArtist, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                Slider(
                    value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat().coerceAtLeast(1f)),
                    onValueChange = { viewModel.seekTo(it.toLong()) },
                    valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                    enabled = durationMs > 0L
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatTime(positionMs), style = MaterialTheme.typography.labelSmall)
                    Text(formatTime(durationMs), style = MaterialTheme.typography.labelSmall)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(onClick = viewModel::skipToPrevious) { Text("Anterior") }
                    Button(
                        onClick = viewModel::togglePlayback,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Text(if (isPlaying) "Pausar" else "Reproduzir")
                    }
                    Button(onClick = viewModel::skipToNext) { Text("Próxima") }
                }
            }
        }
    }
}

@Composable
private fun TrackRow(track: TrackEntity, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp)
    ) {
        Text(track.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
        Text(
            "${track.artist} • ${track.album}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

private fun formatTime(timeMs: Long): String {
    val totalSeconds = (timeMs.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}
