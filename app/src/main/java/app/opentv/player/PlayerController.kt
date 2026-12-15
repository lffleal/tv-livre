/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

/**
 * Owns the single [ExoPlayer] instance and everything about switching what it is playing.
 *
 * ## Why one player, reused
 *
 * The obvious implementation of "change channel" is release the player and build a new one.
 * On a low-end TV box that takes long enough that a user pressing channel-up four times in a
 * row can queue four constructions and four teardowns, and the codec ends up in a state where
 * nothing plays until the app is killed. That is the "changing channels too quickly causes
 * streams to fail" class of bug, and it is entirely self-inflicted.
 *
 * OpenTV keeps exactly one player for the lifetime of the screen and only ever swaps its
 * media item. Requests are debounced, and an in-flight switch is cancelled the moment a newer
 * one arrives, so holding channel-up costs one actual tune — the one the user stopped on.
 */
@OptIn(UnstableApi::class)
class PlayerController(
    context: Context,
    private val scope: CoroutineScope,
    httpClient: OkHttpClient,
    subtitlesEnabled: Boolean = true,
    /**
     * Tunes the player for the guide's muted preview pane: a shallow start buffer so a highlighted
     * channel shows a frame quickly, and a longer switch debounce so scrolling the channel list
     * does not tune to every channel passed over. The full-screen players leave this false and keep
     * the deep buffer that rides out a twitchy IPTV source.
     */
    private val preview: Boolean = false,
    /**
     * Turns the live player into a shallow DVR: a retained back-buffer so the viewer can pause and
     * rewind live TV within the last few minutes. Off by default because holding minutes of video
     * in memory is a real cost on a cheap box; the recording player and preview never set it.
     */
    private val dvr: Boolean = false,
    /**
     * When set, `smb://` media (a recording on a NAS) is read through this source so it plays and
     * seeks in-app. Null for the live/VOD players, which never see an smb URI.
     */
    smbDataSourceFactory: androidx.media3.datasource.DataSource.Factory? = null,
    /**
     * When set, `optvrec://<id>` media (a recording still being written) is read through this
     * tail-following source so it can be watched while it records. Null everywhere except the
     * recording player.
     */
    growingDataSourceFactory: androidx.media3.datasource.DataSource.Factory? = null,
    /**
     * Playing a recording that is still being written (watch-while-recording). Playback is held a
     * cushion *behind* the file's growing edge (see the LIVE_REC_* constants) so the bursty arrival
     * of an IPTV source — worst when the recording is read back over SMB from a NAS, where each read
     * is a network round-trip — rides over the gaps instead of stalling on every one.
     */
    private val liveRecording: Boolean = false,
    /**
     * When set, everything this player does is observed and written down for the playback
     * diagnostics (stalls, provider drops, arrival rate). Purely a listener: it changes nothing
     * about how streams are played. Only the main live player sets it.
     */
    private val diagnostics: app.opentv.diagnostics.StreamHealthRecorder? = null,
) {

    /** Channel-surf debounce for this controller — longer for the preview so browsing is calm. */
    private val switchDebounceMillis = if (preview) PREVIEW_SWITCH_DEBOUNCE_MILLIS else SWITCH_DEBOUNCE_MILLIS

    sealed interface State {
        data object Idle : State
        data class Buffering(val title: String) : State
        data class Playing(val title: String) : State
        /** Playback stopped and retries are exhausted. [message] is written for humans. */
        data class Error(val title: String, val message: String, val canRetry: Boolean) : State
    }

    data class Request(
        val url: String,
        val title: String,
        val userAgent: String,
        /** Live streams are never resumed; VOD is. */
        val startPositionMillis: Long = 0L,
        val isLive: Boolean = true,
        /** Which catalogue channel this is, for the playback diagnostics. 0 when it is not one. */
        val channelId: Long = 0,
        val sourceId: Long = 0,
        val groupKey: String = "",
    )

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    /** The current stream's tracks (audio/text/video), for the in-player pickers. */
    private val _tracks = MutableStateFlow(Tracks.EMPTY)
    val tracks: StateFlow<Tracks> = _tracks.asStateFlow()

    private var switchJob: Job? = null
    /** TV Livre: watches a live stream that sits "a carregar" too long and reconnects it. */
    private var stallJob: Job? = null
    /** TV Livre: the pending automatic reconnect, if any. Only one can exist. */
    private var recoveryJob: Job? = null
    private var current: Request? = null
    private var consecutiveFailures = 0

    /**
     * Held so the User-Agent can be swapped per source before each tune.
     *
     * Providers commonly 403 any client whose UA they do not recognise, and the workaround —
     * "try a different User-Agent" — is useless unless the setting actually reaches the
     * player's HTTP layer. Setting it on the factory applies it to data sources created for
     * subsequent loads, which is exactly the granularity we need.
     */
    private val httpFactory = OkHttpDataSource.Factory(httpClient).apply {
        setDefaultRequestProperties(mapOf("User-Agent" to DEFAULT_USER_AGENT))
        if (diagnostics != null) setTransferListener(diagnostics)
    }

    private val dataSourceFactory: androidx.media3.datasource.DataSource.Factory =
        DefaultDataSource.Factory(context, httpFactory).let { default ->
            val custom = buildMap<String, androidx.media3.datasource.DataSource.Factory> {
                if (smbDataSourceFactory != null) put("smb", smbDataSourceFactory)
                if (growingDataSourceFactory != null) put("optvrec", growingDataSourceFactory)
            }
            if (custom.isEmpty()) default else RoutingDataSourceFactory(default, custom)
        }

    /**
     * TV Livre: the player itself only rides out short network blips and transient server errors,
     * and only for a few seconds. Anything longer is handed to [scheduleRecovery], the single
     * place that decides whether to reconnect. Before, the player retried 401/403 for ~15 s while
     * the stall watchdog and the error handler each started their own reconnects on top of it,
     * which on a 1-connection account opened connections over each other and got them refused.
     */
    private val loadErrorPolicy = object : DefaultLoadErrorHandlingPolicy() {
        override fun getRetryDelayMsFor(info: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
            val statusCode =
                (info.exception as? HttpDataSource.InvalidResponseCodeException)?.responseCode
            if (info.errorCount > MAX_LOAD_RETRIES) return C_TIME_UNSET
            return when (statusCode) {
                null, 500, 502, 503, 504 -> LOAD_RETRY_DELAY_MILLIS * info.errorCount
                else -> C_TIME_UNSET
            }
        }

        override fun getMinimumLoadableRetryCount(dataType: Int): Int = MAX_LOAD_RETRIES
    }

    /**
     * Held so captions can be turned on and off at runtime. Prefer the device language when
     * captions are on; [setSubtitlesEnabled] flips the text renderer off entirely.
     */
    private val trackSelector = DefaultTrackSelector(context).apply {
        parameters = buildUponParameters()
            .setPreferredTextLanguage(java.util.Locale.getDefault().language)
            .setSelectUndeterminedTextLanguage(true)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesEnabled)
            .build()
    }

    val player: ExoPlayer = ExoPlayer.Builder(context)
        // TV Livre: if the box's preferred decoder fails on a Full HD stream, try the next one
        // instead of giving up.
        .setRenderersFactory(PlainColourRenderersFactory(context))
        .setSeekBackIncrementMs(SEEK_INCREMENT_MILLIS)
        .setSeekForwardIncrementMs(SEEK_INCREMENT_MILLIS)
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(dataSourceFactory)
                .setLoadErrorHandlingPolicy(loadErrorPolicy),
        )
        .setTrackSelector(trackSelector)
        .setLoadControl(
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    if (preview) PREVIEW_MIN_BUFFER_MILLIS else MIN_BUFFER_MILLIS,
                    when {
                        preview -> PREVIEW_MAX_BUFFER_MILLIS
                        dvr -> DVR_MAX_BUFFER_MILLIS
                        liveRecording -> LIVE_REC_MAX_BUFFER_MILLIS
                        else -> MAX_BUFFER_MILLIS
                    },
                    when {
                        preview -> PREVIEW_BUFFER_FOR_PLAYBACK_MILLIS
                        liveRecording -> LIVE_REC_BUFFER_FOR_PLAYBACK_MILLIS
                        else -> BUFFER_FOR_PLAYBACK_MILLIS
                    },
                    when {
                        preview -> PREVIEW_BUFFER_AFTER_REBUFFER_MILLIS
                        liveRecording -> LIVE_REC_BUFFER_AFTER_REBUFFER_MILLIS
                        else -> BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MILLIS
                    },
                )
                // Retain the last few minutes so pause/rewind of live TV has something to seek into.
                .apply { if (dvr) setBackBuffer(DVR_BACK_BUFFER_MILLIS, true) }
                .build(),
        )
        .build()
        .apply {
            addListener(object : Player.Listener {
                override fun onTracksChanged(tracks: Tracks) {
                    _tracks.value = tracks
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    watchForStall(playbackState)
                    val title = current?.title.orEmpty()
                    _state.value = when (playbackState) {
                        Player.STATE_BUFFERING -> State.Buffering(title)
                        Player.STATE_READY -> {
                            consecutiveFailures = 0
                            State.Playing(title)
                        }
                        Player.STATE_IDLE -> _state.value
                        Player.STATE_ENDED -> State.Idle
                        else -> _state.value
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    stallJob?.cancel()
                    val request = current ?: return
                    // A live stream that fell behind its window just needs to jump to the edge.
                    if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                        seekToDefaultPosition()
                        prepare()
                        return
                    }
                    scheduleRecovery(request, PlaybackErrors.describe(error))
                }
            })
        }

    init {
        diagnostics?.attach(player)
    }

    /**
     * TV Livre: a live stream that stays "a carregar" for [STALL_RESTART_MILLIS] — on start, when
     * the panel still holds the previous connection open and sends nothing, or mid-programme, when
     * the feed dries up — is handed to [scheduleRecovery], like an error.
     */
    private fun watchForStall(playbackState: Int) {
        stallJob?.cancel()
        val request = current ?: return
        if (playbackState != Player.STATE_BUFFERING || !request.isLive) return
        stallJob = scope.launch {
            delay(if (preview) PREVIEW_STALL_RESTART_MILLIS else STALL_RESTART_MILLIS)
            if (current != request || player.playbackState != Player.STATE_BUFFERING) return@launch
            scheduleRecovery(request, "A emissão não está a chegar.")
        }
    }

    /**
     * TV Livre: the one and only reconnect path. Closes the connection first, waits (longer each
     * time, so a 1-connection panel has released the previous one), then reconnects. After
     * [MAX_AUTO_RESTARTS] tries in a row it stops and says so — hammering the provider can get the
     * account blocked. Only a channel that actually starts playing resets the count.
     */
    private fun scheduleRecovery(request: Request, reason: String) {
        recoveryJob?.cancel()
        stallJob?.cancel()
        player.stop()
        if (backgrounded || current != request) return
        if (consecutiveFailures >= MAX_AUTO_RESTARTS) {
            _state.value = State.Error(
                title = request.title,
                message = "$reason Tenta de novo ou escolhe outro canal.",
                canRetry = true,
            )
            return
        }
        consecutiveFailures++
        _state.value = State.Buffering(request.title)
        recoveryJob = scope.launch {
            delay(AUTO_RESTART_DELAY_MILLIS * consecutiveFailures)
            if (current == request && !backgrounded) play(request, debounce = false, restart = true)
        }
    }

    /**
     * Switches playback.
     *
     * @param debounce when true (the default for channel surfing) the switch waits briefly so
     * that rapid presses collapse into a single tune. Pass false for a deliberate selection.
     */
    fun play(request: Request, debounce: Boolean = true) = play(request, debounce, restart = false)

    /** @param restart true only for the silent recovery after an error: same viewing, new connection. */
    private fun play(request: Request, debounce: Boolean, restart: Boolean) {
        // Cancelling here is what makes fast channel-changing safe: the previous switch never
        // reaches the player, so we never stack prepares.
        switchJob?.cancel()
        if (!restart) recoveryJob?.cancel()
        current = request
        app.opentv.diagnostics.PlaybackBusy.set(this, true)

        switchJob = scope.launch {
            if (debounce) delay(switchDebounceMillis)
            // TV Livre: while the app is in the background nothing may start a stream — not a
            // delayed auto-restart, not the stall watchdog, not a debounced zap.
            if (backgrounded) return@launch
            // TV Livre: only a new channel resets the count. Automatic restarts keep counting, so
            // a channel that keeps failing gives up after a few tries instead of hammering the
            // provider forever (which can get a 1-connection account blocked).
            if (!restart) consecutiveFailures = 0
            diagnostics?.onPlayRequested(request, restart)
            httpFactory.setDefaultRequestProperties(mapOf("User-Agent" to request.userAgent))
            _state.value = State.Buffering(request.title)

            val mediaItem = MediaItem.Builder()
                .setUri(request.url)
                .apply {
                    // Only meaningful for live streams; setting it on VOD skews seeking.
                    if (request.isLive) {
                        setLiveConfiguration(
                            MediaItem.LiveConfiguration.Builder()
                                .setTargetOffsetMs(LIVE_TARGET_OFFSET_MILLIS)
                                .build(),
                        )
                    }
                }
                .build()

            with(player) {
                // stop() rather than release(): keeps the codec and the surface alive.
                stop()
                clearMediaItems()
                setMediaItem(mediaItem)
                if (!request.isLive && request.startPositionMillis > 0) {
                    seekTo(request.startPositionMillis)
                }
                playWhenReady = true
                prepare()
            }
        }
    }

    fun retry() {
        current?.let { play(it, debounce = false) }
    }

    @Volatile private var backgrounded = false

    /**
     * TV Livre: the app went to the background (Home, another app, screen off). Close the stream
     * and block every pending restart, so no sound keeps playing and the account's single
     * connection is free. The channel is kept for [resumeFromBackground].
     */
    fun pauseForBackground() {
        backgrounded = true
        switchJob?.cancel()
        stallJob?.cancel()
        recoveryJob?.cancel()
        player.pause()
        player.stop()
        app.opentv.diagnostics.PlaybackBusy.set(this, false)
    }

    fun resumeFromBackground() {
        backgrounded = false
        retry()
    }

    /**
     * The quick captions toggle. On is *not* merely "allow the text renderer" — that leaves it
     * to the selector to guess a language, which for a lot of IPTV streams guesses nothing and
     * the user sees no captions even though they turned them on. So On explicitly selects the
     * first available subtitle track; Off disables text entirely.
     */
    fun setSubtitlesEnabled(enabled: Boolean) {
        if (!enabled) {
            disableText()
            return
        }
        val firstText = _tracks.value.groups.firstOrNull { it.type == C.TRACK_TYPE_TEXT && it.isSupported }
        if (firstText != null) {
            selectTrack(firstText, firstSupportedIndex(firstText))
        } else {
            // Nothing to select yet — allow the renderer so a track that arrives later can be
            // picked up, and re-assert once tracks change.
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .build()
        }
    }

    /** Force a specific audio or text track on (used by the in-player pickers). */
    fun selectTrack(group: Tracks.Group, trackIndex: Int) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, trackIndex))
            .setTrackTypeDisabled(group.type, false)
            .build()
    }

    /** Turn subtitles off entirely. */
    fun disableText() {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    fun seekBackward() {
        if (player.isCurrentMediaItemSeekable) player.seekBack()
    }

    fun seekForward() {
        if (player.isCurrentMediaItemSeekable) player.seekForward()
    }

    val isSeekable: Boolean get() = player.isCurrentMediaItemSeekable

    private fun firstSupportedIndex(group: Tracks.Group): Int {
        for (i in 0 until group.length) if (group.isTrackSupported(i)) return i
        return 0
    }

    fun stop() {
        switchJob?.cancel()
        stallJob?.cancel()
        recoveryJob?.cancel()
        current = null
        app.opentv.diagnostics.PlaybackBusy.set(this, false)
        diagnostics?.onStopped()
        player.stop()
        player.clearMediaItems()
        _state.value = State.Idle
    }

    fun release() {
        switchJob?.cancel()
        stallJob?.cancel()
        recoveryJob?.cancel()
        app.opentv.diagnostics.PlaybackBusy.set(this, false)
        diagnostics?.onStopped()
        player.release()
        // Drop the shared NAS playback connection when the player goes away.
        runCatching { app.opentv.recording.SmbClient.releaseReadCache() }
    }

    private companion object {
        const val DEFAULT_USER_AGENT = "OpenTV/0.1 (Android)"

        /** ExoPlayer's "do not retry" sentinel. */
        const val C_TIME_UNSET = androidx.media3.common.C.TIME_UNSET

        const val SWITCH_DEBOUNCE_MILLIS = 350L
        const val SEEK_INCREMENT_MILLIS = 15_000L
        const val LOAD_RETRY_DELAY_MILLIS = 1_000L
        const val MAX_LOAD_RETRIES = 2
        const val MAX_AUTO_RESTARTS = 3
        const val AUTO_RESTART_DELAY_MILLIS = 2_000L

        /**
         * Larger than ExoPlayer's defaults. IPTV sources are much twitchier than a CDN, and a
         * deeper buffer is the difference between a momentary hiccup and a visible stall.
         */
        const val MIN_BUFFER_MILLIS = 15_000
        const val MAX_BUFFER_MILLIS = 60_000
        const val BUFFER_FOR_PLAYBACK_MILLIS = 2_500
        // TV Livre: after a stall, rebuild a bigger cushion before resuming so Full HD on a weak
        // Wi-Fi doesn't stop-start every few seconds.
        const val BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MILLIS = 8_000
        const val STALL_RESTART_MILLIS = 12_000L
        const val PREVIEW_STALL_RESTART_MILLIS = 15_000L

        // DVR mode (pause & rewind live TV): keep a couple of minutes behind the live edge to seek
        // into, and let the forward buffer grow to match so a pause of up to a couple of minutes
        // resumes cleanly. Deliberately bounded — this is memory the box has to find.
        const val DVR_BACK_BUFFER_MILLIS = 120_000
        const val DVR_MAX_BUFFER_MILLIS = 120_000

        // Watch-while-recording: hold playback a cushion *behind* the file's growing edge rather than
        // right on it. IPTV sources arrive in bursts, so a shallow buffer drains to nothing between
        // bursts and the picture stalls every second or two — worst over SMB to a NAS, where every
        // read is a network round-trip. Waiting for ~8s of reservoir before playback (and rebuilding
        // it after any stall) rides straight over those gaps; because playback and the recorder both
        // advance at 1x, that cushion holds without ever catching the edge again.
        const val LIVE_REC_MAX_BUFFER_MILLIS = 60_000
        const val LIVE_REC_BUFFER_FOR_PLAYBACK_MILLIS = 8_000
        const val LIVE_REC_BUFFER_AFTER_REBUFFER_MILLIS = 8_000

        // Guide-preview tuning: start fast and don't hoard buffer (the preview is muted and
        // low-stakes), and debounce channel-surfing harder so scrolling the list doesn't tune to
        // every channel in passing. Kept within DefaultLoadControl's constraints: min >= both
        // playback thresholds, max >= min.
        const val PREVIEW_MIN_BUFFER_MILLIS = 5_000
        const val PREVIEW_MAX_BUFFER_MILLIS = 15_000
        const val PREVIEW_BUFFER_FOR_PLAYBACK_MILLIS = 1_000
        const val PREVIEW_BUFFER_AFTER_REBUFFER_MILLIS = 1_500
        const val PREVIEW_SWITCH_DEBOUNCE_MILLIS = 700L

        const val LIVE_TARGET_OFFSET_MILLIS = 10_000L
    }
}
