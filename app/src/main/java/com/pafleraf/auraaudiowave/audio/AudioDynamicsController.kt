package com.pafleraf.auraaudiowave.audio

import android.media.audiofx.DynamicsProcessing
import android.os.Build
import com.pafleraf.auraaudiowave.core.models.DynamicCompressorSettings

/**
 * Native Android real-time DynamicsProcessing DSP controller mirroring AuraTubeMac's
 * CoreAudioDynamicsTap (Suave, Normalizado, Estudio / Noche).
 *
 * Uses Android's hardware/HAL DynamicsProcessing effect (API 28+) attached to ExoPlayer's audioSessionId.
 */
class AudioDynamicsController {
    private var effect: DynamicsProcessing? = null
    private var attachedSessionId: Int = 0
    private var currentSettings: DynamicCompressorSettings = DynamicCompressorSettings.Default

    val isSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    fun attachToAudioSession(audioSessionId: Int) {
        if (!isSupported || audioSessionId <= 0) return
        if (attachedSessionId == audioSessionId && effect != null) {
            applyCurrentSettings()
            return
        }

        release()
        attachedSessionId = audioSessionId

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    /* channelCount = */ 2,
                    /* preEqInUse = */ false,
                    /* preEqBandCount = */ 0,
                    /* mbcInUse = */ true,
                    /* mbcBandCount = */ 1,
                    /* postEqInUse = */ false,
                    /* postEqBandCount = */ 0,
                    /* limiterInUse = */ true,
                ).build()

                effect = DynamicsProcessing(/* priority = */ 0, audioSessionId, config)
                applyCurrentSettings()
            }.onFailure {
                release()
            }
        }
    }

    fun updateSettings(settings: DynamicCompressorSettings) {
        currentSettings = settings
        applyCurrentSettings()
    }

    private fun applyCurrentSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val dp = effect ?: return

        try {
            val s = currentSettings
            dp.enabled = s.enabled
            if (!s.enabled) return

            val mbc = DynamicsProcessing.Mbc(
                /* inUse = */ true,
                /* enabled = */ true,
                /* bandCount = */ 1,
            )
            val band = mbc.getBand(0).apply {
                isEnabled = true
                cutoffFrequency = 20_000f
                attackTime = s.attackMs.toFloat().coerceIn(0.5f, 200f)
                releaseTime = s.releaseMs.toFloat().coerceIn(10f, 1000f)
                ratio = s.ratio.toFloat().coerceIn(1f, 20f)
                threshold = s.thresholdDb.toFloat().coerceIn(-60f, 0f)
                kneeWidth = s.kneeDb.toFloat().coerceIn(0f, 40f)
                noiseGateThreshold = -90f
                expanderRatio = 1f
                preGain = 0f
                postGain = s.makeupGainDb.toFloat().coerceIn(-12f, 18f)
            }
            mbc.setBand(0, band)
            dp.setMbcAllChannelsTo(mbc)

            val limiter = DynamicsProcessing.Limiter(
                /* inUse = */ true,
                /* enabled = */ true,
                /* linkGroup = */ 0,
                /* attackTime = */ 1f,
                /* releaseTime = */ 60f,
                /* ratio = */ 10f,
                /* threshold = */ -1.0f,
                /* postGain = */ 0f,
            )
            dp.setLimiterAllChannelsTo(limiter)
        } catch (_: Exception) {
            // Device HAL rejected a DynamicsProcessing update
        }
    }

    fun release() {
        try {
            effect?.enabled = false
            effect?.release()
        } catch (_: Exception) {
            // Ignore release errors on torn-down audio session
        }
        effect = null
        attachedSessionId = 0
    }
}
