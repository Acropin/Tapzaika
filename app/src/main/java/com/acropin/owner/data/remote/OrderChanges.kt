package com.acropin.owner.data.remote

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/** Messages are invalidations only. Always read the authorized HTTP projection. */
internal object OrderChanges {
    private val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .pingInterval(45, TimeUnit.SECONDS).connectTimeout(8, TimeUnit.SECONDS).build()

    suspend fun watch(origin: String, slug: String, token: String, refresh: suspend () -> Boolean) {
        if (!origin.startsWith("https://") || !slug.matches(Regex("[a-z0-9_-]{1,80}")) ||
            !token.matches(Regex("[a-fA-F0-9]{64}"))) return
        val request = runCatching {
            Request.Builder().url(origin.trimEnd('/') + "/ws?business=$slug&feed=owner")
                .header("Authorization", "Bearer $token").build()
        }.getOrNull() ?: return
        var retryMs = 15_000L
        while (currentCoroutineContext().isActive) {
            val signals = Channel<Boolean>(Channel.CONFLATED)
            val socket = client.newWebSocket(request, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) { signals.trySend(true) }
                override fun onMessage(webSocket: WebSocket, text: String) {
                    when (text) {
                        "{\"type\":\"orders:changed\"}" -> signals.trySend(true)
                        "{\"type\":\"access:revoked\"}" -> signals.close()
                    }
                }
                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, null)
                    signals.close()
                }
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { signals.close() }
            })
            try {
                var interval = 120_000L
                while (currentCoroutineContext().isActive) {
                    val connected = withTimeoutOrNull(interval) { signals.receiveCatching().getOrNull() ?: false } ?: true
                    if (!connected) break
                    // Coalesce a burst of kitchen edits into one refresh.
                    delay(200)
                    signals.tryReceive()
                    val ok = refresh()
                    if (ok) retryMs = 15_000L
                    interval = if (ok) 120_000L else retryMs
                    if (!ok) retryMs = (retryMs * 2).coerceAtMost(120_000L)
                }
            } finally {
                signals.cancel()
                socket.cancel()
            }
            // A close may mean access was revoked. Recheck before reconnecting.
            refresh()
            delay(retryMs)
            retryMs = (retryMs * 2).coerceAtMost(120_000L)
        }
    }
}
