package com.pafleraf.auraaudiowave.core.vgm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class VGMParserTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun parsesGzippedVgzDetectsChipsAndExportsWav() {
        // Minimal valid VGM v1.50 header + SN76489 tone command + wait + EOF
        val buf = ByteBuffer.allocate(0x60).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("Vgm ".toByteArray(Charsets.US_ASCII)) // 0x00
        buf.putInt(0x60 - 4) // 0x04 EOF offset
        buf.putInt(0x150) // 0x08 Version 1.50
        buf.putInt(3_579_545) // 0x0c SN76489 clock
        buf.putInt(0) // 0x10 YM2413
        buf.putInt(0) // 0x14 GD3 offset
        buf.putInt(44_100 * 4) // 0x18 Total samples (4s)
        buf.putInt(0) // 0x1c Loop offset
        buf.putInt(0) // 0x20 Loop samples
        buf.putInt(60) // 0x24 Rate
        buf.putInt(0) // 0x28 SN FB / shift
        buf.putInt(7_670_454) // 0x2c YM2612 clock
        buf.putInt(0) // 0x30 YM2151
        buf.putInt(0x0c) // 0x34 Data offset (0x34 + 0x0c = 0x40)

        // Commands at 0x40
        buf.position(0x40)
        buf.put(0x50)
        buf.put(0x88.toByte()) // SN ch0 tone low
        buf.put(0x50)
        buf.put(0x90.toByte()) // SN ch0 vol max
        buf.put(0x62) // Wait 735 samples
        buf.put(0x66) // End of sound data

        val vgzBytes = VGMParser.gzip(buf.array())
        val parsed = VGMParser.parse(vgzBytes, fileName = "green_hill_zone.vgz")

        assertTrue(parsed.track.isLocalVgmTrack)
        assertTrue(parsed.track.vgmMetadata?.chips?.contains("YM2612 FM") == true)
        assertTrue(parsed.track.vgmMetadata?.chips?.contains("SN76489 PSG") == true)
        assertEquals("1.50", parsed.track.vgmMetadata?.vgmVersion)
        assertTrue(parsed.pcmSamples.isNotEmpty())

        val wavFile = File(tempFolder.root, "rendered.wav")
        VGMParser.writeWavFile(parsed.pcmSamples, wavFile)
        assertTrue(wavFile.exists() && wavFile.length() > 44)

        val metaTrack = VGMParser.parseMetadataOnly(vgzBytes, fileName = "green_hill_zone.vgz")
        assertEquals(parsed.track.videoId, metaTrack.videoId)
        assertEquals(parsed.track.vgmMetadata?.chips, metaTrack.vgmMetadata?.chips)
    }
}
