/*
 * This file is part of TV Livre, based on OpenTV.
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.core

import android.view.Window
import android.view.WindowManager

/**
 * TV Livre: keeps the screen on while something is playing. Counted, because going from one
 * player to another (the channel and "Puxar atrás") overlaps for a moment: the screen being left
 * must not switch off the flag the new one has just set — that is what let the phone dim and
 * lock mid-programme. Main thread only.
 */
object KeepAwake {
    private var holders = 0

    fun acquire(window: Window?) {
        window ?: return
        holders++
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    fun release(window: Window?) {
        window ?: return
        holders = (holders - 1).coerceAtLeast(0)
        if (holders == 0) window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
