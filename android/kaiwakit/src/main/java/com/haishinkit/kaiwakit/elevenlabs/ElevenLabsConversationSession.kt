package com.haishinkit.kaiwakit.elevenlabs

import android.content.Context
import com.haishinkit.kaiwakit.conversation.ConversationSession
import com.haishinkit.kaiwakit.conversation.PCMWebSocketConversationSession
import com.haishinkit.kaiwakit.gemini.AndroidGeminiAudio

/** Use a public agent ID or a short-lived signed WebSocket URL issued by your server. */
sealed interface ElevenLabsCredential {
    class AgentId(val value: String) : ElevenLabsCredential

    class SignedUrl(val value: String) : ElevenLabsCredential
}

/** A voice call with an ElevenLabs agent. Supports 16 kHz PCM capture and PCM playback. */
class ElevenLabsConversationSession(
    context: Context,
    credential: ElevenLabsCredential,
) : ConversationSession by PCMWebSocketConversationSession(
        audio = AndroidGeminiAudio(context.applicationContext),
        request = { ElevenLabsWire.request(credential) },
        setup = ElevenLabsWire.SETUP,
        encodeAudio = ElevenLabsWire::audio,
        decode = ElevenLabsWire.Decoder()::message,
    )
