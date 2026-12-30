/*
 * This file is part of TV Livre, based on OpenTV.
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.ui.settings

import android.widget.Toast
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import app.opentv.core.ServiceLocator
import app.opentv.data.model.Source
import app.opentv.data.model.SourceKind
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request

/**
 * TV Livre: "Enviar a conta para uma TV". On a TV being set up, TV Livre shows a QR code. Instead
 * of opening that in the browser, the phone's TV Livre scans it, asks for the six-digit code the
 * TV shows, and sends this phone's provider (server, username, password) straight to the TV —
 * nothing to type or paste.
 */
object SendToTv {
    /** [receive]: the TV is offering its account ("Enviar a conta para o telemóvel"). */
    data class Target(val base: String, val token: String, val receive: Boolean = false)

    /** The TV's QR holds "http://<ip>:<port>/?t=<token>" (plus "&m=export" when the TV is sending). */
    fun parse(raw: String?): Target? {
        val url = raw?.trim()?.toHttpUrlOrNull() ?: return null
        val token = url.queryParameter("t")?.takeIf { it.isNotBlank() } ?: return null
        return Target("${url.scheme}://${url.host}:${url.port}", token, url.queryParameter("m") == "export")
    }
}

/** Returns the action that starts the whole flow; shows its own dialogs and messages. */
@Composable
fun rememberSendToTv(onReceived: () -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf<SendToTv.Target?>(null) }
    var code by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    // TV Livre: favourites go along unless switched off (e.g. setting up someone else's TV).
    var withFavourites by remember { mutableStateOf(true) }

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    val current = target
    if (current != null) {
        AlertDialog(
            onDismissRequest = { if (!sending) target = null },
            title = { Text("Código da TV") },
            text = {
                androidx.compose.foundation.layout.Column {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { typed -> code = typed.filter(Char::isDigit).take(6) },
                        label = { Text("Os 6 números que a TV mostra") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    )
                    androidx.compose.foundation.layout.Row(
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        modifier = androidx.compose.ui.Modifier.clickable(enabled = !sending) { withFavourites = !withFavourites },
                    ) {
                        androidx.compose.material3.Checkbox(
                            checked = withFavourites,
                            onCheckedChange = { withFavourites = it },
                            enabled = !sending,
                        )
                        Text(if (current.receive) "Receber também os favoritos" else "Enviar também os favoritos")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = code.length == 6 && !sending,
                    onClick = {
                        sending = true
                        scope.launch {
                            if (current.receive) {
                                val result = receiveFrom(context, current, code, withFavourites)
                                sending = false
                                toast(result.message)
                                if (result.ok) {
                                    target = null
                                    onReceived()
                                    if (result.restart) {
                                        kotlinx.coroutines.delay(1_500)
                                        restartApp(context)
                                    }
                                }
                                return@launch
                            }
                            val result = sendTo(context, current, code, withFavourites)
                            sending = false
                            when (result) {
                                null -> {
                                    target = null
                                    toast("Conta, favoritos e definições enviados. A TV vai carregar os canais.")
                                }
                                else -> toast(result)
                            }
                        }
                    },
                ) {
                    Text(
                        when {
                            sending && current.receive -> "A receber…"
                            sending -> "A enviar…"
                            current.receive -> "Receber"
                            else -> "Enviar"
                        },
                    )
                }
            },
            dismissButton = {
                TextButton(enabled = !sending, onClick = { target = null }) { Text("Cancelar") }
            },
        )
    }

    return {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { barcode ->
                val parsed = SendToTv.parse(barcode.rawValue)
                if (parsed == null) {
                    toast("Este código QR não é o da TV Livre na TV.")
                } else {
                    code = ""
                    withFavourites = true
                    target = parsed
                }
            }
            .addOnFailureListener { toast("Não foi possível abrir a câmara para ler o código.") }
    }
}

/** Sends this phone's first provider to the TV. Null on success, otherwise what went wrong. */
private suspend fun sendTo(
    context: android.content.Context,
    target: SendToTv.Target,
    code: String,
    withFavourites: Boolean,
): String? {
    val graph = ServiceLocator.get(context)
    val source: Source = graph.sourceRepository.enabled().firstOrNull()
        ?: return "Este telemóvel ainda não tem nenhuma conta configurada."
    // The favourites of this account go along, so the TV starts with the same ★ channels.
    val favourites = if (!withFavourites) emptyList() else runCatching {
        graph.catalogRepository.observeFavouriteChannels().first()
            .filter { it.sourceId == source.id }
            .map { it.streamId }
    }.getOrDefault(emptyList())
    return withContext(Dispatchers.IO) {
        runCatching {
            val body = FormBody.Builder()
                .add("t", target.token)
                .add("kind", if (source.kind == SourceKind.M3U) "m3u" else "xtream")
                .add("name", source.name)
                .add("url", source.url)
                .add("username", source.username.orEmpty())
                .add("password", source.password.orEmpty())
                .add("code", code)
                .add("favs", favourites.joinToString(","))
                .add("settings", app.opentv.pairing.SettingsTransfer.export(context))
                .build()
            val request = Request.Builder().url("${target.base}/submit").post(body).build()
            graph.httpClient.newCall(request).execute().use { response ->
                val page = response.body?.string().orEmpty()
                when {
                    response.isSuccessful && page.contains("Sent to your TV") -> null
                    page.contains("attempts left", ignoreCase = true) -> "Código errado. Confirma os 6 números na TV."
                    else -> "A TV não aceitou. Volta a mostrar o código QR na TV e tenta de novo."
                }
            }
        }.getOrElse {
            "Não chegou à TV. O telemóvel e a TV têm de estar na mesma rede Wi-Fi."
        }
    }
}

