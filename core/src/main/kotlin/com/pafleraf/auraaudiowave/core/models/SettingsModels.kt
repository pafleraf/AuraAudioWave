package com.pafleraf.auraaudiowave.core.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    @SerialName("light")
    LIGHT,

    @SerialName("dark")
    DARK,

    @SerialName("system")
    SYSTEM,
}

@Serializable
enum class NightDimMode {
    @SerialName("auto")
    AUTO,

    @SerialName("forced")
    FORCED,

    @SerialName("off")
    OFF,
}

@Serializable
data class NightDimSettings(
    val mode: NightDimMode = NightDimMode.AUTO,
    val startHour: Int = 21,
    val endHour: Int = 7,
    val dimLevelPct: Int = 35,
    val pureOledBlack: Boolean = false,
)

@Serializable
enum class DynamicCompressorPreset(
    val label: String,
    val description: String,
) {
    @SerialName("soft")
    SOFT(
        label = "Suave",
        description = "Domina picos repentinos manteniendo la dinámica musical natural",
    ),

    @SerialName("balanced")
    BALANCED(
        label = "Normalizado",
        description = "Equilibra voces, podcasts y canciones de YouTube con distinto volumen",
    ),

    @SerialName("broadcast")
    BROADCAST(
        label = "Estudio / Noche",
        description = "Compresión intensa para escuchar a bajo volumen sin perder detalles",
    );

    fun defaultParameters(enabled: Boolean = false): DynamicCompressorSettings = when (this) {
        SOFT -> DynamicCompressorSettings(
            enabled = enabled,
            preset = SOFT,
            thresholdDb = -18.0,
            ratio = 3.0,
            kneeDb = 24.0,
            attackMs = 12.0,
            releaseMs = 250.0,
            makeupGainDb = 1.5,
        )

        BALANCED -> DynamicCompressorSettings(
            enabled = enabled,
            preset = BALANCED,
            thresholdDb = -24.0,
            ratio = 6.0,
            kneeDb = 30.0,
            attackMs = 5.0,
            releaseMs = 200.0,
            makeupGainDb = 3.0,
        )

        BROADCAST -> DynamicCompressorSettings(
            enabled = enabled,
            preset = BROADCAST,
            thresholdDb = -32.0,
            ratio = 12.0,
            kneeDb = 35.0,
            attackMs = 3.0,
            releaseMs = 160.0,
            makeupGainDb = 4.5,
        )
    }
}

@Serializable
data class DynamicCompressorSettings(
    val enabled: Boolean = false,
    val preset: DynamicCompressorPreset = DynamicCompressorPreset.BALANCED,
    val thresholdDb: Double = -24.0,
    val ratio: Double = 6.0,
    val kneeDb: Double = 30.0,
    val attackMs: Double = 5.0,
    val releaseMs: Double = 200.0,
    val makeupGainDb: Double = 3.0,
) {
    companion object {
        val Default: DynamicCompressorSettings = DynamicCompressorPreset.BALANCED.defaultParameters(enabled = false)

        fun withPreset(preset: DynamicCompressorPreset, enabled: Boolean): DynamicCompressorSettings =
            preset.defaultParameters(enabled = enabled)
    }
}

sealed interface SleepTimerOption {
    val label: String

    data object Off : SleepTimerOption {
        override val label: String = "Apagado"
    }

    data class Minutes(val minutes: Int) : SleepTimerOption {
        override val label: String = "$minutes min"
    }

    data object EndOfTrack : SleepTimerOption {
        override val label: String = "Fin de pista"
    }

    companion object {
        val standardOptions: List<SleepTimerOption> = listOf(
            Off,
            Minutes(15),
            Minutes(30),
            Minutes(45),
            Minutes(60),
            EndOfTrack,
        )
    }
}

object PlaybackSpeedOptions {
    val all: List<Double> = listOf(0.5, 0.75, 1.0, 1.25, 1.5, 1.75, 2.0)

    fun sanitized(rate: Double): Double = if (rate in all) rate else 1.0
}

@Serializable
data class ResolvedAudioStream(
    val videoId: String,
    val streamUrl: String,
    val mimeType: String,
    val codec: String,
    val bitrateKbps: Int,
    val durationSeconds: Double?,
    val isLive: Boolean,
    val title: String? = null,
    val author: String? = null,
    val resolvedAtMs: Long,
    val expiresAtMs: Long,
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs >= expiresAtMs
}
