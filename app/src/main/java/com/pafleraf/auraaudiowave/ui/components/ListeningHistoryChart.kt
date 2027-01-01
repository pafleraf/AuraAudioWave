package com.pafleraf.auraaudiowave.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

data class DailyListeningBar(
    val dateKey: String,
    val dayLabel: String,
    val minutes: Int,
)

/**
 * 7-day listening bar chart mirroring AuraTubeMac's Swift Charts listening widget.
 * Shared cleanly across Android Mobile/Tablet and Google TV.
 */
@Composable
fun ListeningHistoryChart(
    dailyListeningSeconds: Map<String, Int>,
    barColor: Color,
    trackColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier,
) {
    val bars = remember(dailyListeningSeconds) {
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        val locale = Locale.forLanguageTag("es-ES")
        val today = LocalDate.now()
        (6 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val key = date.format(formatter)
            val secs = dailyListeningSeconds[key] ?: 0
            val mins = (secs + 29) / 60
            val label = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
                .replace(".", "")
                .replaceFirstChar { it.uppercase(locale) }
            DailyListeningBar(dateKey = key, dayLabel = label, minutes = mins)
        }
    }

    val totalMinutes = bars.sumOf { it.minutes }
    val maxMinutes = bars.maxOfOrNull { it.minutes }?.coerceAtLeast(10) ?: 10

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Escucha últimos 7 días",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = labelColor,
            )
            Text(
                text = "$totalMinutes min en total",
                style = MaterialTheme.typography.labelMedium,
                color = barColor,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(14.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp),
        ) {
            val count = bars.size
            val gap = 14.dp.toPx()
            val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(10f)
            val radius = CornerRadius(barWidth * 0.35f, barWidth * 0.35f)

            bars.forEachIndexed { idx, bar ->
                val x = idx * (barWidth + gap)
                // Background track
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = radius,
                )
                // Active filled bar
                val fraction = (bar.minutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)
                val activeHeight = (size.height * fraction).coerceAtLeast(if (bar.minutes > 0) 10f else 0f)
                if (activeHeight > 0f) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, size.height - activeHeight),
                        size = Size(barWidth, activeHeight),
                        cornerRadius = radius,
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            bars.forEach { bar ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 2.dp),
                ) {
                    Text(
                        text = bar.dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = labelColor.copy(alpha = 0.78f),
                    )
                    Text(
                        text = "${bar.minutes}m",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (bar.minutes > 0) barColor else labelColor.copy(alpha = 0.45f),
                    )
                }
            }
        }
    }
}
