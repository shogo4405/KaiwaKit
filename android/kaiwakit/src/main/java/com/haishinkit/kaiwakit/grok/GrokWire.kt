package com.haishinkit.kaiwakit.grok

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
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

    fun decode(text: String) = Json.parseToJsonElement(text).jsonObject
}
