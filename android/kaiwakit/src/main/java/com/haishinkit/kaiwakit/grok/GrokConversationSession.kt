package com.haishinkit.kaiwakit.grok

import android.content.Context
import com.haishinkit.kaiwakit.conversation.ConversationSession
import com.haishinkit.kaiwakit.conversation.PCMWebSocketConversationSession
import com.haishinkit.kaiwakit.gemini.AndroidGeminiAudio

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
    configuration: GrokSessionConfiguration,
    audio: AndroidGeminiAudio,
) : ConversationSession by PCMWebSocketConversationSession(
        audio = audio,
        request = { GrokWire.request(configuration.credentialProvider(), configuration.model) },
        setup = GrokWire.setup,
        encodeAudio = GrokWire::audio,
        decode = { GrokWire.message(it, audio.hasPendingPlayback) },
    ) {
    constructor(context: Context, configuration: GrokSessionConfiguration) :
        this(configuration, AndroidGeminiAudio(context.applicationContext))
}
