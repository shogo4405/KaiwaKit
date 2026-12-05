package com.haishinkit.kaiwakit.elevenlabs

import com.haishinkit.kaiwakit.conversation.ConversationEvent
import com.haishinkit.kaiwakit.conversation.PCMWebSocketMessage
import com.haishinkit.kaiwakit.conversation.Speaker
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.io.IOException
import java.util.Base64

internal object ElevenLabsWire {
    private const val HOST = "api.elevenlabs.io"
    private const val PATH = "/v1/convai/conversation"
    const val SETUP = """{"type":"conversation_initiation_client_data"}"""
    private val signedHosts =
        setOf(HOST, "api.eu.residency.elevenlabs.io", "api.in.residency.elevenlabs.io", "api.sg.residency.elevenlabs.io")
    private val playbackRates = setOf(8000, 16000, 22050, 24000, 32000, 44100, 48000)

    fun request(credential: ElevenLabsCredential): Request {
        val url =
            when (credential) {
                is ElevenLabsCredential.AgentId -> {
                    val id = credential.value.trim()
                    require(id.isNotEmpty()) { "Missing ElevenLabs agent ID" }
                    "https://$HOST$PATH".toHttpUrl().newBuilder().addQueryParameter("agent_id", id).build()
                }
                is ElevenLabsCredential.SignedUrl -> {
                    val value = credential.value.trim()
                    val parsed =
                        if (value.startsWith("wss://")) {
                            ("https://" + value.removePrefix("wss://")).toHttpUrlOrNull()
                        } else {
                            null
                        }
                    require(
                        parsed != null && parsed.host in signedHosts && parsed.encodedPath == PATH && parsed.port == 443 &&
                            parsed.username.isEmpty() && parsed.password.isEmpty() && parsed.fragment == null,
                    ) { "Invalid ElevenLabs signed WebSocket URL" }
                    parsed
                }
            }
        return Request.Builder().url(url).build()
    }

    fun audio(bytes: ByteArray): String = buildJsonObject { put("user_audio_chunk", Base64.getEncoder().encodeToString(bytes)) }.toString()

    class Decoder {
        private var lastInterruptionID: Long? = null

        fun message(text: String): PCMWebSocketMessage {
            val event = Json.parseToJsonElement(text).jsonObject
            return when (event.getValue("type").jsonPrimitive.content) {
                "conversation_initiation_metadata" -> {
                    val metadata = event.getValue("conversation_initiation_metadata_event").jsonObject
                    val input = metadata.getValue("user_input_audio_format").jsonPrimitive.content
                    val output = metadata.getValue("agent_output_audio_format").jsonPrimitive.content
                    val rate = output.takeIf { it.startsWith("pcm_") }?.removePrefix("pcm_")?.toIntOrNull()
                    if (input != "pcm_16000" || rate !in playbackRates) throw IOException("Unsupported ElevenLabs PCM format")
                    PCMWebSocketMessage(ready = true, playbackSampleRate = rate)
                }
                "audio" -> {
                    val payload = event.getValue("audio_event").jsonObject
                    val id = payload.getValue("event_id").jsonPrimitive.long
                    if (lastInterruptionID?.let { id <= it } == true) return PCMWebSocketMessage()
                    val encoded = payload.getValue("audio_base_64").jsonPrimitive.content
                    val bytes = Base64.getDecoder().decode(encoded)
                    if (bytes.size % 2 != 0) throw IOException("Invalid ElevenLabs PCM frame")
                    PCMWebSocketMessage(audio = bytes)
                }
                "user_transcript" -> {
                    val transcript = event.getValue("user_transcription_event").jsonObject["user_transcript"]?.jsonPrimitive?.contentOrNull
                    PCMWebSocketMessage(transcript = transcript?.let { ConversationEvent.Transcript(Speaker.USER, it, true) })
                }
                "agent_response" -> {
                    val transcript = event.getValue("agent_response_event").jsonObject["agent_response"]?.jsonPrimitive?.contentOrNull
                    PCMWebSocketMessage(transcript = transcript?.let { ConversationEvent.Transcript(Speaker.ASSISTANT, it, true) })
                }
                "interruption" -> {
                    val id = event.getValue("interruption_event").jsonObject.getValue("event_id").jsonPrimitive.long
                    if (lastInterruptionID?.let { id <= it } == true) return PCMWebSocketMessage()
                    lastInterruptionID = id
                    PCMWebSocketMessage(interrupted = true)
                }
                "ping" -> {
                    val id = event.getValue("ping_event").jsonObject.getValue("event_id").jsonPrimitive.long
                    val pong =
                        buildJsonObject {
                            put("type", "pong")
                            put("event_id", id)
                        }.toString()
                    PCMWebSocketMessage(reply = pong)
                }
                "client_error", "error" -> throw IOException("ElevenLabs reported a conversation error")
                else -> PCMWebSocketMessage()
            }
        }
    }
}
