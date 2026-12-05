package com.haishinkit.kaiwakit.conversation

import com.haishinkit.kaiwakit.gemini.AndroidGeminiAudio
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.IOException

internal data class PCMWebSocketMessage(
    val ready: Boolean = false,
    val playbackSampleRate: Int? = null,
    val audio: ByteArray? = null,
    val transcript: ConversationEvent.Transcript? = null,
    val interrupted: Boolean = false,
    val reply: String? = null,
)

internal class PCMWebSocketConversationSession(
    private val audio: AndroidGeminiAudio,
    private val request: suspend () -> Request,
    private val setup: String,
    private val encodeAudio: (ByteArray) -> String,
    private val decode: (String) -> PCMWebSocketMessage,
) : ConversationSession {
    override val state get() = runner.state
    override val failure get() = runner.failure
    override val events get() = runner.events
    private val runner = ConversationRunner { ready -> execute(ready) }

    override suspend fun connect() = runner.connect()

    override suspend fun close() = runner.close()

    override fun setMicrophoneEnabled(enabled: Boolean) = audio.setMicrophoneEnabled(enabled)

    private suspend fun execute(ready: () -> Unit): Unit =
        coroutineScope {
            val incoming = Channel<String>(64)
            var socket: WebSocket? = null
            try {
                val connected =
                    withTimeout(30_000) {
                        val connection = client.newWebSocket(request(), Listener(incoming))
                        socket = connection
                        send(connection, setup)
                        var message = receive(connection, incoming)
                        while (!message.ready) message = receive(connection, incoming)
                        message.playbackSampleRate?.let(audio::setPlaybackSampleRate)
                        connection
                    }
                val capture = audio.start(this)
                val sender = launch { for (bytes in capture) send(connected, encodeAudio(bytes)) }
                try {
                    ready()
                    for (text in incoming) handle(decodeAndReply(connected, text))
                } finally {
                    sender.cancel()
                }
            } finally {
                socket?.cancel()
                incoming.cancel()
                audio.close()
            }
        }

    private suspend fun receive(
        socket: WebSocket,
        incoming: Channel<String>,
    ): PCMWebSocketMessage {
        return decodeAndReply(socket, incoming.receive())
    }

    private fun decodeAndReply(
        socket: WebSocket,
        text: String,
    ): PCMWebSocketMessage {
        val message = decode(text)
        message.reply?.let { send(socket, it) }
        return message
    }

    private fun handle(message: PCMWebSocketMessage) {
        if (message.interrupted) {
            audio.interrupt()
            runner.emit(ConversationEvent.Interrupted)
        }
        message.audio?.let(audio::play)
        message.transcript?.let {
            if (it.text.length > 65_536) throw IOException("Conversation transcript is too large")
            if (it.text.isNotEmpty()) runner.emit(it)
        }
    }

    private fun send(
        socket: WebSocket,
        message: String,
    ) {
        if (socket.queueSize() > 256 * 1024 || !socket.send(message)) {
            throw IOException("Unable to send a conversation message")
        }
    }

    private class Listener(private val incoming: Channel<String>) : WebSocketListener() {
        override fun onMessage(
            webSocket: WebSocket,
            text: String,
        ) {
            if (text.length > 1024 * 1024 || incoming.trySend(text).isFailure) {
                incoming.close(IOException("WebSocket message exceeds the receive capacity"))
                webSocket.cancel()
            }
        }

        override fun onClosing(
            webSocket: WebSocket,
            code: Int,
            reason: String,
        ) {
            if (code == 1000) incoming.close() else incoming.close(IOException("WebSocket connection closed"))
        }

        override fun onFailure(
            webSocket: WebSocket,
            t: Throwable,
            response: Response?,
        ) {
            incoming.close(IOException("WebSocket connection failed"))
        }
    }

    private companion object {
        val client = OkHttpClient.Builder().followRedirects(false).build()
    }
}
