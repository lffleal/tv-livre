/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.player

import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Turns a [PlaybackException] into something a person can act on.
 *
 * "ERROR_CODE_IO_BAD_HTTP_STATUS" tells a user nothing. Worse, the habit of showing a raw
 * error code on screen is what led one player to *remove* its 403 display entirely as a
 * "fix" — hiding the symptom while the stream still failed. The right answer is to say what
 * probably went wrong and what to try.
 */
@OptIn(UnstableApi::class)
object PlaybackErrors {

    fun describe(error: PlaybackException): String {
        (error.cause as? HttpDataSource.InvalidResponseCodeException)?.let {
            return describeHttpStatus(it.responseCode)
        }
        if (error.cause is UnknownHostException) {
            return "Não foi possível chegar ao servidor. Confirma que a Internet está ligada."
        }
        if (error.cause is SocketTimeoutException) {
            return "O servidor deixou de responder."
        }

        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "Perdeu-se a ligação ao servidor."

            PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE ->
                "O servidor enviou uma página em vez do canal. A conta pode ter expirado."

            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
                "A emissão deste canal chegou estragada."

            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
                "Este aparelho não consegue mostrar este canal. Experimenta outra qualidade."

            PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW ->
                "A emissão ficou atrasada."

            else -> "O canal falhou (${error.errorCodeName})."
        }
    }

    fun describeHttpStatus(code: Int): String = when (code) {
        // TV Livre: these panels answer 401/403 when the account's only connection is still busy
        // (another device, or the previous channel not released yet) — not for a wrong password.
        401, 403 -> "O servidor recusou a ligação ($code). Normalmente a conta está a ser usada " +
            "noutro aparelho ou o canal anterior ainda não fechou."
        404, 410 -> "Este canal já não existe no servidor. Atualiza a lista de canais."
        429 -> "O fornecedor está a limitar os pedidos deste aparelho."
        in 500..599 -> "O servidor do fornecedor está com problemas ($code)."
        else -> "O servidor respondeu com o erro $code."
    }
}
