package com.haishinkit.kaiwakit.grok

import android.content.Context
import com.haishinkit.kaiwakit.conversation.ConversationEvent
import com.haishinkit.kaiwakit.conversation.ConversationRunner
import com.haishinkit.kaiwakit.conversation.ConversationSession
import com.haishinkit.kaiwakit.conversation.Speaker
import com.haishinkit.kaiwakit.gemini.AndroidGeminiAudio
import com.haishinkit.kaiwakit.gemini.GeminiAudio
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.IOException
import java.util.Base64

/** The bearer credential is an ephemeral token or an xAI API key for local development. */
class GrokSessionConfiguration(
    val credentialProvider: suspend () -> String,
    val model: String = DEFAULT_MODEL,
) {
    companion object {
        const val DEFAULT_MODEL = "grok-voice-latest"
    }
}

/** Grok Speech to Speech over WebSocket. The host owns microphone permission and audio routing. */
class GrokConversationSession private constructor(
    private val configuration: GrokSessionConfiguration,
    private val audio: GeminiAudio,
) : ConversationSession {
    constructor(context: Context, configuration: GrokSessionConfiguration) :
        this(configuration, AndroidGeminiAudio(context.applicationContext))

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
                        val credential = configuration.credentialProvider()
                        val connection = client.newWebSocket(GrokWire.request(credential, configuration.model), GrokListener(incoming))
                        socket = connection
                        send(connection, GrokWire.setup)
                        while (handle(incoming.receive()) != "session.updated") {
                            // Await acknowledgement of the audio format before starting capture.
                        }
                        connection
                    }
                val capture = audio.start(this)
                launch { for (bytes in capture) send(connected, GrokWire.audio(bytes)) }
                ready()
                while (true) handle(incoming.receive())
            } finally {
                socket?.cancel()
                incoming.cancel()
                audio.close()
            }
        }

    private fun handle(text: String): String {
        val event = GrokWire.decode(text)
        val type = event.getValue("type").jsonPrimitive.content
        when (type) {
            "response.output_audio.delta", "response.audio.delta" -> {
                val bytes = Base64.getDecoder().decode(event.getValue("delta").jsonPrimitive.content)
                if (bytes.size % 2 != 0) throw IOException("Invalid Grok PCM frame")
                audio.play(bytes)
            }
            "conversation.item.input_audio_transcription.completed" -> {
                event["transcript"]?.jsonPrimitive?.contentOrNull?.let { emitTranscript(Speaker.USER, it) }
            }
            "response.output_audio_transcript.done", "response.audio_transcript.done" -> {
                event["transcript"]?.jsonPrimitive?.contentOrNull?.let { emitTranscript(Speaker.ASSISTANT, it) }
            }
            "input_audio_buffer.speech_started" -> {
                audio.interrupt()
                runner.emit(ConversationEvent.Interrupted)
            }
            "response.done" -> {
                if (event["response"]?.jsonObject?.get("status")?.jsonPrimitive?.contentOrNull == "failed") {
                    throw IOException("Grok response failed")
                }
            }
            "error" -> throw IOException("Grok reported a Speech to Speech API error")
        }
        return type
    }

    private fun emitTranscript(
        speaker: Speaker,
        text: String,
    ) {
        if (text.length > 65_536) throw IOException("Grok transcript is too large")
        if (text.isNotEmpty()) runner.emit(ConversationEvent.Transcript(speaker, text, true))
    }

    private fun send(
        socket: WebSocket,
        message: String,
    ) {
        if (socket.queueSize() > 256 * 1024 || !socket.send(message)) {
            throw IOException("Unable to send Grok audio")
        }
    }

    private class GrokListener(private val incoming: Channel<String>) : WebSocketListener() {
        override fun onMessage(
            webSocket: WebSocket,
            text: String,
        ) {
            if (text.length > 1024 * 1024 || incoming.trySend(text).isFailure) {
                incoming.close(IOException("Grok message exceeds the receive capacity"))
                webSocket.cancel()
            }
        }

        override fun onClosing(
            webSocket: WebSocket,
            code: Int,
            reason: String,
        ) {
            incoming.close(IOException("Grok connection closed"))
        }

        override fun onFailure(
            webSocket: WebSocket,
            t: Throwable,
            response: Response?,
        ) {
            incoming.close(IOException("Grok connection failed"))
        }
    }

    private companion object {
        val client = OkHttpClient.Builder().followRedirects(false).build()
    }
}
