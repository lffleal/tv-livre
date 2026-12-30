/*
 * This file is part of TV Livre, based on OpenTV.
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.data.repo

import android.content.Context
import app.opentv.core.ServiceLocator
import app.opentv.data.model.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * TV Livre: remembers the favourites of a provider after its account is removed, so adding an
 * account of the same provider again can offer them back ("Tinhas 23 favoritos…"). Keyed by the
 * provider's server (host and port): the same provider keeps the same channel ids across accounts.
 * Kept on this device only.
 */
object FavouriteMemory {
    private const val PREFS = "tvlivre_favourite_memory"

    /** An offer waiting for the user's answer: [sourceId]'s channels that match [streamIds]. */
    data class Offer(val sourceId: Long, val streamIds: Set<String>, val count: Int)

    private val _offer = MutableStateFlow<Offer?>(null)
    val offer: StateFlow<Offer?> = _offer.asStateFlow()

    fun providerKey(url: String): String =
        url.trim().toHttpUrlOrNull()?.let { "${it.host.lowercase()}:${it.port}" }
            ?: url.trim().trimEnd('/').lowercase()

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Before an account is removed: keep its favourites, added to any already remembered. */
    suspend fun remember(context: Context, source: Source) = withContext(Dispatchers.IO) {
        val ids = ServiceLocator.get(context).database.channels().forSource(source.id)
            .filter { it.favourite }
            .map { it.streamId }
        if (ids.isEmpty()) return@withContext
        val key = providerKey(source.url)
        val prefs = prefs(context)
        val merged = prefs.getStringSet(key, emptySet()).orEmpty() + ids
        prefs.edit().putStringSet(key, merged).apply()
    }

    /**
     * After a new account's channels have loaded: if it has no favourites yet and this provider's
     * favourites are remembered, offer them back. Asking, not just applying — the account may be
     * being set up for someone else.
     */
    suspend fun offerFor(context: Context, source: Source) = withContext(Dispatchers.IO) {
        val remembered = prefs(context).getStringSet(providerKey(source.url), emptySet()).orEmpty()
        if (remembered.isEmpty()) return@withContext
        val channels = ServiceLocator.get(context).database.channels().forSource(source.id)
        if (channels.any { it.favourite }) return@withContext
        val count = channels.count { it.streamId in remembered }
        if (count > 0) _offer.value = Offer(source.id, remembered, count)
    }

    /** "Sim": mark the remembered channels as favourites. */
    suspend fun accept(context: Context, offer: Offer) = withContext(Dispatchers.IO) {
        _offer.value = null
        val dao = ServiceLocator.get(context).database.channels()
        for (channel in dao.forSource(offer.sourceId)) {
            if (channel.streamId in offer.streamIds && !channel.favourite) dao.setFavourite(channel.id, true)
        }
    }

    /** "Não": leave this account as it is; the memory stays for another time. */
    fun decline() {
        _offer.value = null
    }
}
