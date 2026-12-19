package com.vinicius.pulsemp3.playback

import android.app.Application
import android.content.ComponentName
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.vinicius.pulsemp3.data.MediaLibraryRepository
import com.vinicius.pulsemp3.data.PulseDatabase
import com.vinicius.pulsemp3.data.TrackEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlaybackViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MediaLibraryRepository(
        application,
        PulseDatabase.getInstance(application).trackDao()
    )

    val tracks = repository.tracks.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentTitle = MutableStateFlow("Nenhuma música")
    val currentTitle: StateFlow<String> = _currentTitle.asStateFlow()

    private val _currentArtist = MutableStateFlow("Escolha uma faixa da biblioteca")
    val currentArtist: StateFlow<String> = _currentArtist.asStateFlow()

    private val _scanMessage = MutableStateFlow("Toque em buscar músicas para começar.")
    val scanMessage: StateFlow<String> = _scanMessage.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private var controller: MediaController? = null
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
    }

    init {
        controllerFuture.addListener({
            runCatching { controllerFuture.get() }.onSuccess { mediaController ->
                controller = mediaController
                mediaController.addListener(playerListener)
                syncPlayerState()
            }.onFailure {
                _scanMessage.value = "Não foi possível iniciar o serviço de reprodução."
            }
        }, ContextCompat.getMainExecutor(application))

        viewModelScope.launch {
            while (true) {
                controller?.let { player ->
                    _positionMs.value = player.currentPosition.coerceAtLeast(0L)
                    updateDuration()
                }
                delay(250)
            }
        }
    }

    fun scanLibrary() {
        viewModelScope.launch {
            _scanMessage.value = "Procurando músicas no dispositivo..."
            runCatching { repository.scanAudioFiles() }
                .onSuccess { count ->
                    _scanMessage.value = if (count == 0) {
                        "Biblioteca atualizada. Nenhuma faixa nova encontrada."
                    } else {
                        "$count faixa(s) adicionada(s) ou atualizada(s)."
                    }
                }
                .onFailure { error ->
                    _scanMessage.value = error.message ?: "Falha ao ler a biblioteca."
                }
        }
    }

    fun playTrack(index: Int) {
        val player = controller ?: return
        val library = tracks.value
        if (library.isEmpty() || index !in library.indices) return

        player.setMediaItems(library.map(::toMediaItem), index, 0L)
        player.prepare()
        player.play()
        syncPlayerState()
    }

    fun togglePlayback() {
        controller?.let { player ->
            if (player.isPlaying) player.pause() else player.play()
            syncPlayerState()
        }
    }

    fun skipToNext() {
        controller?.let { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }
    }

    fun skipToPrevious() {
        controller?.let { if (it.hasPreviousMediaItem()) it.seekToPreviousMediaItem() }
    }

    fun seekTo(positionMs: Long) {
        val player = controller ?: return
        val duration = player.duration
        if (duration > 0L) player.seekTo(positionMs.coerceIn(0L, duration))
        _positionMs.value = player.currentPosition.coerceAtLeast(0L)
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
            updateDuration()
        }
    }

    override fun onCleared() {
        controller?.removeListener(playerListener)
        MediaController.releaseFuture(controllerFuture)
        controller = null
        super.onCleared()
    }
}
