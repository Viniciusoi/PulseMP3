package com.vinicius.pulsemp3

import android.Manifest
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.JavascriptInterface
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.Crossfade
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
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
import androidx.compose.runtime.rememberUpdatedState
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
            PulseMp3WebApp(
                viewModel = playbackViewModel,
                onScanRequested = ::requestAudioPermission,
                onOpenPlayer = { },
                onBack = { }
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
    val currentTrack = remember(allTracks, currentTitle, currentArtist) {
        allTracks.firstOrNull { it.title == currentTitle && it.artist == currentArtist }
    }
    val currentAlbumId = currentTrack?.albumId ?: 0L
    val currentIsFavorite = currentTrack?.isFavorite == true
    val currentTrackId = currentTrack?.mediaStoreId
    val scanMessage by viewModel.scanMessage.collectAsState()
    val positionMs by viewModel.positionMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()
    val shuffleEnabled by viewModel.shuffleEnabled.collectAsState()
    val repeatMode by viewModel.repeatMode.collectAsState()
    val equalizerEnabled by viewModel.equalizerEnabled.collectAsState()
    val sleepTimerActive by viewModel.sleepTimerActive.collectAsState()
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var playlistName by remember { mutableStateOf("") }
    var showFullPlayer by remember { mutableStateOf(false) }

    PulseTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF100F1A)) {
            if (showFullPlayer) {
                FullNowPlayingScreen(
                    title = currentTitle,
                    artist = currentArtist,
                    albumId = currentAlbumId,
                    isFavorite = currentIsFavorite,
                    isPlaying = isPlaying,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    onBack = { showFullPlayer = false },
                    onSeek = viewModel::seekTo,
                    onPrevious = viewModel::skipToPrevious,
                    onToggle = viewModel::togglePlayback,
                    onNext = viewModel::skipToNext,
                    onShuffle = viewModel::toggleShuffle,
                    onRepeat = viewModel::cycleRepeatMode,
                    onEqualizer = viewModel::toggleEqualizer,
                    onTimer = { viewModel.startSleepTimer(30) },
                    onFavorite = { currentTrack?.let(viewModel::toggleFavorite) },
                    onQueue = { showFullPlayer = false }
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            when (activeTab) {
                                "Favoritas" -> "Favoritas"
                                "Álbuns" -> "Álbuns"
                                "Artistas" -> "Artistas"
                                "Pastas" -> "Pastas"
                                "Playlists" -> "Playlists"
                                else -> "Músicas"
                            },
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color(0xFFF4F3FA),
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = onScanRequested) {
                            Text("↻", color = Color(0xFF9D8CFF), style = MaterialTheme.typography.titleLarge)
                        }
                    }
                    Text("${allTracks.size} músicas no aparelho", color = Color(0xFFA9A7BD),
                        style = MaterialTheme.typography.bodySmall)

                    if (activeTab != "Playlists") {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = viewModel::setSearchQuery,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            placeholder = { Text("⌕  Buscar músicas, artistas, álbuns") },
                            shape = RoundedCornerShape(30.dp),
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFF1B1A29),
                                unfocusedContainerColor = Color(0xFF1B1A29),
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedPlaceholderColor = Color(0xFFA9A7BD),
                                unfocusedPlaceholderColor = Color(0xFFA9A7BD)
                            )
                        )
                    } else if (selectedPlaylistId == null) {
                        Button(onClick = { showCreatePlaylist = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("＋ Criar playlist")
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        items(listOf("Músicas", "Álbuns", "Artistas", "Pastas", "Favoritas", "Playlists")) { tab ->
                            val selected = activeTab == tab
                            Surface(
                                modifier = Modifier.height(40.dp).clickable { viewModel.selectTab(tab) },
                                shape = RoundedCornerShape(24.dp),
                                color = if (selected) Color(0xFF9D8CFF) else Color(0xFF1B1A29)
                            ) {
                                Text(tab, modifier = Modifier.padding(horizontal = 16.dp, vertical = 0.dp),
                                    color = if (selected) Color(0xFF171525) else Color(0xFFF4F3FA),
                                    fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (scanMessage.isNotBlank()) {
                        Text(scanMessage, style = MaterialTheme.typography.labelSmall, color = Color(0xFFAAA4BB))
                    }

                    when (activeTab) {
                        "Playlists" -> {
                            if (selectedPlaylistId == null) {
                                if (playlists.isEmpty()) {
                                    Text("Você ainda não criou playlists.", color = Color.White)
                                } else {
                                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(playlists, key = { it.id }) { playlist ->
                                            Card(modifier = Modifier.fillMaxWidth().clickable { viewModel.selectPlaylist(playlist.id) }) {
                                                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text(playlist.name, color = Color.White, modifier = Modifier.weight(1f))
                                                    TextButton(onClick = { viewModel.deletePlaylist(playlist.id) }) { Text("Excluir") }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { viewModel.clearSelectedPlaylist() }) { Text("← Voltar") }
                                        Text(playlists.firstOrNull { it.id == selectedPlaylistId }?.name ?: "Playlist",
                                            color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                    LazyColumn(modifier = Modifier.weight(1f)) {
                                        itemsIndexed(playlistTracks, key = { _, track -> track.mediaStoreId }) { index, track ->
                                            PlaylistTrackRow(track, { viewModel.playPlaylistTrack(index) },
                                                { viewModel.removeTrackFromPlaylist(selectedPlaylistId ?: 0L, track) })
                                        }
                                        item { Text("Adicionar da biblioteca", color = Color.White, modifier = Modifier.padding(12.dp)) }
                                        items(allTracks.filter { candidate -> playlistTracks.none { it.mediaStoreId == candidate.mediaStoreId } },
                                            key = { it.mediaStoreId }) { track ->
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(track.title, color = Color.White, modifier = Modifier.weight(1f))
                                                TextButton(onClick = { viewModel.addTrackToPlaylist(selectedPlaylistId ?: 0L, track) }) {
                                                    Text("＋")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        "Artistas", "Álbuns", "Pastas" -> {
                            if (selectedGroup == null) {
                                if (groupedItems.isEmpty()) {
                                    Text("Nenhum item encontrado.", color = Color.White)
                                } else {
                                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(groupedItems, key = { it }) { group ->
                                            Card(modifier = Modifier.fillMaxWidth().clickable { viewModel.selectGroup(group) }) {
                                                Text(group, modifier = Modifier.fillMaxWidth().padding(16.dp),
                                                    color = Color.White, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(modifier = Modifier.weight(1f)) {
                                    TextButton(onClick = { viewModel.clearSelectedGroup() }) { Text("← Voltar") }
                                    LibraryTrackList(tracks, playlists, Modifier.weight(1f), currentTrackId, viewModel::playTrack,
                                        viewModel::toggleFavorite) { playlist, track -> viewModel.addTrackToPlaylist(playlist.id, track) }
                                }
                            }
                        }
                        else -> {
                            if (tracks.isEmpty()) {
                                Text(if (allTracks.isEmpty()) "Toque em atualizar e permita o acesso aos áudios."
                                    else "Nenhuma faixa encontrada.", color = Color(0xFFA9A4B8))
                            } else {
                                LibraryTrackList(
                                    tracks = tracks,
                                    playlists = playlists,
                                    modifier = Modifier.weight(1f),
                                    currentTrackId = currentTrackId,
                                    onPlay = viewModel::playTrack,
                                    onFavorite = viewModel::toggleFavorite,
                                    onAddToPlaylist = { playlist, track -> viewModel.addTrackToPlaylist(playlist.id, track) }
                                )
                            }
                        }
                    }

                    if (activeTab == "Playlists" || activeTab == "Artistas" || activeTab == "Álbuns" || activeTab == "Pastas") {
                        Spacer(modifier = Modifier.weight(0.01f))
                    }
                    MiniPlayer(
                        title = currentTitle,
                        artist = currentArtist,
                        albumId = currentAlbumId,
                        isPlaying = isPlaying,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        onOpen = { showFullPlayer = true },
                        onToggle = viewModel::togglePlayback,
                        onNext = viewModel::skipToNext
                    )
                }
            }
        }
    }

    if (showCreatePlaylist) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            title = { Text("Nova playlist") },
            text = {
                OutlinedTextField(value = playlistName, onValueChange = { playlistName = it },
                    singleLine = true, label = { Text("Nome da playlist") })
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.createPlaylist(playlistName)
                    playlistName = ""
                    showCreatePlaylist = false
                }) { Text("Criar") }
            },
            dismissButton = { TextButton(onClick = { showCreatePlaylist = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun ArtworkPlaceholder(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(28.dp)
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(listOf(Color(0xFFB49AFF), Color(0xFF7558D6), Color(0xFF34216F))),
            shape
        ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.align(Alignment.TopEnd).size(150.dp)
                .background(Color.White.copy(alpha = 0.10f), RoundedCornerShape(100.dp))
        )
        Box(
            modifier = Modifier.align(Alignment.BottomStart).size(125.dp)
                .background(Color(0xFF21164F).copy(alpha = 0.45f), RoundedCornerShape(100.dp))
        )
        Text("♫", color = Color.White.copy(alpha = 0.92f), style = MaterialTheme.typography.displayLarge)
    }
}

@Composable
private fun MiniPlayer(
    title: String, artist: String, albumId: Long, isPlaying: Boolean, positionMs: Long, durationMs: Long,
    onOpen: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(68.dp).clickable(onClick = onOpen),
        shape = RoundedCornerShape(20.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color(0xFF24223A))
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 8.dp, top = 7.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (albumId > 0L) {
                    AsyncImage(model = Uri.parse("content://media/external/audio/albumart/$albumId"),
                        contentDescription = "Capa do álbum", modifier = Modifier.size(52.dp), contentScale = ContentScale.Crop)
                } else ArtworkPlaceholder(Modifier.size(52.dp), RoundedCornerShape(12.dp))
                Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(title.ifBlank { "PulseMP3" }, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(artist.ifBlank { "Escolha uma música" }, color = Color(0xFFB9B3C8),
                        style = MaterialTheme.typography.bodySmall, maxLines = 1)
                }
                Button(onClick = onToggle, modifier = Modifier.size(54.dp), shape = RoundedCornerShape(50),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color(0xFF9D8CFF))) {
                Text(if (isPlaying) "Ⅱ" else "▶", color = Color(0xFF171525), style = MaterialTheme.typography.titleLarge)
            }
                TextButton(onClick = onNext) { Text("▶|", color = Color.White) }
            }
            androidx.compose.material3.LinearProgressIndicator(
                progress = { if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(2.dp),
                color = Color(0xFF9D8CFF),
                trackColor = Color.Transparent
            )
        }
    }
}

@Composable
private fun FullNowPlayingScreen(
    title: String, artist: String, albumId: Long, isFavorite: Boolean, isPlaying: Boolean, positionMs: Long, durationMs: Long,
    shuffleEnabled: Boolean, repeatMode: Int,
    onBack: () -> Unit, onSeek: (Long) -> Unit, onPrevious: () -> Unit, onToggle: () -> Unit,
    onNext: () -> Unit, onShuffle: () -> Unit, onRepeat: () -> Unit, onEqualizer: () -> Unit,
    onTimer: () -> Unit, onFavorite: () -> Unit, onQueue: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF100F1A)).padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("⌄", color = Color.White, style = MaterialTheme.typography.headlineMedium) }
            Text("Tocando agora", color = Color(0xFFD7D1E2), fontWeight = FontWeight.SemiBold)
            Text("⋮", color = Color.White, style = MaterialTheme.typography.headlineMedium)
        }
        Crossfade(targetState = albumId, label = "album-art") { artworkId ->
            if (artworkId > 0L) AsyncImage(model = Uri.parse("content://media/external/audio/albumart/$artworkId"),
                contentDescription = "Capa de $title", modifier = Modifier.fillMaxWidth().aspectRatio(1f), contentScale = ContentScale.Crop)
            else ArtworkPlaceholder(Modifier.fillMaxWidth().aspectRatio(1f), RoundedCornerShape(28.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title.ifBlank { "Nenhuma música" }, color = Color(0xFFF4F3FA),
                    style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(artist, color = Color(0xFFA9A7BD), style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
            TextButton(onClick = onFavorite, modifier = Modifier.size(48.dp).semantics { contentDescription = "Favoritar música" }) {
                Text(if (isFavorite) "♥" else "♡", color = if (isFavorite) Color(0xFF9D8CFF) else Color(0xFFA9A7BD), style = MaterialTheme.typography.headlineMedium)
            }
        }
        Slider(
            value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat().coerceAtLeast(1f)),
            onValueChange = { onSeek(it.toLong()) },
            valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
            enabled = durationMs > 0L,
            colors = androidx.compose.material3.SliderDefaults.colors(
                thumbColor = Color(0xFFF4F3FA),
                activeTrackColor = Color(0xFF9D8CFF),
                inactiveTrackColor = Color(0xFF39364F)
            )
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(positionMs), color = Color(0xFFA9A7BD), style = MaterialTheme.typography.bodySmall)
            Text(formatTime(durationMs), color = Color(0xFFA9A7BD), style = MaterialTheme.typography.bodySmall)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onShuffle) { Text(if (shuffleEnabled) "🔀" else "⇄", color = Color(0xFFB49AFF)) }
            TextButton(onClick = onPrevious) { Text("|◀", color = Color.White, style = MaterialTheme.typography.headlineSmall) }
            Button(onClick = onToggle, shape = RoundedCornerShape(50), modifier = Modifier.size(76.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color(0xFFA58AFF))) {
                Text(if (isPlaying) "Ⅱ" else "▶", color = Color(0xFF171321), style = MaterialTheme.typography.headlineMedium)
            }
            TextButton(onClick = onNext) { Text("▶|", color = Color.White, style = MaterialTheme.typography.headlineSmall) }
            TextButton(onClick = onRepeat) { Text(if (repeatMode == 1) "↻¹" else "↻", color = Color(0xFFB49AFF)) }
        }
        Divider(color = Color(0xFF302B3C))
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = onEqualizer, modifier = Modifier.size(48.dp).semantics { contentDescription = "Equalizador" }) { Text("♬", color = Color(0xFFF4F3FA), style = MaterialTheme.typography.headlineMedium) }
            TextButton(onClick = onTimer, modifier = Modifier.size(48.dp).semantics { contentDescription = "Timer de desligamento" }) { Text("◷", color = Color(0xFFF4F3FA), style = MaterialTheme.typography.headlineMedium) }
            TextButton(onClick = onQueue, modifier = Modifier.size(48.dp).semantics { contentDescription = "Fila de reprodução" }) { Text("☷", color = Color(0xFFF4F3FA), style = MaterialTheme.typography.headlineMedium) }
        }
    }
}

@Composable
private fun LibraryTrackList(
    tracks: List<TrackEntity>,
    playlists: List<PlaylistEntity>,
    modifier: Modifier = Modifier,
    currentTrackId: Long? = null,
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
                isCurrent = track.mediaStoreId == currentTrackId,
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
    isCurrent: Boolean,
    playlists: List<PlaylistEntity>,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    onAddToPlaylist: (PlaylistEntity) -> Unit
) {
    var expanded by remember(track.mediaStoreId) { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onPlay),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color.Transparent)) {
      Row(
        modifier = Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (track.albumId > 0L) {
            AsyncImage(
                model = Uri.parse("content://media/external/audio/albumart/${track.albumId}"),
                contentDescription = "Capa de ${track.album}",
                modifier = Modifier.size(52.dp),
                contentScale = ContentScale.Crop
            )
        } else {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("♫", color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleLarge)
                }
            }
        }
        Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
            Text(track.title, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                color = if (isCurrent) Color(0xFF9D8CFF) else Color(0xFFF4F3FA))
            Text(
                "${track.artist} • ${track.album}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Text(formatTime(track.durationMs), color = Color(0xFFA9A7BD), style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(start = 8.dp))
        Box {
            TextButton(onClick = { expanded = true }) { Text("⋮", color = Color(0xFFA9A4B8)) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                if (playlists.isEmpty()) {
                    DropdownMenuItem(text = { Text("Crie uma playlist primeiro") }, onClick = { expanded = false })
                }
                DropdownMenuItem(
                    text = { Text(if (track.isFavorite) "Remover dos favoritos" else "Adicionar aos favoritos") },
                    onClick = { onFavorite(); expanded = false }
                )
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


@Composable
private fun PulseMp3WebApp(
    viewModel: PlaybackViewModel,
    onScanRequested: () -> Unit,
    onOpenPlayer: () -> Unit,
    onBack: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val allTracks by viewModel.tracks.collectAsState()
    val tracks by viewModel.visibleTracks.collectAsState()
    val tab by viewModel.activeTab.collectAsState()
    val title by viewModel.currentTitle.collectAsState()
    val artist by viewModel.currentArtist.collectAsState()
    val playing by viewModel.isPlaying.collectAsState()
    val position by viewModel.positionMs.collectAsState()
    val duration by viewModel.durationMs.collectAsState()
    val shuffle by viewModel.shuffleEnabled.collectAsState()
    val repeat by viewModel.repeatMode.collectAsState()
    val favorites = allTracks.firstOrNull { it.title == title && it.artist == artist }?.isFavorite == true
    val current = allTracks.firstOrNull { it.title == title && it.artist == artist }
    var webView by remember { mutableStateOf<WebView?>(null) }
    val json = stateJson(allTracks, tracks, tab, title, artist, playing, position, duration, shuffle, repeat, favorites)
    val latestJson by rememberUpdatedState(json)

    val bridge = remember(viewModel) {
        object {
            @JavascriptInterface fun ready() {
                val activeWebView = webView ?: return
                activeWebView.post {
                    activeWebView.evaluateJavascript("window.updatePulse && window.updatePulse($latestJson)", null)
                }
            }
            @JavascriptInterface fun scan() { (context as? android.app.Activity)?.runOnUiThread { onScanRequested() } }
            @JavascriptInterface fun search(value: String) { viewModel.setSearchQuery(value) }
            @JavascriptInterface fun tab(value: String) { viewModel.selectTab(value) }
            @JavascriptInterface fun play(index: Int) { viewModel.playTrack(index) }
            @JavascriptInterface fun toggle() { viewModel.togglePlayback() }
            @JavascriptInterface fun next() { viewModel.skipToNext() }
            @JavascriptInterface fun previous() { viewModel.skipToPrevious() }
            @JavascriptInterface fun seek(value: Int) { val d = viewModel.durationMs.value; viewModel.seekTo(d * value.coerceIn(0,1000) / 1000) }
            @JavascriptInterface fun shuffle() { viewModel.toggleShuffle() }
            @JavascriptInterface fun repeat() { viewModel.cycleRepeatMode() }
            @JavascriptInterface fun favorite() { val nowTitle = viewModel.currentTitle.value; val nowArtist = viewModel.currentArtist.value; viewModel.tracks.value.firstOrNull { it.title == nowTitle && it.artist == nowArtist }?.let(viewModel::toggleFavorite) }
            @JavascriptInterface fun equalizer() { viewModel.toggleEqualizer() }
            @JavascriptInterface fun timer() { viewModel.startSleepTimer(30) }
            @JavascriptInterface fun queue() {
                webView?.post { webView?.evaluateJavascript("window.showQueue && window.showQueue()", null) }
            }
            @JavascriptInterface fun openPlayer() {
                webView?.let { active -> active.post { active.loadUrl("file:///android_asset/player.html") } }
            }
            @JavascriptInterface fun back() {
                webView?.let { active -> active.post { active.loadUrl("file:///android_asset/library.html") } }
            }
        }
    }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = {
            WebView(it).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = true
                settings.allowContentAccess = true
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                overScrollMode = android.view.View.OVER_SCROLL_NEVER
                setBackgroundColor(android.graphics.Color.rgb(16,15,26))
                addJavascriptInterface(bridge, "Native")
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) {
                        super.onPageFinished(view, url)
                        // Always deliver the newest player/library state after each HTML screen loads.
                        view.evaluateJavascript(
                            "window.updatePulse && window.updatePulse($latestJson)",
                            null
                        )
                    }
                }
                webView = this
                loadUrl("file:///android_asset/library.html")
            }
        },
        update = { view ->
            webView = view
            view.evaluateJavascript("window.updatePulse && window.updatePulse($json)", null)
        }
    )
}

private fun stateJson(
    all: List<TrackEntity>, visible: List<TrackEntity>, tab: String, title: String, artist: String,
    playing: Boolean, position: Long, duration: Long, shuffle: Boolean, repeat: Int, favorite: Boolean
): String {
    val root = JSONObject()
    root.put("total", all.size)
    root.put("tab", tab)
    root.put("title", title)
    root.put("artist", artist)
    root.put("playing", playing)
    root.put("position", position)
    root.put("duration", duration)
    root.put("shuffle", shuffle)
    root.put("repeat", repeat)
    root.put("favorite", favorite)
    val current = all.firstOrNull { it.title == title && it.artist == artist }
    root.put("artwork", current?.albumId?.takeIf { it > 0L }?.let {
        "content://media/external/audio/albumart/$it"
    } ?: "")
    val list = JSONArray()
    visible.forEach { track ->
        list.put(JSONObject().put("title", track.title).put("artist", track.artist)
            .put("album", track.album).put("duration", track.durationMs)
            .put("id", track.mediaStoreId).put("favorite", track.isFavorite)
            .put("artwork", track.albumId.takeIf { it > 0L }?.let {
                "content://media/external/audio/albumart/$it"
            } ?: ""))
    }
    root.put("tracks", list)
    return root.toString()
}
