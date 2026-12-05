package com.haishinkit.kaiwakit.grok

import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GrokWireTest {
    @Test
    fun credentialsStayInTheAuthorizationHeader() {
        val request = GrokWire.request("test-token", "model+value")
        assertEquals("api.x.ai", request.url.host)
        assertEquals("/v1/realtime", request.url.encodedPath)
        assertEquals("model=model%2Bvalue", request.url.encodedQuery)
        assertEquals("Bearer test-token", request.header("Authorization"))
    }

    @Test
    fun audioUsesCaptureAndPlaybackSampleRates() {
        val settings = GrokWire.decode(GrokWire.setup)
        val audio = settings.getValue("session").jsonObject.getValue("audio").jsonObject
        val input = audio.getValue("input").jsonObject.getValue("format").jsonObject
        val output = audio.getValue("output").jsonObject.getValue("format").jsonObject
        assertEquals(16_000, input.getValue("rate").jsonPrimitive.int)
        assertEquals(24_000, output.getValue("rate").jsonPrimitive.int)
        val append = GrokWire.decode(GrokWire.audio(byteArrayOf(1, 2)))
        assertEquals("input_audio_buffer.append", append.getValue("type").jsonPrimitive.content)
        assertEquals("AQI=", append.getValue("audio").jsonPrimitive.content)
    }

    @Test
    fun speechStartInterruptsOnlyWhenAssistantAudioIsPending() {
        val speechStart = """{"type":"input_audio_buffer.speech_started"}"""
        assertFalse(GrokWire.message(speechStart).interrupted)
        assertTrue(GrokWire.message(speechStart, assistantPlaying = true).interrupted)
    }
}
