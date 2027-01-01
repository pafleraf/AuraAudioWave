package com.pafleraf.auraaudiowave.ui.theme

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AuraPaletteColors(
    val primary: Color,
    val secondary: Color,
)

/**
 * Extracts dominant and vibrant colors from track artwork via Coil + Palette API
 * to tint the ambient audio stage just like AuraTubeMac's ArtworkPaletteExtractor.
 */
object ArtworkPaletteExtractor {
    suspend fun extract(
        context: Context,
        imageUrl: String,
        fallbackPrimary: Color = AuraCyan,
        fallbackSecondary: Color = AuraViolet,
    ): AuraPaletteColors = withContext(Dispatchers.IO) {
        if (imageUrl.isBlank()) {
            return@withContext AuraPaletteColors(fallbackPrimary, fallbackSecondary)
        }
        runCatching {
            val loader = ImageLoader(context)
            val request = ImageRequest.Builder(context)
                .data(imageUrl)
                .allowHardware(false)
                .size(160)
                .build()
            val result = loader.execute(request) as? SuccessResult ?: return@runCatching null
            val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
            val palette = Palette.from(bitmap).generate()
            val primaryRgb = palette.vibrantSwatch?.rgb
                ?: palette.lightVibrantSwatch?.rgb
                ?: palette.dominantSwatch?.rgb
            val secondaryRgb = palette.darkVibrantSwatch?.rgb
                ?: palette.mutedSwatch?.rgb
                ?: palette.darkMutedSwatch?.rgb

            AuraPaletteColors(
                primary = primaryRgb?.let { Color(it) } ?: fallbackPrimary,
                secondary = secondaryRgb?.let { Color(it) } ?: fallbackSecondary,
            )
        }.getOrNull() ?: AuraPaletteColors(fallbackPrimary, fallbackSecondary)
    }
}
