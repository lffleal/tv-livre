/*
 * This file is part of TV Livre, based on OpenTV.
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.diagnostics

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** What one viewing of a channel did: the numbers behind the Estatísticas line in the player. */
data class StreamSession(
    val id: Long = 0,
    val channelId: Long,
    val sourceId: Long,
    val groupKey: String,
    val channelName: String,
    /** The host the stream was requested from. Never the full URL — that carries credentials. */
    val host: String,
    /** `hls`, `ts` or `other`. */
    val container: String,
    val startedAtMillis: Long,
    /** Wall-clock time the stream was up after its first frame, stalls included. */
    val watchedMillis: Long,
    /** Request to first frame. -1 when the stream never produced a picture. */
    val startupMillis: Long,
    val stallCount: Int,
    val stallMillis: Long,
    /** Silent restarts after the provider dropped the connection. Each one replays a few seconds. */
    val reconnects: Int,
    val loadErrors: Int,
    val fatalErrors: Int,
    val lastError: String? = null,
    val droppedFrames: Int = 0,
    /** Bits per second the stream needs, declared or observed. 0 when unknown. */
    val bitrateBps: Long = 0,
    /** Bits per second the link managed while loading it. 0 when it could not be measured. */
    val throughputBps: Long = 0,
    val width: Int = 0,
    val height: Int = 0,
    /** Times playback demonstrably jumped back and replayed content. */
    val backwardJumps: Int = 0,
    /** Holes in the stream as it arrived: the provider sent audio with a chunk of time missing. */
    val streamGaps: Int = 0,
    val vpn: Boolean = false,
    /** `wifi`, `ethernet`, `cellular` or `other`. */
    val transport: String = "",
)

/** What the device is connected through right now. Stamped on every measurement. */
data class NetworkState(val online: Boolean, val vpn: Boolean, val transport: String) {
    companion object {
        fun read(context: Context): NetworkState {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val caps = runCatching { cm?.getNetworkCapabilities(cm.activeNetwork) }.getOrNull()
                ?: return NetworkState(online = false, vpn = false, transport = "")
            val transport = when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
                else -> "other"
            }
            return NetworkState(
                online = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                vpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN),
                transport = transport,
            )
        }
    }
}
