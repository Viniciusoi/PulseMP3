package com.vinicius.pulsemp3

import android.Manifest
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Divider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.vinicius.pulsemp3.data.LibraryScanWorker
import java.util.concurrent.TimeUnit
import com.vinicius.pulsemp3.data.PlaylistEntity
import com.vinicius.pulsemp3.data.TrackEntity
import com.vinicius.pulsemp3.playback.PlaybackViewModel
import com.vinicius.pulsemp3.ui.theme.PulseTheme
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.heightIn

class MainActivity : ComponentActivity() {
    private val playbackViewModel: PlaybackViewModel by viewModels()

    private val audioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                requestNotificationPermission()
                startLibrarySync()
            } else playbackViewModel.permissionDenied()
        }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PulseMp3App(
                viewModel = playbackViewModel,
                onScanRequested = ::requestAudioPermission
            )
        }
    }

    private fun startLibrarySync() {
        val request = PeriodicWorkRequestBuilder<LibraryScanWorker>(12, TimeUnit.HOURS).build()
        WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork(
            "pulsemp3-library-sync",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
        playbackViewModel.scanLibrary()
    }

    private fun requestAudioPermission() {
        val permission = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            requestNotificationPermission()
            startLibrarySync()
        } else {
            audioPermissionLauncher.launch(permission)
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
private fun PulseMp3App(
    viewModel: PlaybackViewModel,
    onScanRequested: () -> Unit
) {
    val allTracks by viewModel.tracks.collectAsState()
    val tracks by viewModel.visibleTracks.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val groupedItems by viewModel.groupedItems.collectAsState()
    val selectedGroup by viewModel.selectedGroup.collectAsState()
    val playlistTracks by viewModel.selectedPlaylistTracks.collectAsState()
    val selectedPlaylistId by viewModel.selectedPlaylistId.collectAsState()
    val activeTab by viewModel.activeTab.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val currentTitle by viewModel.currentTitle.collectAsState()
    val currentArtist by viewModel.currentArtist.collectAsState()
    val scanMessage by viewModel.scanMessage.collectAsState()
    val positionMs by viewModel.positionMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()
    val shuffleEnabled by viewModel.shuffleEnabled.collectAsState()
    val repeatMode by viewModel.repeatMode.collectAsState()
    val equalizerEnabled by viewModel.equalizerEnabled.collectAsState()
    val sleepTimerActive by viewModel.sleepTimerActive.collectAsState()
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var playlistName by remember { mutableStateOf("") }

    PulseTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("PulseMP3", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("SUA BIBLIOTECA OFFLINE", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = onScanRequested) { Text("↻ Atualizar") }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Músicas", "Artistas", "Álbuns", "Pastas", "Favoritas", "Playlists")) { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { viewModel.selectTab(tab) },
                            label = { Text(tab) }
                        )
                    }
                }

                if (activeTab != "Playlists") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = viewModel::setSearchQuery,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Buscar música, artista ou álbum") }
                    )
                } else if (selectedPlaylistId == null) {
                    Button(onClick = { showCreatePlaylist = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("＋ Criar playlist")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        when (activeTab) {
                            "Músicas" -> "Sua coleção"
                            "Favoritas" -> "Suas favoritas"
                            "Artistas" -> "Artistas"
                            "Álbuns" -> "Álbuns"
                            "Pastas" -> "Pastas"
                            else -> "Playlists"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text("${allTracks.size} faixas", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (scanMessage.isNotBlank()) {
                    Text(scanMessage, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                when (activeTab) {
                    "Playlists" -> {
                        if (selectedPlaylistId == null) {
                            if (playlists.isEmpty()) {
                                Text("Você ainda não criou playlists.")
                            } else {
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(playlists, key = { it.id }) { playlist ->
                                        Card(modifier = Modifier.fillMaxWidth().clickable {
                                            viewModel.selectPlaylist(playlist.id)
                                        }) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(playlist.name, fontWeight = FontWeight.SemiBold)
                                                    Text("Abrir playlist", style = MaterialTheme.typography.bodySmall)
                                                }
                                                TextButton(onClick = { viewModel.deletePlaylist(playlist.id) }) {
                                                    Text("Excluir")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            val selected = playlists.firstOrNull { it.id == selectedPlaylistId }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { viewModel.clearSelectedPlaylist() }) { Text("← Voltar") }
                                Text(selected?.name ?: "Playlist", fontWeight = FontWeight.Bold)
                            }
                            Text("Faixas na playlist", style = MaterialTheme.typography.titleSmall)
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                itemsIndexed(playlistTracks, key = { _, track -> track.mediaStoreId }) { index, track ->
                                    PlaylistTrackRow(
                                        track = track,
                                        onPlay = { viewModel.playPlaylistTrack(index) },
                                        onRemove = { viewModel.removeTrackFromPlaylist(selectedPlaylistId ?: 0L, track) }
                                    )
                                }
                                item {
                                    Divider()
                                    Text("Adicionar da biblioteca", style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.padding(vertical = 8.dp))
                                }
                                items(allTracks.filter { candidate ->
                                    playlistTracks.none { it.mediaStoreId == candidate.mediaStoreId }
                                }, key = { it.mediaStoreId }) { track ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(track.title, maxLines = 1)
                                            Text(track.artist, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                        }
                                        TextButton(onClick = {
                                            viewModel.addTrackToPlaylist(selectedPlaylistId ?: 0L, track)
                                        }) { Text("＋ Adicionar") }
                                    }
                                }
                            }
                        }
                    }
                    "Artistas", "Álbuns", "Pastas" -> {
                        if (selectedGroup == null) {
                            if (groupedItems.isEmpty()) {
                                Text("Nenhum item encontrado nesta categoria.")
                            } else {
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(groupedItems, key = { it }) { group ->
                                        Card(
                                            modifier = Modifier.fillMaxWidth().clickable {
                                                viewModel.selectGroup(group)
                                            }
                                        ) {
                                            Text(
                                                group,
                                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { viewModel.clearSelectedGroup() }) { Text("← Voltar") }
                                Text(selectedGroup ?: "", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            if (tracks.isEmpty()) Text("Nenhuma faixa nesta categoria.")
                            else LibraryTrackList(
                                tracks = tracks,
                                playlists = playlists,
                                modifier = Modifier.weight(1f),
                                onPlay = viewModel::playTrack,
                                onFavorite = viewModel::toggleFavorite,
                                onAddToPlaylist = { playlist, track -> viewModel.addTrackToPlaylist(playlist.id, track) }
                            )
                        }
                    }
                    else -> {
                        if (tracks.isEmpty()) {
                            Text(
                                if (allTracks.isEmpty()) "Toque em Atualizar e permita o acesso aos áudios para carregar sua biblioteca."
                                else "Nenhuma faixa encontrada."
                            )
                        } else {
                            LibraryTrackList(
                                tracks = tracks,
                                playlists = playlists,
                                modifier = Modifier.weight(1f),
                                onPlay = viewModel::playTrack,
                                onFavorite = viewModel::toggleFavorite,
                                onAddToPlaylist = { playlist, track -> viewModel.addTrackToPlaylist(playlist.id, track) }
                            )
                        }
                    }
                }

                PlayerPanel(
                    title = currentTitle,
                    artist = currentArtist,
                    isPlaying = isPlaying,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    equalizerEnabled = equalizerEnabled,
                    sleepTimerActive = sleepTimerActive,
                    onSeek = viewModel::seekTo,
                    onPrevious = viewModel::skipToPrevious,
                    onToggle = viewModel::togglePlayback,
                    onNext = viewModel::skipToNext,
                    onShuffle = viewModel::toggleShuffle,
                    onRepeat = viewModel::cycleRepeatMode,
                    onEqualizer = viewModel::toggleEqualizer,
                    onTimer = { viewModel.startSleepTimer(30) },
                    onCancelTimer = viewModel::cancelSleepTimer
                )
            }
        }
    }

    if (showCreatePlaylist) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            title = { Text("Nova playlist") },
            text = {
                OutlinedTextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    singleLine = true,
                    label = { Text("Nome da playlist") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.createPlaylist(playlistName)
                    playlistName = ""
                    showCreatePlaylist = false
                }) { Text("Criar") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylist = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun LibraryTrackList(
    tracks: List<TrackEntity>,
    playlists: List<PlaylistEntity>,
    modifier: Modifier = Modifier,
    onPlay: (Int) -> Unit,
    onFavorite: (TrackEntity) -> Unit,
    onAddToPlaylist: (PlaylistEntity, TrackEntity) -> Unit
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        itemsIndexed(tracks, key = { _, track -> track.mediaStoreId }) { index, track ->
            TrackRow(
                track = track,
                playlists = playlists,
                onPlay = { onPlay(index) },
                onFavorite = { onFavorite(track) },
                onAddToPlaylist = { playlist -> onAddToPlaylist(playlist, track) }
            )
        }
    }
}

@Composable
private fun TrackRow(
    track: TrackEntity,
    playlists: List<PlaylistEntity>,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    onAddToPlaylist: (PlaylistEntity) -> Unit
) {
    var expanded by remember(track.mediaStoreId) { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onPlay)) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (track.albumId > 0L) {
            AsyncImage(
                model = Uri.parse("content://media/external/audio/albumart/${track.albumId}"),
                contentDescription = "Capa de ${track.album}",
                modifier = Modifier.size(48.dp),
                contentScale = ContentScale.Crop
            )
        } else {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("♫", color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleLarge)
                }
            }
        }
        Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
            Text(track.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Text(
                "${track.artist} • ${track.album}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        TextButton(onClick = onFavorite) { Text(if (track.isFavorite) "♥" else "♡") }
        Box {
            TextButton(onClick = { expanded = true }) { Text("＋") }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                if (playlists.isEmpty()) {
                    DropdownMenuItem(text = { Text("Crie uma playlist primeiro") }, onClick = { expanded = false })
                }
                playlists.forEach { playlist ->
                    DropdownMenuItem(
                        text = { Text(playlist.name) },
                        onClick = { onAddToPlaylist(playlist); expanded = false }
                    )
                }
            }
        }
      }
    }
}

@Composable
private fun PlaylistTrackRow(track: TrackEntity, onPlay: () -> Unit, onRemove: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onPlay).padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (track.albumId > 0L) {
            AsyncImage(
                model = Uri.parse("content://media/external/audio/albumart/${track.albumId}"),
                contentDescription = "Capa de ${track.album}",
                modifier = Modifier.size(42.dp),
                contentScale = ContentScale.Crop
            )
        } else {
            Surface(
                modifier = Modifier.size(42.dp),
                shape = RoundedCornerShape(9.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("♫", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
            Text(track.title, maxLines = 1)
            Text(track.artist, style = MaterialTheme.typography.bodySmall)
        }
        TextButton(onClick = onRemove) { Text("Remover") }
    }
}

@Composable
private fun PlayerPanel(
    title: String,
    artist: String,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    equalizerEnabled: Boolean,
    sleepTimerActive: Boolean,
    onSeek: (Long) -> Unit,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onEqualizer: () -> Unit,
    onTimer: () -> Unit,
    onCancelTimer: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("TOCANDO AGORA", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(title.ifBlank { "Escolha uma música" }, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(artist.ifBlank { "Sua próxima faixa começa aqui" },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1)
            Slider(
                value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat().coerceAtLeast(1f)),
                onValueChange = { onSeek(it.toLong()) },
                valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                enabled = durationMs > 0L
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(positionMs), style = MaterialTheme.typography.labelSmall)
                Text(formatTime(durationMs), style = MaterialTheme.typography.labelSmall)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onShuffle) { Text(if (shuffleEnabled) "🔀 ON" else "🔀") }
                TextButton(onClick = onPrevious) { Text("|◀") }
                Button(onClick = onToggle) { Text(if (isPlaying) "Pausar" else "Reproduzir") }
                TextButton(onClick = onNext) { Text("▶|") }
                TextButton(onClick = onRepeat) {
                    Text(when (repeatMode) {
                        1 -> "↻¹"
                        2 -> "↻"
                        else -> "↻"
                    })
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onEqualizer) { Text(if (equalizerEnabled) "EQ ligado" else "Equalizador") }
                TextButton(onClick = if (sleepTimerActive) onCancelTimer else onTimer) {
                    Text(if (sleepTimerActive) "Cancelar timer" else "Timer 30 min")
                }
            }
        }
    }
}

private fun formatTime(timeMs: Long): String {
    val totalSeconds = timeMs.coerceAtLeast(0L) / 1000L
    return "%d:%02d".format(totalSeconds / 60L, totalSeconds % 60L)
}
