package com.apptransmissor.app.playback

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Controlador de playback único, usado tanto no celular (player local) quanto na
 * TV (receptor do AppTransmissor).
 *
 * Recursos:
 *  - HLS (.m3u8), DASH (.mpd) e MP4 (via módulos do Media3);
 *  - 1080p/4K (sem teto de resolução no modo Auto);
 *  - seletor manual de qualidade (Auto/4K/1080p/720p/480p);
 *  - troca de faixa de áudio (por idioma ou por faixa específica);
 *  - legendas .srt/.vtt (por idioma ou por faixa específica).
 */
class ExoPlayerPlaybackController(
    private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val _audioOptions = MutableStateFlow<List<AudioOption>>(emptyList())
    val audioOptions: StateFlow<List<AudioOption>> = _audioOptions.asStateFlow()

    private val _subtitleOptions = MutableStateFlow<List<SubtitleOption>>(emptyList())
    val subtitleOptions: StateFlow<List<SubtitleOption>> = _subtitleOptions.asStateFlow()

    private val trackSelector = DefaultTrackSelector(context).apply {
        // Sem teto: a TV escolhe a maior resolução disponível da fonte.
        setParameters(buildUponParameters().setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE))
    }

    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setTrackSelector(trackSelector)
        .setSeekBackIncrementMs(10_000)
        .setSeekForwardIncrementMs(10_000)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            /* handleAudioFocus = */ true
        )
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_NETWORK)
        .build()
        .also { p ->
            p.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) = publishState()
                override fun onIsPlayingChanged(isPlaying: Boolean) = publishState()
                override fun onTracksChanged(tracks: Tracks) = publishTracks()
                override fun onVolumeChanged(volume: Float) = publishState()
                override fun onPlayerError(error: PlaybackException) = publishState()
            })
        }

    init {
        startTicker()
    }

    // ------------------------------------------------------------------ play

    fun play(spec: MediaSpec, positionMs: Long = 0L, autoPlay: Boolean = true) {
        val subtitleConfigs = spec.subtitles.map { sub ->
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                .setMimeType(sub.mimeType)
                .setLanguage(sub.language)
                .setLabel(sub.label)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
        }
        val mediaItem = MediaItem.Builder()
            .setUri(spec.url)
            .setMimeType(spec.mimeType)
            .setSubtitleConfigurations(subtitleConfigs)
            .build()

        player.setMediaItem(mediaItem, positionMs)
        player.playWhenReady = autoPlay
        player.prepare()
        publishState()
    }

    fun pause() {
        player.pause()
        publishState()
    }

    fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
        publishState()
    }

    fun play() {
        player.play()
        publishState()
    }

    fun seekTo(positionMs: Long) {
        val duration = player.duration
        val target = positionMs.coerceAtLeast(0L)
        player.seekTo(if (duration > 0) target.coerceAtMost(duration) else target)
        publishState()
    }

    fun seekBy(deltaMs: Long) {
        seekTo(player.currentPosition + deltaMs)
    }

    fun setVolume(volume: Float) {
        player.volume = volume.coerceIn(0f, 1f)
        publishState()
    }

    /** Encerra o item atual e libera a sessão (usado ao sair do player). */
    fun stop() {
        player.stop()
        player.clearMediaItems()
        publishState()
    }

    // -------------------------------------------------------------- trilhas

    fun setQuality(quality: VideoQuality) {
        val builder = player.trackSelectionParameters.buildUpon()
        when (quality) {
            VideoQuality.AUTO ->
                builder.setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
            VideoQuality.P4K ->
                builder.setMaxVideoSize(3840, 2160)
            VideoQuality.P1080 ->
                builder.setMaxVideoSize(1920, 1080)
            VideoQuality.P720 ->
                builder.setMaxVideoSize(1280, 720)
            VideoQuality.P480 ->
                builder.setMaxVideoSize(854, 480)
        }
        player.trackSelectionParameters = builder.build()
        publishState()
    }

    /** Idioma de áudio preferido (null = padrão da mídia). */
    fun setAudioLanguage(language: String?) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setPreferredAudioLanguage(language)
            .build()
        publishTracks()
    }

    /** Idioma de legenda (null desliga as legendas). */
    fun setSubtitleLanguage(language: String?) {
        val builder = player.trackSelectionParameters.buildUpon()
        if (language.isNullOrBlank()) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setPreferredTextLanguage(language)
            builder.setSelectTextByDefault(true)
        }
        player.trackSelectionParameters = builder.build()
        publishTracks()
    }

    /** Força uma faixa de áudio específica (usado pelo seletor manual). */
    fun selectAudioTrack(option: AudioOption) {
        val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        val override = TrackSelectionOverride(group.mediaTrackGroup, listOf(option.trackIndex))
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(override)
            .build()
        publishTracks()
    }

    /** Força uma faixa de legenda específica (null desliga). */
    fun selectSubtitleTrack(option: SubtitleOption?) {
        val builder = player.trackSelectionParameters.buildUpon()
        if (option == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setSelectTextByDefault(true)
            val group = player.currentTracks.groups.getOrNull(option.groupIndex)
            if (group != null) {
                builder.setOverrideForType(
                    TrackSelectionOverride(group.mediaTrackGroup, listOf(option.trackIndex))
                )
            }
        }
        player.trackSelectionParameters = builder.build()
        publishTracks()
    }

    // ------------------------------------------------------------- consulta

    fun currentState(): PlaybackState = _state.value

    // --------------------------------------------------------------- interno

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                publishState()
                delay(500)
            }
        }
    }

    private fun publishState() {
        val duration = player.duration
        _state.value = PlaybackState(
            isPlaying = player.isPlaying,
            positionMs = player.currentPosition,
            durationMs = if (duration == C.TIME_UNSET || duration < 0) 0L else duration,
            bufferedMs = player.bufferedPosition,
            volume = player.volume,
            title = player.currentMediaItem?.mediaMetadata?.title?.toString(),
            // Sempre com uma mensagem legível: a TV não pode ficar só no preto.
            error = player.playerError?.let { ex ->
                val detail = ex.message
                    ?: ex.cause?.message
                    ?: ex.javaClass.simpleName
                if (detail.isBlank()) "Erro na reprodução" else detail
            }
        )
    }

    private fun publishTracks() {
        _audioOptions.value = rawTracks(C.TRACK_TYPE_AUDIO).map {
            AudioOption(it.groupIndex, it.trackIndex, it.label, it.language)
        }
        _subtitleOptions.value = rawTracks(C.TRACK_TYPE_TEXT).map {
            SubtitleOption(it.groupIndex, it.trackIndex, it.label, it.language)
        }
    }

    private fun rawTracks(type: Int): List<RawTrack> {
        val out = mutableListOf<RawTrack>()
        player.currentTracks.groups.forEachIndexed { groupIndex, group ->
            if (group.type != type) return@forEachIndexed
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                out += RawTrack(
                    groupIndex = groupIndex,
                    trackIndex = i,
                    label = format.label ?: format.language ?: "Faixa ${i + 1}",
                    language = format.language
                )
            }
        }
        return out
    }

    fun release() {
        tickerJob?.cancel()
        scope.cancel()
        player.release()
    }

    private data class RawTrack(
        val groupIndex: Int,
        val trackIndex: Int,
        val label: String,
        val language: String?
    )
}
