package com.apptransmissor.app

import com.apptransmissor.app.transmit.protocol.MessageCodec
import com.apptransmissor.app.transmit.protocol.RemoteCommand
import com.apptransmissor.app.transmit.protocol.RemoteEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MessageCodecTest {

    @Test
    fun playCommandRoundTrip() {
        val command = RemoteCommand.Play(
            url = "https://exemplo.com/video.m3u8",
            mimeType = "application/x-mpegURL",
            title = "Filme",
            positionMs = 15_000L,
            audioLanguage = "pt-BR",
            subtitleLanguage = "pt-BR",
            qualityHeight = 1080
        )

        val decoded = MessageCodec.decodeCommand(MessageCodec.encodeCommand(command))

        assertEquals(command, decoded)
    }

    @Test
    fun pauseResumeSeekRoundTrip() {
        listOf(
            RemoteCommand.Pause(1000L),
            RemoteCommand.Resume(2000L),
            RemoteCommand.Seek(30_000L),
            RemoteCommand.SetVolume(0.5f),
            RemoteCommand.SetQuality(720),
            RemoteCommand.SetAudio("en"),
            RemoteCommand.SetSubtitle(null),
            RemoteCommand.Stop
        ).forEach { command ->
            assertEquals(command, MessageCodec.decodeCommand(MessageCodec.encodeCommand(command)))
        }
    }

    @Test
    fun stateEventRoundTrip() {
        val event = RemoteEvent.State(
            positionMs = 1234L,
            durationMs = 90_000L,
            bufferedMs = 5000L,
            isPlaying = true,
            volume = 0.8f,
            title = "Série • Episódio 1"
        )

        assertEquals(event, MessageCodec.decodeEvent(MessageCodec.encodeEvent(event)))
    }

    @Test
    fun invalidJsonReturnsNull() {
        assertNull(MessageCodec.decodeCommand("isto não é json"))
        assertNull(MessageCodec.decodeEvent("{}"))
    }
}
