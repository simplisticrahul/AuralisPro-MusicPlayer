package com.auralis.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auralis.music.ui.theme.AuralisColors
import com.auralis.music.ui.theme.LocalDynamicAccent
import java.util.Locale

/**
 * Dual-channel stereo L/R Peak & RMS VU meter with limiter gain-reduction readout.
 */
@Composable
fun VuMeterBar(
    peakLeft: Float,
    peakRight: Float,
    rmsLeft: Float,
    rmsRight: Float,
    limiterGrDb: Float,
    modifier: Modifier = Modifier
) {
    val accent = LocalDynamicAccent.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "OUTPUT MASTER BUS",
                color = AuralisColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
            val grText = if (limiterGrDb < -0.2f) {
                String.format(Locale.US, "LIMIT %.1f dB", limiterGrDb)
            } else "HEADROOM CLEAN"
            Text(
                text = grText,
                color = if (limiterGrDb < -0.2f) AuralisColors.Amber else AuralisColors.Emerald,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        ChannelMeter("L", peakLeft, rmsLeft, accent.primary)
        ChannelMeter("R", peakRight, rmsRight, accent.secondary)
    }
}

@Composable
private fun ChannelMeter(label: String, peak: Float, rms: Float, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = AuralisColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
        ) {
            val w = size.width
            val h = size.height
            val r = CornerRadius(h / 2f, h / 2f)
            drawRoundRect(color = Color(0x1EFFFFFF), size = Size(w, h), cornerRadius = r)

            val rmsW = (rms.coerceIn(0f, 1f) * w)
            if (rmsW > 1f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(AuralisColors.Emerald, tint, AuralisColors.Amber, AuralisColors.Coral),
                        startX = 0f,
                        endX = w
                    ),
                    size = Size(rmsW, h),
                    cornerRadius = r
                )
            }

            // Peak hold tick
            val peakX = (peak.coerceIn(0f, 1f) * w).coerceIn(2f, w - 2f)
            if (peak > 0.02f) {
                drawLine(
                    color = if (peak > 0.94f) AuralisColors.Coral else Color.White,
                    start = Offset(peakX, 0f),
                    end = Offset(peakX, h),
                    strokeWidth = 2.dp.toPx()
                )
            }
        }
    }
}

/**
 * Silky 60fps symmetrical spectrum bar visualizer for the Now Playing screen.
 */
@Composable
fun SpectrumVisualizer(
    spectrum: FloatArray,
    isPlaying: Boolean,
    height: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val accent = LocalDynamicAccent.current
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val count = spectrum.size.coerceAtLeast(1)
        val slot = size.width / count
        val barW = (slot * 0.56f).coerceAtLeast(3f)
        val midY = size.height * 0.5f

        for (i in 0 until count) {
            val level = if (isPlaying) spectrum[i].coerceIn(0.06f, 1f) else 0.07f
            val halfBar = (level * midY * 0.92f).coerceAtLeast(2.dp.toPx())
            val x = i * slot + (slot - barW) * 0.5f
            val t = i.toFloat() / (count - 1).coerceAtLeast(1)
            val color = lerpColor(accent.primary, accent.secondary, t)
            drawRoundRect(
                color = color.copy(alpha = if (isPlaying) 0.90f else 0.30f),
                topLeft = Offset(x, midY - halfBar),
                size = Size(barW, halfBar * 2f),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

private fun lerpColor(start: Color, end: Color, t: Float): Color {
    val f = t.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * f,
        green = start.green + (end.green - start.green) * f,
        blue = start.blue + (end.blue - start.blue) * f,
        alpha = start.alpha + (end.alpha - start.alpha) * f
    )
}
