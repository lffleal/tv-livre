/*
 * This file is part of TV Livre, based on OpenTV.
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.player

import android.content.Context
import android.media.MediaFormat
import android.os.Build
import android.os.Handler
import androidx.media3.common.Format
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener

/**
 * TV Livre: some channels (Sport TV HD) carry colour labels in the stream that a TV box takes
 * literally, turning the pitch cyan and the stands purple on an ordinary TV. Other IPTV apps don't
 * pass those labels to the decoder, so the picture looks normal there. This leaves them out too
 * and lets the decoder use plain TV colours. Also notes the decoder and labels for the yellow
 * diagnostics line.
 */
class PlainColourRenderersFactory(context: Context) : DefaultRenderersFactory(context) {

    init {
        setEnableDecoderFallback(true)
        // The box's own decoders first; FFmpeg (software) only for sound the box can't decode,
        // like Dolby AC3/E-AC3 or MP2 on some channels.
        setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
    }

    override fun buildVideoRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
        out: ArrayList<Renderer>,
    ) {
        val before = out.size
        super.buildVideoRenderers(
            context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback,
            eventHandler, eventListener, allowedVideoJoiningTimeMs, out,
        )
        val index = (before until out.size).firstOrNull { out[it] is MediaCodecVideoRenderer } ?: return
        out[index] = PlainColourVideoRenderer(
            MediaCodecVideoRenderer.Builder(context)
                .setCodecAdapterFactory(codecAdapterFactory)
                .setMediaCodecSelector(mediaCodecSelector)
                .setAllowedJoiningTimeMs(allowedVideoJoiningTimeMs)
                .setEnableDecoderFallback(enableDecoderFallback)
                .setEventHandler(eventHandler)
                .setEventListener(eventListener)
                .setMaxDroppedFramesToNotify(DefaultRenderersFactory.MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY),
        )
    }
}

private class PlainColourVideoRenderer(
    builder: MediaCodecVideoRenderer.Builder,
) : MediaCodecVideoRenderer(builder) {
    override fun getMediaFormat(
        format: Format,
        codecMimeType: String,
        codecMaxValues: MediaCodecVideoRenderer.CodecMaxValues,
        codecOperatingRate: Float,
        deviceNeedsNoPostProcessWorkaround: Boolean,
        tunnelingAudioSessionId: Int,
    ): MediaFormat {
        val mediaFormat = super.getMediaFormat(
            format, codecMimeType, codecMaxValues, codecOperatingRate,
            deviceNeedsNoPostProcessWorkaround, tunnelingAudioSessionId,
        )
        VideoDiag.colour = format.colorInfo?.toLogString() ?: "sem etiquetas"
        VideoDiag.codec = format.codecs ?: codecMimeType
        if (Build.VERSION.SDK_INT >= 29 && format.colorInfo != null) {
            mediaFormat.removeKey(MediaFormat.KEY_COLOR_TRANSFER)
            mediaFormat.removeKey(MediaFormat.KEY_COLOR_STANDARD)
            mediaFormat.removeKey(MediaFormat.KEY_COLOR_RANGE)
            mediaFormat.removeKey(MediaFormat.KEY_HDR_STATIC_INFO)
        }
        return mediaFormat
    }

    override fun onCodecInitialized(
        name: String,
        configuration: MediaCodecAdapter.Configuration,
        initializedTimestampMs: Long,
        initializationDurationMs: Long,
    ) {
        VideoDiag.decoder = name
        super.onCodecInitialized(name, configuration, initializedTimestampMs, initializationDurationMs)
    }
}

/** TV Livre: what the video decoder is doing, for the yellow diagnostics line. */
object VideoDiag {
    @Volatile var decoder: String = ""
    @Volatile var codec: String = ""
    @Volatile var colour: String = ""

    fun line(): String = if (decoder.isEmpty()) "" else "descodificador $decoder · $codec · cor $colour"
}
