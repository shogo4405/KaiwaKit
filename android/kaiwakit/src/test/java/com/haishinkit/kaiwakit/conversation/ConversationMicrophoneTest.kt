package com.haishinkit.kaiwakit.conversation

import com.haishinkit.media.MediaBuffer
import com.haishinkit.media.MediaMixer
import com.haishinkit.media.MediaType
import com.haishinkit.media.audio.PcmAudioFormat
import com.haishinkit.media.source.PcmAudioSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationMicrophoneTest {
    @Test fun exposesTheSourcePcmFormatToTheMixer() {
        val source = FakeRecorder(PcmAudioFormat(44100, 2))
        val microphone: PcmAudioSource = ConversationMicrophone(source)
        assertEquals(source.audioFormat, microphone.audioFormat)
    }

    @Test fun closesTheRecorderOwnerAfterAnInternalReplacement() =
        runBlocking {
            val source = FakeRecorder()
            val microphone = ConversationMicrophone(source)
            source.replaceRecorder()
            assertTrue(microphone.close().isSuccess)
            assertEquals(listOf(2), source.releasedRecorders)
            assertTrue(microphone.close().isSuccess)
            assertEquals(1, source.closeCount)
        }

    @Test fun closedMicrophoneDoesNotResumeReading() =
        runBlocking {
            val source = FakeRecorder()
            val microphone = ConversationMicrophone(source)
            microphone.close().getOrThrow()
            val buffer = microphone.read(4)
            assertNull(buffer.payload)
            assertEquals(4, buffer.index)
            assertEquals(0, source.readCount)
        }

    @Test fun propagatesMuteBeforeReading() {
        val source = FakeRecorder()
        val microphone = ConversationMicrophone(source)
        microphone.isMuted = true
        microphone.read(4)
        assertTrue(source.mutedWhenRead)
        assertEquals(1, source.readCount)
    }

    private class FakeRecorder(override val audioFormat: PcmAudioFormat = PcmAudioFormat(48000, 1)) : PcmAudioSource {
        override var isMuted = false
        var readCount = 0
        var closeCount = 0
        var mutedWhenRead = false
        val releasedRecorders = mutableListOf<Int>()
        private var recorderId = 1

        fun replaceRecorder() {
            recorderId++
        }

        override suspend fun open(mixer: MediaMixer) = Result.success(Unit)

        override suspend fun close(): Result<Unit> {
            closeCount++
            releasedRecorders.add(recorderId)
            return Result.success(Unit)
        }

        override fun read(track: Int): MediaBuffer {
            readCount++
            mutedWhenRead = isMuted
            return MediaBuffer(type = MediaType.AUDIO, index = track)
        }
    }
}
