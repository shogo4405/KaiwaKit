package com.haishinkit.kaiwakit.grok

import com.haishinkit.kaiwakit.conversation.ConversationEvent
import com.haishinkit.kaiwakit.conversation.PCMWebSocketMessage
import com.haishinkit.kaiwakit.conversation.Speaker
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.IOException
import java.util.Base64

internal object GrokWire {
    fun request(
        credential: String,
        model: String,
    ): Request {
        val bearer = credential.trim()
        require(bearer.isNotEmpty() && bearer.all { it in '!'..'~' }) { "Invalid Grok credential" }
        require(model.isNotBlank()) { "Missing Grok model" }
        val url = "https://api.x.ai/v1/realtime".toHttpUrl().newBuilder().addQueryParameter("model", model.trim()).build()
        return Request.Builder().url(url).header("Authorization", "Bearer $bearer").build()
    }

    val setup =
        """
        {
          "type": "session.update",
          "session": {
            "voice": "eve",
            "turn_detection": {"type": "server_vad"},
            "audio": {
              "input": {"format": {"type": "audio/pcm", "rate": 16000}, "transcription": {"model": "grok-transcribe"}},
              "output": {"format": {"type": "audio/pcm", "rate": 24000}}
            }
          }
        }
        """.trimIndent()

    fun audio(bytes: ByteArray): String =
        buildJsonObject {
            put("type", "input_audio_buffer.append")
            put("audio", Base64.getEncoder().encodeToString(bytes))
        }.toString()

    fun message(
        text: String,
        assistantPlaying: Boolean = false,
    ): PCMWebSocketMessage {
        val event = decode(text)
        val type = event.getValue("type").jsonPrimitive.content
        return when (type) {
            "session.updated" -> PCMWebSocketMessage(ready = true)
            "response.output_audio.delta", "response.audio.delta" -> {
                val bytes = Base64.getDecoder().decode(event.getValue("delta").jsonPrimitive.content)
                if (bytes.size % 2 != 0) throw IOException("Invalid Grok PCM frame")
                PCMWebSocketMessage(audio = bytes)
            }
            "conversation.item.input_audio_transcription.completed",
            "response.output_audio_transcript.done",
            "response.audio_transcript.done",
            -> {
                val speaker = if (type.startsWith("conversation.")) Speaker.USER else Speaker.ASSISTANT
                val transcript = event["transcript"]?.jsonPrimitive?.contentOrNull
                PCMWebSocketMessage(transcript = transcript?.let { ConversationEvent.Transcript(speaker, it, true) })
            }
            "input_audio_buffer.speech_started" -> PCMWebSocketMessage(interrupted = assistantPlaying)
            "response.done" -> {
                if (event["response"]?.jsonObject?.get("status")?.jsonPrimitive?.contentOrNull == "failed") {
                    throw IOException("Grok response failed")
                }
                PCMWebSocketMessage()
            }
            "error" -> throw IOException("Grok reported a Speech to Speech API error")
            else -> PCMWebSocketMessage()
        }
    }

    fun decode(text: String) = Json.parseToJsonElement(text).jsonObject
}
