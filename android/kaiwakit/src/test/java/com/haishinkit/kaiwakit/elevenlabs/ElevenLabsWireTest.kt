package com.haishinkit.kaiwakit.elevenlabs

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ElevenLabsWireTest {
    @Test
    fun signedUrlsUseTheElevenLabsAgentEndpoint() {
        val url = "wss://api.elevenlabs.io/v1/convai/conversation?conversation_signature=test"
        val request = ElevenLabsWire.request(ElevenLabsCredential.SignedUrl(url))
        assertEquals("api.elevenlabs.io", request.url.host)
        assertEquals("test", request.url.queryParameter("conversation_signature"))
        assertEquals("agent+test", ElevenLabsWire.request(ElevenLabsCredential.AgentId("agent+test")).url.queryParameter("agent_id"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsSignedUrlsForOtherHosts() {
        ElevenLabsWire.request(ElevenLabsCredential.SignedUrl("wss://example.com/v1/convai/conversation"))
    }

    @Test
    fun readsPlaybackRateAndRepliesToPing() {
        val metadata =
            """{"type":"conversation_initiation_metadata","conversation_initiation_metadata_event":
               {"user_input_audio_format":"pcm_16000","agent_output_audio_format":"pcm_44100"}}"""
        val decoder = ElevenLabsWire.Decoder()
        val ready = decoder.message(metadata)
        assertTrue(ready.ready)
        assertEquals(44_100, checkNotNull(ready.playbackSampleRate))
        val ping = decoder.message("""{"type":"ping","ping_event":{"event_id":7}}""")
        val pong = Json.parseToJsonElement(checkNotNull(ping.reply)).jsonObject
        assertEquals("pong", pong.getValue("type").jsonPrimitive.content)
        assertEquals(7, pong.getValue("event_id").jsonPrimitive.int)
    }

    @Test
    fun discardsAudioAtOrBeforeTheLastInterruption() {
        val decoder = ElevenLabsWire.Decoder()
        val audio = """{"type":"audio","audio_event":{"audio_base_64":"AQI=","event_id":10}}"""
        assertTrue(decoder.message(audio).audio != null)
        assertTrue(decoder.message("""{"type":"interruption","interruption_event":{"event_id":10}}""").interrupted)
        assertEquals(null, decoder.message(audio).audio)
        assertTrue(decoder.message(audio.replace(":10", ":11")).audio != null)
    }

    @Test(expected = IOException::class)
    fun rejectsNonPcmCaptureFormats() {
        val metadata =
            """{"type":"conversation_initiation_metadata","conversation_initiation_metadata_event":
               {"user_input_audio_format":"ulaw_8000","agent_output_audio_format":"pcm_16000"}}"""
        ElevenLabsWire.Decoder().message(metadata)
    }
}
