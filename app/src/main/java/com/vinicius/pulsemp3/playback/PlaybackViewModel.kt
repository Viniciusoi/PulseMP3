package com.vinicius.pulsemp3.playback

import android.app.Application
import android.content.Context
import android.net.Uri
import android.content.ComponentName
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.vinicius.pulsemp3.data.MediaLibraryRepository
import com.vinicius.pulsemp3.data.SearchNormalizer
import com.vinicius.pulsemp3.data.PlaylistDao
import com.vinicius.pulsemp3.data.PlaylistEntity
import com.vinicius.pulsemp3.data.PlaylistTrackCrossRef
import com.vinicius.pulsemp3.data.PulseDatabase
import com.vinicius.pulsemp3.data.TrackDao
import com.vinicius.pulsemp3.data.TrackEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Context.playbackStateStore by preferencesDataStore(name = "playback_state")
private val LAST_TRACK_ID = longPreferencesKey("last_track_id")
private val LAST_POSITION_MS = longPreferencesKey("last_position_ms")

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackViewModel(application: Application) : AndroidViewModel(application) {
    private val database = PulseDatabase.getInstance(application)
    private val trackDao: TrackDao = database.trackDao()
    private val playlistDao: PlaylistDao = database.playlistDao()
    private val repository = MediaLibraryRepository(application, trackDao)

    val tracks = repository.tracks.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )
    val favorites = trackDao.observeFavorites().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )
    val playlists = playlistDao.observePlaylists().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeTab = MutableStateFlow("Músicas")
    val activeTab: StateFlow<String> = _activeTab.asStateFlow()
    private val _selectedGroup = MutableStateFlow<String?>(null)
    val selectedGroup: StateFlow<String?> = _selectedGroup.asStateFlow()

    val groupedItems = combine(tracks, activeTab) { all, tab ->
        when (tab) {
            "Artistas" -> all.map { it.artist }.distinct().sorted()
            "Álbuns" -> all.map { it.album }.distinct().sorted()
            "Pastas" -> all.map { it.folderPath.ifBlank { "Pasta desconhecida" } }.distinct().sorted()
            else -> emptyList()
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val visibleTracks = combine(tracks, favorites, searchQuery.debounce(220).distinctUntilChanged(), activeTab, selectedGroup) { all, liked, query, tab, group ->
        val source = if (tab == "Favoritas") liked else all
        val grouped = when (tab) {
            "Artistas" -> source.filter { it.artist == group }
            "Álbuns" -> source.filter { it.album == group }
            "Pastas" -> source.filter { (it.folderPath.ifBlank { "Pasta desconhecida" }) == group }
            else -> source
        }
        val normalizedQuery = SearchNormalizer.normalize(query)
        if (normalizedQuery.isBlank()) grouped else grouped.filter { track ->
            SearchNormalizer.matchesNormalized(track, normalizedQuery)
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedPlaylistId = MutableStateFlow<Long?>(null)
    val selectedPlaylistId: StateFlow<Long?> = _selectedPlaylistId.asStateFlow()
    val selectedPlaylistTracks = selectedPlaylistId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else playlistDao.observePlaylistTracks(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying = _isPlaying.asStateFlow()
    private val _currentTitle = MutableStateFlow("Nenhuma música")
    val currentTitle = _currentTitle.asStateFlow()
    private val _currentArtist = MutableStateFlow("Escolha uma faixa da biblioteca")
    val currentArtist = _currentArtist.asStateFlow()
    private val _scanMessage = MutableStateFlow("Toque em buscar músicas para começar.")
    val scanMessage = _scanMessage.asStateFlow()
    private val _positionMs = MutableStateFlow(0L)
    val positionMs = _positionMs.asStateFlow()
    private val _durationMs = MutableStateFlow(0L)
    val durationMs = _durationMs.asStateFlow()
    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled = _shuffleEnabled.asStateFlow()
    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode = _repeatMode.asStateFlow()
    private val _equalizerEnabled = MutableStateFlow(false)
    val equalizerEnabled = _equalizerEnabled.asStateFlow()
    private val _sleepTimerActive = MutableStateFlow(false)
    val sleepTimerActive = _sleepTimerActive.asStateFlow()

    private var controller: MediaController? = null
    private var sleepJob: Job? = null
    private val controllerFuture = MediaController.Builder(
        application,
        SessionToken(application, ComponentName(application, PlaybackService::class.java))
    ).buildAsync()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            _currentTitle.value = mediaItem?.mediaMetadata?.title?.toString() ?: "Nenhuma música"
            _currentArtist.value = mediaItem?.mediaMetadata?.artist?.toString() ?: ""
            updateDuration()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            updateDuration()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _shuffleEnabled.value = shuffleModeEnabled
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _repeatMode.value = repeatMode
        }
    }

    init {
        controllerFuture.addListener({
            runCatching { controllerFuture.get() }.onSuccess { mediaController ->
                controller = mediaController
                mediaController.addListener(playerListener)
                syncPlayerState()
                _equalizerEnabled.value = PlaybackService.isEqualizerEnabled()
            }.onFailure {
                _scanMessage.value = "Não foi possível iniciar o serviço de reprodução."
            }
        }, ContextCompat.getMainExecutor(application))

        viewModelScope.launch {
            var lastSaveTime = 0L
            while (true) {
                val activePlayer = controller
                if (activePlayer != null && activePlayer.isPlaying) {
                    val currentPosition = activePlayer.currentPosition.coerceAtLeast(0L)
                    if (_positionMs.value != currentPosition) _positionMs.value = currentPosition
                    updateDuration()
                    val now = System.currentTimeMillis()
                    val trackId = activePlayer.currentMediaItem?.mediaId?.toLongOrNull()
                    if (trackId != null && now - lastSaveTime >= 10_000L) {
                        getApplication<Application>().playbackStateStore.edit { preferences ->
                            preferences[LAST_TRACK_ID] = trackId
                            preferences[LAST_POSITION_MS] = activePlayer.currentPosition.coerceAtLeast(0L)
                        }
                        lastSaveTime = now
                    }
                }
                delay(if (activePlayer?.isPlaying == true) 500L else 1_500L)
            }
        }
    }

    private suspend fun restorePlaybackState() {
        val app = getApplication<Application>()
        val saved = app.playbackStateStore.data.first()
        val trackId = saved[LAST_TRACK_ID] ?: return
        val position = saved[LAST_POSITION_MS] ?: 0L
        val library = trackDao.getAll()
        val index = library.indexOfFirst { it.mediaStoreId == trackId }
        val player = controller ?: return
        if (index >= 0) {
            player.setMediaItems(library.map(::toMediaItem), index, position)
            player.prepare()
            syncPlayerState()
        }
    }

    fun permissionDenied() { _scanMessage.value = "Permissão de áudio negada. Autorize nas configurações para listar suas músicas." }

    fun setSearchQuery(value: String) { _searchQuery.value = value }
    fun selectTab(value: String) { _activeTab.value = value; _selectedGroup.value = null; _searchQuery.value = "" }
    fun selectGroup(value: String) { _selectedGroup.value = value }
    fun clearSelectedGroup() { _selectedGroup.value = null }

    fun scanLibrary() {
        viewModelScope.launch {
            _scanMessage.value = "Procurando músicas no dispositivo..."
            runCatching { repository.scanAudioFiles() }
                .onSuccess { count ->
                    _scanMessage.value = "Biblioteca atualizada: $count faixa(s) encontrada(s)."
                    runCatching { restorePlaybackState() }
                }
                .onFailure { error -> _scanMessage.value = error.message ?: "Falha ao ler a biblioteca." }
        }
    }

    fun playTrack(index: Int) {
        val library = visibleTracks.value
        if (library.isEmpty() || index !in library.indices) return
        viewModelScope.launch(Dispatchers.Default) {
            val mediaItems = library.map(::toMediaItem)
            withContext(Dispatchers.Main.immediate) {
                val player = controller ?: return@withContext
                player.setMediaItems(mediaItems, index, 0L)
                player.prepare()
                player.play()
                syncPlayerState()
            }
        }
    }

    fun playPlaylistTrack(index: Int) {
        val library = selectedPlaylistTracks.value
        if (library.isEmpty() || index !in library.indices) return
        viewModelScope.launch(Dispatchers.Default) {
            val mediaItems = library.map(::toMediaItem)
            withContext(Dispatchers.Main.immediate) {
                val player = controller ?: return@withContext
                player.setMediaItems(mediaItems, index, 0L)
                player.prepare()
                player.play()
                syncPlayerState()
            }
        }
    }

    fun togglePlayback() {
        controller?.let { if (it.isPlaying) it.pause() else it.play(); syncPlayerState() }
    }

    fun skipToNext() {
        controller?.let { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }
    }

    fun skipToPrevious() {
        controller?.let {
            if (it.currentPosition > 3_000L) it.seekTo(0L)
            else if (it.hasPreviousMediaItem()) it.seekToPreviousMediaItem()
        }
    }

    fun seekTo(positionMs: Long) {
        val player = controller ?: return
        val duration = player.duration
        if (duration > 0L) player.seekTo(positionMs.coerceIn(0L, duration))
        _positionMs.value = player.currentPosition.coerceAtLeast(0L)
    }

    fun toggleShuffle() {
        controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun cycleRepeatMode() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun toggleFavorite(track: TrackEntity) {
        viewModelScope.launch { trackDao.setFavorite(track.mediaStoreId, !track.isFavorite) }
    }

    fun createPlaylist(name: String) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            val id = playlistDao.createPlaylist(PlaylistEntity(name = cleanName))
            _selectedPlaylistId.value = id
            _activeTab.value = "Playlists"
        }
    }

    fun selectPlaylist(id: Long) { _selectedPlaylistId.value = id }
    fun clearSelectedPlaylist() { _selectedPlaylistId.value = null }

    fun addTrackToPlaylist(playlistId: Long, track: TrackEntity) {
        viewModelScope.launch {
            playlistDao.addTrack(PlaylistTrackCrossRef(playlistId, track.mediaStoreId))
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, track: TrackEntity) {
        viewModelScope.launch { playlistDao.removeTrack(playlistId, track.mediaStoreId) }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch {
            playlistDao.deletePlaylist(id)
            if (_selectedPlaylistId.value == id) _selectedPlaylistId.value = null
        }
    }

    fun toggleEqualizer() {
        val next = !_equalizerEnabled.value
        if (PlaybackService.setEqualizerEnabled(next)) {
            _equalizerEnabled.value = next
        } else {
            _scanMessage.value = "Equalizador não disponível neste aparelho."
        }
    }

    fun startSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        _sleepTimerActive.value = true
        sleepJob = viewModelScope.launch {
            delay(minutes.coerceAtLeast(1) * 60_000L)
            controller?.pause()
            _sleepTimerActive.value = false
        }
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        _sleepTimerActive.value = false
    }

    private fun toMediaItem(track: TrackEntity): MediaItem =
        MediaItem.Builder()
            .setMediaId(track.mediaStoreId.toString())
            .setUri(track.contentUri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setAlbumTitle(track.album)
                    .apply {
                        if (track.albumId > 0L) {
                            setArtworkUri(Uri.parse("content://media/external/audio/albumart/${track.albumId}"))
                        }
                    }
                    .build()
            )
            .build()

    private fun updateDuration() {
        _durationMs.value = controller?.duration?.takeIf { it > 0L } ?: 0L
    }

    private fun syncPlayerState() {
        controller?.let { player ->
            _isPlaying.value = player.isPlaying
            _currentTitle.value = player.mediaMetadata.title?.toString() ?: "Nenhuma música"
            _currentArtist.value = player.mediaMetadata.artist?.toString() ?: ""
            _positionMs.value = player.currentPosition.coerceAtLeast(0L)
            _shuffleEnabled.value = player.shuffleModeEnabled
            _repeatMode.value = player.repeatMode
            updateDuration()
        }
    }

    override fun onCleared() {
        controller?.removeListener(playerListener)
        MediaController.releaseFuture(controllerFuture)
        sleepJob?.cancel()
        controller = null
        super.onCleared()
    }
}