private data class ReceiveResult(val ok: Boolean, val message: String, val restart: Boolean = false)

/**
 * TV Livre: fetches the TV's account, favourites and settings. If this phone already has the same
 * account, its favourites become exactly the TV's; otherwise the account is added and the channels
 * load with the TV's favourites marked. Settings that changed restart the app so they take effect.
 */
private suspend fun receiveFrom(
    context: android.content.Context,
    target: SendToTv.Target,
    code: String,
    withFavourites: Boolean,
): ReceiveResult = withContext(Dispatchers.IO) {
    val graph = ServiceLocator.get(context)
    val json = runCatching {
        val body = FormBody.Builder().add("t", target.token).add("code", code).build()
        val request = Request.Builder().url("${target.base}/export").post(body).build()
        graph.httpClient.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            when {
                response.code == 403 -> return@withContext ReceiveResult(false, "Código errado. Confirma os 6 números na TV.")
                response.code == 409 -> return@withContext ReceiveResult(false, "A TV ainda não tem nenhuma conta configurada.")
                !response.isSuccessful -> return@withContext ReceiveResult(false, "A TV não respondeu. Volta a abrir o código QR na TV.")
                else -> org.json.JSONObject(text)
            }
        }
    }.getOrElse {
        return@withContext ReceiveResult(false, "Não chegou à TV. O telemóvel e a TV têm de estar na mesma rede Wi-Fi.")
    }

    val favs = json.optJSONArray("favs")?.let { arr -> (0 until arr.length()).map { arr.optString(it) } }
        .orEmpty().filter { it.isNotBlank() }
        .takeIf { withFavourites }.orEmpty()
    val draft = Source(
        name = json.optString("name").ifBlank { "O meu fornecedor" },
        kind = if (json.optString("kind") == "m3u") SourceKind.M3U else SourceKind.XTREAM,
        url = json.optString("url"),
        username = json.optString("username").takeIf { it.isNotBlank() },
        password = json.optString("password").takeIf { it.isNotBlank() },
        epgUrl = json.optString("epg").takeIf { it.isNotBlank() },
    )
    if (draft.url.isBlank()) return@withContext ReceiveResult(false, "A TV não enviou a conta.")

    fun sameServer(a: String, b: String): Boolean {
        val x = a.trim().toHttpUrlOrNull() ?: return a.trim().trimEnd('/') == b.trim().trimEnd('/')
        val y = b.trim().toHttpUrlOrNull() ?: return false
        return x.host.equals(y.host, ignoreCase = true) && x.port == y.port
    }

    val existing = graph.sourceRepository.observeAll().first().firstOrNull {
        sameServer(it.url, draft.url) && it.username.orEmpty() == draft.username.orEmpty()
    }
    val message: String
    if (existing != null) {
        if (draft.password != null && draft.password != existing.password) {
            graph.sourceRepository.save(existing.copy(password = draft.password))
        }
        if (favs.isNotEmpty()) {
            val wanted = favs.toSet()
            val dao = graph.database.channels()
            for (channel in dao.forSource(existing.id)) {
                val fav = channel.streamId in wanted
                if (channel.favourite != fav) dao.setFavourite(channel.id, fav)
            }
        }
        message = "Favoritos e definições da TV recebidos."
    } else {
        val id = graph.sourceRepository.save(draft)
        val saved = graph.sourceRepository.byId(id)
            ?: return@withContext ReceiveResult(false, "Não foi possível guardar a conta.")
        app.opentv.data.db.PendingFavourites.set(favs)
        runCatching { graph.catalogRepository.syncLive(saved, System.currentTimeMillis()) }
        runCatching { app.opentv.data.repo.FavouriteMemory.offerFor(context, saved) }
        message = "Conta, favoritos e definições da TV recebidos."
    }
    val settingsChanged = app.opentv.pairing.SettingsTransfer.import(context, json.optJSONObject("settings")?.toString())
    ReceiveResult(
        ok = true,
        message = if (settingsChanged) "$message A app vai reiniciar para aplicar as definições." else message,
        restart = settingsChanged,
    )
}

/** Reopens TV Livre from scratch so settings read at start-up take effect. */
private fun restartApp(context: android.content.Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
    context.startActivity(intent)
    Runtime.getRuntime().exit(0)
}
