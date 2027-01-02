package com.pafleraf.auraaudiowave.core.vgm

import com.pafleraf.auraaudiowave.core.models.Track
import com.pafleraf.auraaudiowave.core.models.TrackSourceMode
import com.pafleraf.auraaudiowave.core.models.VgmMetadata
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

sealed class VGMParserException(message: String) : Exception(message) {
    class FileTooSmall(name: String) :
        VGMParserException("El archivo \"$name\" es demasiado pequeño para ser un VGM válido.")

    class InvalidMagicHeader(name: String) :
        VGMParserException("El archivo \"$name\" no tiene una cabecera VGM/VGZ válida (firma \"Vgm \" no encontrada).")

    class GzipDecompressionFailed(name: String) :
        VGMParserException("No se pudo descomprimir el archivo GZIP \"$name\".")

    class FileTooLarge(name: String, maxBytes: Int) :
        VGMParserException("El archivo \"$name\" supera el límite máximo permitido (${maxBytes / (1024 * 1024)} MB).")
}

data class ParsedVGMFile(
    val track: Track,
    val pcmSamples: FloatArray,
    val sampleRate: Int,
    val synthesizedDurationSeconds: Double,
)

/**
 * Pure Kotlin parser & 44.1 kHz synthesizer for `.vgm` and GZIP-compressed `.vgz` files.
 * Ported faithfully from AuraTubeMac's VGMParser.swift, with 18 retro sound chips detection,
 * GD3 UTF-16LE tag parsing, and 16-bit WAV export for Media3 + DynamicsProcessing DSP playback.
 */
object VGMParser {
    const val SAMPLE_RATE: Int = 44_100
    const val SAMPLE_RATE_DOUBLE: Double = 44_100.0
    const val MAX_DECOMPRESSED_BYTES: Int = 16 * 1024 * 1024 // 16 MB safety guard

    fun maybeDecompressGzip(data: ByteArray, fileName: String = "file.vgz"): ByteArray {
        if (data.size < 2) return data
        val b0 = data[0].toInt() and 0xff
        val b1 = data[1].toInt() and 0xff
        if (b0 != 0x1f || b1 != 0x8b) {
            if (data.size > MAX_DECOMPRESSED_BYTES) {
                throw VGMParserException.FileTooLarge(fileName, MAX_DECOMPRESSED_BYTES)
            }
            return data
        }
        return gunzip(data, fileName)
    }

