/*
 * This file is part of TV Livre, based on OpenTV.
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * TV Livre: picture-in-picture on a phone. When the user leaves for another app while a channel
 * is playing, the activity shrinks to a small floating window and the channel keeps going. The
 * player says when that is allowed; the activity, which alone can enter PiP, asks here.
 *
 * The single-connection rule still holds: closing the small window stops the activity, and the
 * player lets go of the stream on stop as always.
 */
object PipState {
    /** The live player is on screen, on a phone, and playing (not paused, not failed). */
    @Volatile var canEnter: Boolean = false

    private val _inPip = MutableStateFlow(false)
    val inPip: StateFlow<Boolean> = _inPip.asStateFlow()

    fun setInPip(value: Boolean) {
        _inPip.value = value
    }
}
