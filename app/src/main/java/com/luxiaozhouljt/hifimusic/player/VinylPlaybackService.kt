package com.luxiaozhouljt.hifimusic.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.luxiaozhouljt.hifimusic.MainActivity
import com.luxiaozhouljt.hifimusic.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class VinylPlaybackService : MediaSessionService() {

    companion object {
        private const val LEGACY_CHANNEL_ID = "xingxian_playback_channel"
        const val PLAYBACK_CHANNEL_ID = "xingxian_media_controls_v2"
    }

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var sleepCountdownJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        ensurePlaybackNotificationChannel()

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(PLAYBACK_CHANNEL_ID)
            .setChannelName(R.string.notification_channel_playback)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notification_music)
            }
        setMediaNotificationProvider(notificationProvider)
        setListener(object : MediaSessionService.Listener {
            override fun onForegroundServiceStartNotAllowedException() {
                // Prevent crash when Android 14+ restricts background foreground-service start
            }
        })

        val spectrumProcessor = AudioSpectrumProcessor { telemetry ->
            PlaybackServiceBridge.updateAudioTelemetry(telemetry)
        }

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(spectrumProcessor))
                    .build()
            }
        }

        val dataSourceFactory = AudioCacheHolder.createRoutingDataSourceFactory(
            context = this,
            networkTransferListener = PlaybackServiceBridge.transferListener
        )

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        player.addListener(playerListener)
        PlaybackServiceBridge.streamRecovery.attach(player)
        exoPlayer = player

        if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET && player.audioSessionId > 0) {
            HardwareEqualizerManager.attachToSession(player.audioSessionId)
        }

        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val session = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .setBitmapLoader(CacheBitmapLoader(CoilBitmapLoader(applicationContext, serviceScope)))
            .build()
        mediaSession = session
        addSession(session)

        PlaybackServiceBridge.onSleepTimerCommand = { mode, minutes ->
            configureSleepTimer(mode, minutes)
        }
        PlaybackServiceBridge.onRefreshNotification = {
            serviceScope.launch {
                val activeSession = mediaSession ?: return@launch
                val p = exoPlayer ?: return@launch
                if (p.mediaItemCount > 0) {
                    runCatching {
                        onUpdateNotification(activeSession, p.playWhenReady || p.isPlaying)
                    }
                }
            }
        }
    }

    private fun ensurePlaybackNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            // Clean up earlier IMPORTANCE_LOW channel that MIUI/HyperOS folds as unimportant
            runCatching { nm.deleteNotificationChannel(LEGACY_CHANNEL_ID) }
            if (nm.getNotificationChannel(PLAYBACK_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    PLAYBACK_CHANNEL_ID,
                    getString(R.string.notification_channel_playback),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = getString(R.string.notification_channel_playback)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setShowBadge(false)
                    enableVibration(false)
                    enableLights(false)
                    setSound(null, null)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        PlaybackServiceBridge.streamRecovery.attach(null)
        PlaybackServiceBridge.onSleepTimerCommand = null
        PlaybackServiceBridge.onRefreshNotification = null
        PlaybackServiceBridge.updateAudioTelemetry(AudioTelemetry.SILENT)
        sleepCountdownJob?.cancel()
        serviceScope.cancel()
        HardwareEqualizerManager.release()
        mediaSession?.run {
            player.removeListener(playerListener)
            player.release()
            release()
        }
        mediaSession = null
        exoPlayer = null
        super.onDestroy()
    }

    private fun configureSleepTimer(mode: SleepTimerMode, minutes: Int) {
        sleepCountdownJob?.cancel()
        sleepCountdownJob = null

        when (mode) {
            SleepTimerMode.OFF -> {
                PlaybackServiceBridge.updateSleepTimer(SleepTimerState())
            }
            SleepTimerMode.STOP_AFTER_TRACK -> {
                PlaybackServiceBridge.updateSleepTimer(
                    SleepTimerState(mode = SleepTimerMode.STOP_AFTER_TRACK, remainingSeconds = 0)
                )
            }
            SleepTimerMode.COUNTDOWN -> {
                val totalSeconds = (minutes * 60).coerceAtLeast(60)
                PlaybackServiceBridge.updateSleepTimer(
                    SleepTimerState(mode = SleepTimerMode.COUNTDOWN, remainingSeconds = totalSeconds)
                )
                sleepCountdownJob = serviceScope.launch {
                    var left = totalSeconds
                    while (isActive && left > 0) {
                        delay(1_000L)
                        left--
                        PlaybackServiceBridge.updateSleepTimer(
                            SleepTimerState(mode = SleepTimerMode.COUNTDOWN, remainingSeconds = left)
                        )
                    }
                    if (isActive) {
                        exoPlayer?.pause()
                        PlaybackServiceBridge.updateSleepTimer(SleepTimerState())
                    }
                }
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) {
                HardwareEqualizerManager.attachToSession(audioSessionId)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                mediaSession?.let { session ->
                    runCatching { onUpdateNotification(session, true) }
                }
            } else {
                PlaybackServiceBridge.updateAudioTelemetry(AudioTelemetry.SILENT)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState != Player.STATE_BUFFERING) {
                PlaybackServiceBridge.resetNetworkSpeed()
            }
            if (playbackState == Player.STATE_ENDED) {
                PlaybackServiceBridge.updateAudioTelemetry(AudioTelemetry.SILENT)
                if (PlaybackServiceBridge.sleepTimer.value.mode == SleepTimerMode.STOP_AFTER_TRACK) {
                    exoPlayer?.pause()
                    PlaybackServiceBridge.updateSleepTimer(SleepTimerState())
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val isNaturalTrackEnd = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
            if (isNaturalTrackEnd &&
                PlaybackServiceBridge.sleepTimer.value.mode == SleepTimerMode.STOP_AFTER_TRACK
            ) {
                exoPlayer?.pause()
                PlaybackServiceBridge.updateSleepTimer(SleepTimerState())
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            val audioGroup = tracks.groups.firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
            val format = audioGroup?.getTrackFormat(0)
            if (format != null) {
                val br = when {
                    format.bitrate > 0 -> format.bitrate / 1000
                    format.averageBitrate > 0 -> format.averageBitrate / 1000
                    else -> 0
                }
                val sr = if (format.sampleRate > 0) format.sampleRate else 0
                PlaybackServiceBridge.updateLiveDecodedMeta(
                    LiveDecodedAudioMeta(
                        sampleRateHz = sr,
                        bitrateKbps = br,
                        mimeType = format.sampleMimeType
                    )
                )
            } else {
                PlaybackServiceBridge.updateLiveDecodedMeta(LiveDecodedAudioMeta())
            }
        }
    }
}
