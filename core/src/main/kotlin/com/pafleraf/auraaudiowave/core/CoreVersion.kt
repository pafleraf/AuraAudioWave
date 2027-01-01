package com.pafleraf.auraaudiowave.core

import kotlinx.serialization.json.Json

object AuraAudioWaveInfo {
    const val APP_NAME = "Aura AudioWave"
    const val BACKUP_APP_ID = "AuraTube"
    const val CORE_VERSION = "0.1.0"
    const val BACKUP_SCHEMA_VERSION = 2
}

val AuraJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
    isLenient = true
    explicitNulls = false
}