    fun gunzip(data: ByteArray, fileName: String = "file.vgz"): ByteArray {
        if (data.isEmpty()) return ByteArray(0)
        return try {
            GZIPInputStream(ByteArrayInputStream(data)).use { gis ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = gis.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_DECOMPRESSED_BYTES) {
                        throw VGMParserException.FileTooLarge(fileName, MAX_DECOMPRESSED_BYTES)
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
        } catch (e: VGMParserException) {
            throw e
        } catch (_: Exception) {
            throw VGMParserException.GzipDecompressionFailed(fileName)
        }
    }

    fun gzip(data: ByteArray): ByteArray {
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { it.write(data) }
        return baos.toByteArray()
    }

    /**
     * Fast metadata-only parse (validates VGM header, detects sound chips, parses GD3 tags)
     * without synthesizing PCM audio. Ideal for batch `.zip` archive imports so WAV files
     * are rendered lazily on demand.
     */
    fun parseMetadataOnly(
        rawData: ByteArray,
        fileName: String,
        cachedFileUri: String? = null,
        coverArtUrl: String? = null,
        nowMs: Long = System.currentTimeMillis(),
    ): Track {
        val header = parseHeader(rawData, fileName)
        val durationSec = if (header.totalSamples > 0L) {
            max(1.0, (header.totalSamples.toDouble() / SAMPLE_RATE_DOUBLE).roundToInt().toDouble())
        } else {
            120.0
        }
        return buildTrack(
            header = header,
            rawSize = rawData.size,
            fileName = fileName,
            cachedFileUri = cachedFileUri,
            coverArtUrl = coverArtUrl,
            durationSeconds = durationSec,
            nowMs = nowMs,
        )
    }

    fun parse(
        rawData: ByteArray,
        fileName: String,
        cachedFileUri: String? = null,
        coverArtUrl: String? = null,
        nowMs: Long = System.currentTimeMillis(),
    ): ParsedVGMFile {
        val header = parseHeader(rawData, fileName)

        val (samples, synthDuration) = synthesizePcm(
            bytes = header.bytes,
            dataOffset = header.dataOffset,
            totalSamplesHeader = header.totalSamples.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            snClock = header.detected.snClock,
        )

        val headerDuration = if (header.totalSamples > 0L) {
            max(1.0, (header.totalSamples.toDouble() / SAMPLE_RATE_DOUBLE).roundToInt().toDouble())
        } else {
            synthDuration
        }

        val track = buildTrack(
            header = header,
            rawSize = rawData.size,
            fileName = fileName,
            cachedFileUri = cachedFileUri,
            coverArtUrl = coverArtUrl,
            durationSeconds = headerDuration,
            nowMs = nowMs,
        )

        return ParsedVGMFile(
            track = track,
            pcmSamples = samples,
            sampleRate = SAMPLE_RATE,
            synthesizedDurationSeconds = synthDuration,
        )
    }

    private data class ParsedHeader(
        val bytes: ByteArray,
        val vgmVersion: String,
        val dataOffset: Int,
        val totalSamples: Long,
        val loopSamples: Long,
        val detected: DetectedChips,
        val gd3: Gd3Tags?,
    )

    private fun parseHeader(rawData: ByteArray, fileName: String): ParsedHeader {
        val bytes = maybeDecompressGzip(rawData, fileName)
        if (bytes.size < 64) throw VGMParserException.FileTooSmall(fileName)

        // Verify "Vgm " signature
        if (bytes[0].toInt() != 0x56 || bytes[1].toInt() != 0x67 ||
            bytes[2].toInt() != 0x6d || bytes[3].toInt() != 0x20
        ) {
            throw VGMParserException.InvalidMagicHeader(fileName)
        }

        val versionBcd = readUInt32LE(bytes, 0x08)
        val vgmVersion = formatBcdVersion(versionBcd)

        val gd3RelOffset = readUInt32LE(bytes, 0x14)
        val gd3AbsOffsetLong = if (gd3RelOffset > 0L) 0x14L + gd3RelOffset else 0L
        val gd3AbsOffset = if (gd3AbsOffsetLong in 1L until bytes.size.toLong()) gd3AbsOffsetLong.toInt() else 0

        val totalSamples = readUInt32LE(bytes, 0x18)
        val loopSamples = readUInt32LE(bytes, 0x20)

        var dataOffset = 0x40
        if (versionBcd >= 0x150L && bytes.size >= 0x38) {
            val relData = readUInt32LE(bytes, 0x34)
            val candidateOffset = 0x34L + relData
            if (relData > 0L && candidateOffset in 0x40L until bytes.size.toLong()) {
                dataOffset = candidateOffset.toInt()
            }
        }

        val detected = detectChips(bytes, dataOffset)
        val gd3 = parseGd3Tags(bytes, gd3AbsOffset)

        return ParsedHeader(
            bytes = bytes,
            vgmVersion = vgmVersion,
            dataOffset = dataOffset,
            totalSamples = totalSamples,
            loopSamples = loopSamples,
            detected = detected,
            gd3 = gd3,
        )
    }

    private fun buildTrack(
        header: ParsedHeader,
        rawSize: Int,
        fileName: String,
        cachedFileUri: String?,
        coverArtUrl: String?,
        durationSeconds: Double,
        nowMs: Long,
    ): Track {
        val gd3 = header.gd3
        val cleanFileName = fileName
            .replace(Regex("""\.(vgm|vgz)$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[_-]+"""), " ")
            .trim()

        val trackTitle = gd3?.trackNameEn?.nonEmpty()
            ?: gd3?.trackNameJp?.nonEmpty()
            ?: cleanFileName.nonEmpty()
            ?: "Pista VGM Local"
        val gameTitle = gd3?.gameNameEn?.nonEmpty() ?: gd3?.gameNameJp?.nonEmpty() ?: ""
        val systemName = gd3?.systemNameEn?.nonEmpty() ?: gd3?.systemNameJp?.nonEmpty() ?: "Retro Sound Hardware"
        val authorName = gd3?.authorEn?.nonEmpty()
            ?: gd3?.authorJp?.nonEmpty()
            ?: if (gameTitle.isEmpty()) systemName else "$gameTitle ($systemName)"

        val metadata = VgmMetadata(
            gameTitle = gameTitle.nonEmpty(),
            systemName = systemName.nonEmpty(),
            chips = header.detected.chips,
            releaseDate = gd3?.releaseDate?.nonEmpty(),
            vgmVersion = header.vgmVersion,
            loopSamples = header.loopSamples.takeIf { it > 0L && it <= Int.MAX_VALUE }?.toInt(),
            fileName = fileName,
            notes = gd3?.notes?.nonEmpty(),
        )

        val slug = makeSlug(fileName)
        val videoId = "vgm-$slug-$rawSize"
        val displayTitle = if (gameTitle.isNotEmpty() && !trackTitle.contains(gameTitle, ignoreCase = true)) {
            "$trackTitle — $gameTitle"
        } else {
            trackTitle
        }

        return Track(
            videoId = videoId,
            url = "vgm://$fileName",
            title = displayTitle,
            author = authorName,
            durationSeconds = durationSeconds,
            thumbnailUrl = coverArtUrl.orEmpty(),
            audioStreamUrl = cachedFileUri,
            sourceMode = TrackSourceMode.SYNTH,
            addedAt = nowMs,
            isLocalVgm = true,
            vgmMetadata = metadata,
        )
    }

    /**
     * Writes 44.1 kHz Mono 16-bit PCM WAV to disk so Media3 ExoPlayer plays it natively
     * with full DynamicsProcessing DSP, speed control, seeking, and MediaSession integration.
     */
    fun writeWavFile(samples: FloatArray, destination: File, sampleRate: Int = SAMPLE_RATE) {
        destination.parentFile?.mkdirs()
        val numChannels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * numChannels * (bitsPerSample / 8)
        val blockAlign = numChannels * (bitsPerSample / 8)
        val dataSize = samples.size * 2
        val chunkSize = 36 + dataSize

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(chunkSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM subchunk size
            putShort(1) // PCM format
            putShort(numChannels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        val pcmBytes = ByteArray(dataSize)
        var offset = 0
        for (s in samples) {
            val clamped = s.coerceIn(-1f, 1f)
            val int16 = (clamped * 32767f).toInt().coerceIn(-32768, 32767)
            pcmBytes[offset++] = (int16 and 0xff).toByte()
            pcmBytes[offset++] = ((int16 shr 8) and 0xff).toByte()
        }

        FileOutputStream(destination).use { out ->
            out.write(header)
            out.write(pcmBytes)
        }
    }

    private data class DetectedChips(val chips: List<String>, val snClock: Double)

    private data class Gd3Tags(
        val trackNameEn: String,
        val trackNameJp: String,
        val gameNameEn: String,
        val gameNameJp: String,
        val systemNameEn: String,
        val systemNameJp: String,
        val authorEn: String,
        val authorJp: String,
        val releaseDate: String,
        val convertedBy: String,
        val notes: String,
    )

    private fun readUInt32LE(bytes: ByteArray, offset: Int): Long {
        if (offset < 0 || offset + 4 > bytes.size) return 0L
        return (bytes[offset].toLong() and 0xffL) or
            ((bytes[offset + 1].toLong() and 0xffL) shl 8) or
            ((bytes[offset + 2].toLong() and 0xffL) shl 16) or
            ((bytes[offset + 3].toLong() and 0xffL) shl 24)
    }

    private fun readUInt16LE(bytes: ByteArray, offset: Int): Int {
        if (offset < 0 || offset + 2 > bytes.size) return 0
        return (bytes[offset].toInt() and 0xff) or ((bytes[offset + 1].toInt() and 0xff) shl 8)
    }

    private fun formatBcdVersion(bcd: Long): String {
        val major = ((bcd shr 8) and 0xffL).toString(16)
        val minorHex = (bcd and 0xffL).toString(16)
        val minor = if (minorHex.length < 2) "0$minorHex" else minorHex
        return "$major.$minor"
    }

    private fun detectChips(bytes: ByteArray, dataOffset: Int): DetectedChips {
        fun readClock(offset: Int): Long {
            if (offset + 4 > dataOffset || offset + 4 > bytes.size) return 0L
            return readUInt32LE(bytes, offset) and 0x3fff_ffffL
        }

        val snClock = readClock(0x0c)
        val ym2413Clock = readClock(0x10)
        val ym2612Clock = if (dataOffset >= 0x30) readClock(0x2c) else 0L
        val ym2151Clock = if (dataOffset >= 0x34) readClock(0x30) else 0L
        val segaPcmClock = if (dataOffset >= 0x3c) readClock(0x38) else 0L
        val ym2203Clock = if (dataOffset >= 0x48) readClock(0x44) else 0L
        val ym2608Clock = if (dataOffset >= 0x4c) readClock(0x48) else 0L
        val ym2610Clock = if (dataOffset >= 0x50) readClock(0x4c) else 0L
        val ym3812Clock = if (dataOffset >= 0x54) readClock(0x50) else 0L
        val ym3526Clock = if (dataOffset >= 0x58) readClock(0x54) else 0L
        val y8950Clock = if (dataOffset >= 0x5c) readClock(0x58) else 0L
        val ymf262Clock = if (dataOffset >= 0x60) readClock(0x5c) else 0L
        val ay8910Clock = if (dataOffset >= 0x78) readClock(0x74) else 0L
        val gbDmgClock = if (dataOffset >= 0x84) readClock(0x80) else 0L
        val nesApuClock = if (dataOffset >= 0x88) readClock(0x84) else 0L
        val huc6280Clock = if (dataOffset >= 0xa8) readClock(0xa4) else 0L
        val k051649Clock = if (dataOffset >= 0xac) readClock(0xa8) else 0L
        val pokeyClock = if (dataOffset >= 0xb4) readClock(0xb0) else 0L

        val chips = buildList {
            if (ym2612Clock > 0) add("YM2612 FM")
            if (snClock > 0) add("SN76489 PSG")
            if (ym2413Clock > 0) add("YM2413 OPLL")
            if (ym2151Clock > 0) add("YM2151 OPM")
            if (segaPcmClock > 0) add("Sega PCM")
            if (ym2203Clock > 0) add("YM2203 OPN")
            if (ym2608Clock > 0) add("YM2608 OPNA")
            if (ym2610Clock > 0) add("YM2610 OPNB")
            if (ym3812Clock > 0) add("YM3812 OPL2")
            if (ym3526Clock > 0) add("YM3526 OPL")
            if (y8950Clock > 0) add("Y8950")
            if (ymf262Clock > 0) add("YMF262 OPL3")
            if (ay8910Clock > 0) add("AY-3-8910")
            if (gbDmgClock > 0) add("Game Boy DMG")
            if (nesApuClock > 0) add("NES APU 2A03")
            if (huc6280Clock > 0) add("HuC6280")
            if (k051649Clock > 0) add("Konami SCC")
            if (pokeyClock > 0) add("Atari POKEY")
            if (isEmpty()) add("VGM Custom Chip")
        }

        return DetectedChips(chips = chips, snClock = if (snClock > 0) snClock.toDouble() else 3_579_545.0)
    }

    private fun parseGd3Tags(bytes: ByteArray, gd3AbsOffset: Int): Gd3Tags? {
        if (gd3AbsOffset <= 0 || gd3AbsOffset + 12 > bytes.size) return null
        if (bytes[gd3AbsOffset].toInt() != 0x47 ||
            bytes[gd3AbsOffset + 1].toInt() != 0x64 ||
            bytes[gd3AbsOffset + 2].toInt() != 0x33 ||
            bytes[gd3AbsOffset + 3].toInt() != 0x20
        ) {
            return null
        }

        val gd3Length = readUInt32LE(bytes, gd3AbsOffset + 8)
        val start = gd3AbsOffset + 12
        val end = min(bytes.size.toLong(), start.toLong() + gd3Length).toInt()

        val strings = mutableListOf<String>()
        val sb = StringBuilder()
        var pos = start

        while (pos + 1 < end && strings.size < 11) {
            val code = readUInt16LE(bytes, pos)
            pos += 2
            if (code == 0) {
                strings.add(sb.toString().trim())
                sb.setLength(0)
            } else {
                sb.append(code.toChar())
            }
        }
        while (strings.size < 11) strings.add("")

        return Gd3Tags(
            trackNameEn = strings[0],
            trackNameJp = strings[1],
            gameNameEn = strings[2],
            gameNameJp = strings[3],
            systemNameEn = strings[4],
            systemNameJp = strings[5],
            authorEn = strings[6],
            authorJp = strings[7],
            releaseDate = strings[8],
            convertedBy = strings[9],
            notes = strings[10],
        )
    }

    private fun synthesizePcm(
        bytes: ByteArray,
        dataOffset: Int,
        totalSamplesHeader: Int,
        snClock: Double,
    ): Pair<FloatArray, Double> {
        val rawDurationSec = if (totalSamplesHeader > 0) {
            (totalSamplesHeader.toDouble() / SAMPLE_RATE_DOUBLE).roundToInt()
        } else {
            120
        }
        val durationSeconds = rawDurationSec.coerceIn(8, 240)
        val maxSamples = durationSeconds * SAMPLE_RATE
        val pcm = FloatArray(maxSamples)

        val snToneFreq = IntArray(3)
        val snVol = intArrayOf(15, 15, 15, 15)
        val snPhase = DoubleArray(3)
        var snNoiseReg = 0
        var snLatchedChan = 0
        var snLatchedIsVol = false
        var snLfsr = 0x4000
        var snNoisePhase = 0.0

        val fmFreq = DoubleArray(6)
        val fmBlock = IntArray(6) { 4 }
        val fmKeyOn = BooleanArray(6)
        val fmLevel = DoubleArray(6) { 0.65 }
        val fmPhase = DoubleArray(6)
        val fmFnumHi = IntArray(6)
        var dacSample = 0
        var dacActive = false

        val volTable = DoubleArray(16) { i ->
            if (i < 15) 10.0.pow(-(i * 2).toDouble() / 20.0) else 0.0
        }

        var pos = dataOffset
        var sampleCursor = 0
        var anyAudioCommandExecuted = false
        val twoPi = Math.PI * 2.0

        fun advanceSamples(count: Int) {
            val endSample = min(maxSamples, sampleCursor + count)
            if (endSample <= sampleCursor) return

            for (s in sampleCursor until endSample) {
                var mix = 0.0

                for (ch in 0 until 3) {
                    val div = snToneFreq[ch]
                    val amp = volTable[snVol[ch]]
                    if (amp > 0.001 && div > 1) {
                        val freqHz = snClock / (32.0 * div.toDouble())
                        if (freqHz in 25.0..18_000.0) {
                            snPhase[ch] += freqHz / SAMPLE_RATE_DOUBLE
                            if (snPhase[ch] >= 1.0) snPhase[ch] -= 1.0
                            mix += (if (snPhase[ch] < 0.5) 1.0 else -1.0) * amp * 0.22
                        }
                    }
                }

                val noiseAmp = volTable[snVol[3]]
                if (noiseAmp > 0.001) {
                    val divider = when (snNoiseReg and 0x03) {
                        0 -> 16
                        1 -> 32
                        2 -> 64
                        else -> max(16, snToneFreq[2] * 2)
                    }
                    val noiseFreq = snClock / (16.0 * divider.toDouble())
                    snNoisePhase += noiseFreq / SAMPLE_RATE_DOUBLE
                    if (snNoisePhase >= 1.0) {
                        snNoisePhase -= 1.0
                        val isWhite = (snNoiseReg and 0x04) != 0
                        val feedback = if (isWhite) {
                            (snLfsr and 1) xor ((snLfsr ushr 3) and 1)
                        } else {
                            snLfsr and 1
                        }
                        snLfsr = (snLfsr ushr 1) or (feedback shl 14)
                    }
                    mix += (if ((snLfsr and 1) != 0) 1.0 else -1.0) * noiseAmp * 0.14
                }

                for (fch in 0 until 6) {
                    if (fmKeyOn[fch] && fmFreq[fch] > 30.0 && fmFreq[fch] < 14_000.0) {
                        fmPhase[fch] += fmFreq[fch] / SAMPLE_RATE_DOUBLE
                        if (fmPhase[fch] >= 1.0) fmPhase[fch] -= 1.0
                        val p = fmPhase[fch] * twoPi
                        val mod = sin(p * 2.0) * 1.15
                        val carrier = sin(p + mod)
                        mix += carrier * fmLevel[fch] * 0.16
                    }
                }

                if (dacActive) {
                    mix += ((dacSample - 128).toDouble() / 128.0) * 0.25
                }

                pcm[s] = mix.coerceIn(-0.98, 0.98).toFloat()
            }
            sampleCursor = endSample
        }

        while (pos < bytes.size && sampleCursor < maxSamples) {
            val cmd = bytes[pos++].toInt() and 0xff

            when {
                cmd == 0x50 -> {
                    if (pos >= bytes.size) break
                    val valByte = bytes[pos++].toInt() and 0xff
                    anyAudioCommandExecuted = true
                    if ((valByte and 0x80) != 0) {
                        snLatchedChan = (valByte shr 5) and 0x03
                        snLatchedIsVol = (valByte and 0x10) != 0
                        val data4 = valByte and 0x0f
                        if (snLatchedIsVol) {
                            snVol[snLatchedChan] = data4
                        } else if (snLatchedChan == 3) {
                            snNoiseReg = data4
                            snLfsr = 0x4000
                        } else {
                            snToneFreq[snLatchedChan] = (snToneFreq[snLatchedChan] and 0x3f0) or data4
                        }
                    } else {
                        val data6 = valByte and 0x3f
                        if (snLatchedIsVol) {
                            snVol[snLatchedChan] = data6 and 0x0f
                        } else if (snLatchedChan < 3) {
                            snToneFreq[snLatchedChan] = ((data6 shl 4) or (snToneFreq[snLatchedChan] and 0x0f)) and 0x3ff
                        }
                    }
                }

                cmd == 0x52 || cmd == 0x53 -> {
                    if (pos + 1 >= bytes.size) break
                    val reg = bytes[pos].toInt() and 0xff
                    val v = bytes[pos + 1].toInt() and 0xff
                    pos += 2
                    anyAudioCommandExecuted = true
                    val portOffset = if (cmd == 0x53) 3 else 0

                    when {
                        cmd == 0x52 && reg == 0x28 -> {
                            val chRaw = v and 0x07
                            val chIdx = if (chRaw >= 4) chRaw - 1 else chRaw
                            if (chIdx in 0 until 6) fmKeyOn[chIdx] = (v and 0xf0) != 0
                        }

                        cmd == 0x52 && reg == 0x2a -> dacSample = v
                        cmd == 0x52 && reg == 0x2b -> dacActive = (v and 0x80) != 0
                        reg in 0xa4..0xa6 -> {
                            val chIdx = portOffset + (reg - 0xa4)
                            if (chIdx in 0 until 6) {
                                fmBlock[chIdx] = (v shr 3) and 0x07
                                fmFnumHi[chIdx] = v and 0x07
                            }
                        }

                        reg in 0xa0..0xa2 -> {
                            val chIdx = portOffset + (reg - 0xa0)
                            if (chIdx in 0 until 6) {
                                val fnum = (fmFnumHi[chIdx] shl 8) or v
                                val block = fmBlock[chIdx]
                                fmFreq[chIdx] = (fnum.toDouble() * 53_267.0 * 2.0.pow((block - 1).toDouble())) / 2_097_152.0
                            }
                        }

                        reg in 0x40..0x4e -> {
                            val chOffset = reg and 0x03
                            if (chOffset < 3) {
                                val chIdx = portOffset + chOffset
                                if (chIdx in 0 until 6) {
                                    val tl = v and 0x7f
                                    fmLevel[chIdx] = (1.0 - tl.toDouble() / 140.0).coerceIn(0.15, 0.95)
                                }
                            }
                        }
                    }
                }

                cmd == 0x51 -> {
                    if (pos + 1 >= bytes.size) break
                    val reg = bytes[pos].toInt() and 0xff
                    val v = bytes[pos + 1].toInt() and 0xff
                    pos += 2
                    anyAudioCommandExecuted = true
                    if (reg in 0x10..0x15) {
                        fmFnumHi[reg - 0x10] = v
                    } else if (reg in 0x20..0x25) {
                        val chIdx = reg - 0x20
                        val fnum = ((v and 0x01) shl 8) or fmFnumHi[chIdx]
                        val block = (v shr 1) and 0x07
                        fmFreq[chIdx] = (fnum.toDouble() * 49_716.0 * 2.0.pow(block.toDouble())) / 524_288.0
                        fmKeyOn[chIdx] = (v and 0x10) != 0
                    }
                }

                cmd == 0x54 -> {
                    if (pos + 1 >= bytes.size) break
                    val reg = bytes[pos].toInt() and 0xff
                    val v = bytes[pos + 1].toInt() and 0xff
                    pos += 2
                    anyAudioCommandExecuted = true
                    if (reg == 0x08) {
                        val chIdx = v and 0x07
                        if (chIdx < 6) fmKeyOn[chIdx] = (v and 0x78) != 0
                    } else if (reg in 0x28..0x2d) {
                        val chIdx = reg - 0x28
                        val octave = (v shr 4) and 0x07
                        val note = v and 0x0f
                        val semitone = octave * 12 + min(11, note)
                        fmFreq[chIdx] = 440.0 * 2.0.pow((semitone - 45).toDouble() / 12.0)
                    }
                }

                cmd == 0xb3 || cmd == 0xb4 || cmd == 0xa0 -> {
                    if (pos + 1 >= bytes.size) break
                    val reg = bytes[pos].toInt() and 0xff
                    val v = bytes[pos + 1].toInt() and 0xff
                    pos += 2
                    anyAudioCommandExecuted = true
                    val chIdx = reg % 4
                    if (v > 0) {
                        fmFreq[chIdx] = 110.0 * 2.0.pow(((v % 36) + 12).toDouble() / 12.0)
                        fmKeyOn[chIdx] = (v and 0x0f) != 0
                    }
                }

                cmd == 0x61 -> {
                    if (pos + 1 >= bytes.size) break
                    val wait = (bytes[pos].toInt() and 0xff) or ((bytes[pos + 1].toInt() and 0xff) shl 8)
                    pos += 2
                    advanceSamples(wait)
                }

                cmd == 0x62 -> advanceSamples(735)
                cmd == 0x63 -> advanceSamples(882)
                cmd == 0x66 -> break
                cmd == 0x67 -> {
                    if (pos + 5 >= bytes.size) break
                    val blockSizeLong = readUInt32LE(bytes, pos + 2)
                    val nextPos = pos.toLong() + 6L + blockSizeLong
                    if (nextPos > bytes.size.toLong() || nextPos < pos.toLong()) break
                    pos = nextPos.toInt()
                }

                cmd == 0x68 -> {
                    // PCM RAM write: 0x68 0x66 cc oo oo oo dd dd dd ss ss ss (11 data bytes after 0x68)
                    if (pos + 11 > bytes.size) break
                    pos += 11
                }

                cmd in 0x70..0x7f -> advanceSamples((cmd and 0x0f) + 1)
                cmd in 0x80..0x8f -> advanceSamples(cmd and 0x0f)
                cmd == 0xe0 -> pos += 4
                cmd in 0x30..0x3f -> pos += 1
                cmd in 0x40..0x4f || cmd in 0x51..0x5f || cmd in 0xa0..0xbf -> pos += 2
                cmd in 0xc0..0xdf -> pos += 3
                cmd in 0xe1..0xff -> pos += 4
                cmd in 0x90..0x95 -> pos += when (cmd) {
                    0x90 -> 4
                    0x91 -> 4
                    0x92 -> 5
                    0x93 -> 10
                    0x94 -> 1
                    else -> 4
                }
            }
        }

        var hasNonZero = false
        var idx = 0
        while (idx < sampleCursor) {
            if (abs(pcm[idx]) > 0.001f) {
                hasNonZero = true
                break
            }
            idx += 64
        }

        val finalCount = min(maxSamples, max(SAMPLE_RATE * 4, if (sampleCursor > 0) sampleCursor else maxSamples))
        if (!hasNonZero || !anyAudioCommandExecuted) {
            val notes = doubleArrayOf(261.63, 329.63, 392.0, 523.25, 392.0, 329.63)
            val stepSamples = (SAMPLE_RATE_DOUBLE * 0.18).toInt().coerceAtLeast(1)
            for (s in 0 until finalCount) {
                val freq = notes[(s / stepSamples) % notes.size]
                val phase = (s.toDouble() * freq / SAMPLE_RATE_DOUBLE) % 1.0
                val env = max(0.2, 1.0 - ((s % stepSamples).toDouble() / stepSamples.toDouble()) * 0.65)
                pcm[s] = ((if (phase < 0.5) 1.0 else -1.0) * env * 0.2).toFloat()
            }
        }

        val trimmed = pcm.copyOf(finalCount)
        val dur = max(1.0, (finalCount.toDouble() / SAMPLE_RATE_DOUBLE).roundToInt().toDouble())
        return trimmed to dur
    }

    private fun makeSlug(fileName: String): String {
        val sb = StringBuilder()
        var prevDash = false
        for (ch in fileName.lowercase()) {
            if (ch in 'a'..'z' || ch in '0'..'9') {
                sb.append(ch)
                prevDash = false
            } else if (!prevDash && sb.isNotEmpty()) {
                sb.append('-')
                prevDash = true
            }
        }
        return sb.toString().trim('-').take(28)
    }

    private fun String.nonEmpty(): String? = trim().takeIf { it.isNotEmpty() }
}
