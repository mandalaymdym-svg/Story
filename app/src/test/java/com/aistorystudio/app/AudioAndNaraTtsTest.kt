package com.aistorystudio.app

import com.aistorystudio.app.core.common.StudioAudioStorage
import com.aistorystudio.app.data.remote.GradioSchemaInspector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AudioAndNaraTtsTest {

    private val inspector = GradioSchemaInspector()

    @Test
    fun gradioSchemaInspector_discoversEndpointSpeedAndVoicesDynamically() {
        val sampleSchema = """
            {
              "named_endpoints": {
                "/synthesize_speech": {
                  "parameters": [
                    {
                      "label": "Myanmar Text",
                      "parameter_name": "text",
                      "type": { "type": "string" }
                    },
                    {
                      "label": "Voice",
                      "parameter_name": "voice",
                      "type": {
                        "type": "string",
                        "enum": ["shoon", "thazin", "ko-banyar"]
                      }
                    },
                    {
                      "label": "Speaking Speed",
                      "parameter_name": "speed",
                      "minimum": 0.75,
                      "maximum": 1.35,
                      "type": { "type": "number" }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val result = inspector.parseSchema(sampleSchema)
        assertTrue(result.isSuccess)
        val caps = result.getOrThrow()
        assertEquals("synthesize_speech", caps.endpointName)
        assertTrue(caps.supportsSpeed)
        assertEquals(3, caps.parameterNames.size)
        assertEquals(0.75f, caps.minSpeed, 0.01f)
        assertEquals(1.35f, caps.maxSpeed, 0.01f)
        assertEquals(3, caps.voices.size)
        assertEquals("shoon", caps.voices.first().voiceId)
    }

    @Test
    fun gradioSchemaInspector_rejectsEmptyOrInvalidSchema() {
        assertTrue(inspector.parseSchema("").isFailure)
        assertTrue(inspector.parseSchema("{}").isFailure)
        assertFalse(inspector.parseSchema("not-json").isSuccess)
    }

    @Test
    fun studioAudioStorage_measuresExactWavDurationFromHeaderAndPcmData() {
        val sampleRate = 24000
        val channels = 1
        val durationSec = 2
        val numSamples = sampleRate * channels * durationSec
        val dataBytes = numSamples * 2
        val out = ByteArrayOutputStream()
        fun writeAscii(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        fun writeIntLE(v: Int) = out.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array())
        fun writeShortLE(v: Short) = out.write(ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(v).array())

        writeAscii("RIFF")
        writeIntLE(36 + dataBytes)
        writeAscii("WAVE")
        writeAscii("fmt ")
        writeIntLE(16)
        writeShortLE(1) // PCM
        writeShortLE(channels.toShort())
        writeIntLE(sampleRate)
        writeIntLE(sampleRate * channels * 2)
        writeShortLE((channels * 2).toShort())
        writeShortLE(16)
        writeAscii("data")
        writeIntLE(dataBytes)
        out.write(ByteArray(dataBytes))

        val wavFile = File.createTempFile("studio_test_", ".wav")
        try {
            wavFile.writeBytes(out.toByteArray())
            val meta = StudioAudioStorage.analyzeAudioFile(wavFile)
            assertEquals(2000L, meta.durationMs)
            assertEquals(sampleRate, meta.sampleRate)
            assertEquals(channels, meta.channelCount)
        } finally {
            wavFile.delete()
        }
    }
}
