/*
 * This file is part of TV Livre, based on OpenTV.
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.diagnostics

import java.util.Locale

/** Number formatting for the Estatísticas line in the player. */
object DiagnosticsVerdict {
    fun mbps(bps: Long): String = when {
        bps < 50_000 -> "–"
        bps < 10_000_000 -> String.format(Locale.US, "%.1f Mbps", bps / 1_000_000.0)
        else -> String.format(Locale.US, "%d Mbps", bps / 1_000_000)
    }
}
