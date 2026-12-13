/*
 * This file is part of TV Livre, based on OpenTV.
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.ui.player

import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.view.Display
import androidx.media3.common.Format
import kotlin.math.abs

/**
 * TV Livre: on a TV box, switch the screen to the video's own rhythm. Portuguese channels are
 * 25/50 frames a second, but boxes usually output 60 Hz, so every few frames one is shown twice —
 * a constant small stutter that is most visible when the camera pans across a football pitch.
 * Switching the HDMI output to 50 Hz makes it smooth. The TV may go black for a second the first
 * time; it stays at that rate while the app is in front and Android puts it back afterwards.
 */
object RefreshRate {

    private const val SWITCH_ENABLED = false

    /** What was chosen, for the yellow diagnostics line. */
    @Volatile var lastInfo: String = ""

    fun match(activity: Activity, format: Format?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        if (!activity.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)) return
        val window = activity.window ?: return
        val display: Display = window.decorView.display ?: return
        val current = display.mode
        // Live TS streams rarely state their frame rate; Portuguese TV is 25/50.
        val known = format?.frameRate?.takeIf { it > 1f }
        val videoRate = known ?: 25f
        val sameSize = display.supportedModes.filter {
            it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
        }
        fun modeFor(rate: Float) = sameSize.firstOrNull { abs(it.refreshRate - rate) < 0.6f }
        val target = if (videoRate <= 31f) {
            modeFor(videoRate * 2) ?: modeFor(videoRate)
        } else {
            modeFor(videoRate) ?: modeFor(videoRate / 2)
        }
        lastInfo = "ecrã ${"%.0f".format(current.refreshRate)} Hz, vídeo ${known?.let { "%.2f".format(it) } ?: "?"} fps" +
            (target?.let { " (50 Hz possível, desligado)" } ?: "")
        // TV Livre: switching to 50 Hz made the Vodafone box blank the screen again and again, so
        // the screen stays at the box's own rate. Only the diagnostics line above is kept.
        if (!SWITCH_ENABLED) return
        if (target == null || target.modeId == current.modeId) return
        val attrs = window.attributes
        if (attrs.preferredDisplayModeId == target.modeId) return
        attrs.preferredDisplayModeId = target.modeId
        window.attributes = attrs
    }
}
