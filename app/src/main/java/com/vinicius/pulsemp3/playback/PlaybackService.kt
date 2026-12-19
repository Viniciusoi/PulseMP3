package com.vinicius.pulsemp3.playback

import android.app.PendingIntent
import android.content.Intent
import android.media.audiofx.Equalizer
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.vinicius.pulsemp3.MainActivity

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private var equalizer: Equalizer? = null

    override fun onCreate() {
        super.onCreate()
        val exoPlayer = ExoPlayer.Builder(this).build()
        player = exoPlayer
        activeService = this
        equalizer = runCatching { Equalizer(0, exoPlayer.audioSessionId) }.getOrNull()
        exoPlayer.setWakeMode(C.WAKE_MODE_LOCAL)
        exoPlayer.setAudioAttributes(AudioAttributes.DEFAULT, true)
        exoPlayer.setHandleAudioBecomingNoisy(true)

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(openAppIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        runCatching { equalizer?.release() }
        equalizer = null
        player?.release()
        player = null
        activeService = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var activeService: PlaybackService? = null

        fun setEqualizerEnabled(enabled: Boolean): Boolean {
            val effect = activeService?.equalizer ?: return false
            return runCatching {
                effect.enabled = enabled
                true
            }.getOrDefault(false)
        }

        fun isEqualizerEnabled(): Boolean = activeService?.equalizer?.enabled == true
    }
}
