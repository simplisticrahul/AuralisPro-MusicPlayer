package com.auralis.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.auralis.music.audio.BiquadFilter
import com.auralis.music.audio.EqBands
import com.auralis.music.ui.theme.AuralisColors
import com.auralis.music.ui.theme.LocalDynamicAccent
import kotlin.math.abs

/**
 * Interactive 10-band RBJ biquad EQ frequency response curve layered directly over
 * real-time FFT spectrum analyzer bars. Users can tap or drag nodes to sculpt sound live.
 */
@Composable
fun EqCurveCanvas(
    bandsDb: List<Float>,
    bassPunch: Float,
    vocalClarity: Float,
    spectrum: FloatArray,
    enabled: Boolean,
    onBandChange: (index: Int, gainDb: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalDynamicAccent.current
    val primary = if (enabled) accent.primary else AuralisColors.TextMuted
    val secondary = if (enabled) accent.secondary else AuralisColors.TextMuted

    val curveDb = remember(bandsDb, bassPunch, vocalClarity) {
        val arr = FloatArray(EqBands.BAND_COUNT) { idx -> bandsDb.getOrElse(idx) { 0f } }
        BiquadFilter.computeCombinedCurveDb(
            bandsDb = arr,
            bassPunch = bassPunch,
            vocalClarity = vocalClarity,
            sampleRate = 48000f,
            samplePoints = 84
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0D1320), Color(0xFF090C14))
                )
            )
            .border(1.dp, AuralisColors.BorderHairline, RoundedCornerShape(20.dp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset ->
                        val padX = 24.dp.toPx()
                        val padY = 20.dp.toPx()
                        val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                        val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
                        val normX = ((offset.x - padX) / usableW).coerceIn(0f, 1f)
                        val bandIdx = (normX * (EqBands.BAND_COUNT - 1)).toInt().coerceIn(0, EqBands.BAND_COUNT - 1)
                        val closest = if (abs(normX * (EqBands.BAND_COUNT - 1) - bandIdx) > 0.5f) {
                            (bandIdx + 1).coerceAtMost(EqBands.BAND_COUNT - 1)
                        } else bandIdx
                        val normY = ((offset.y - padY) / usableH).coerceIn(0f, 1f)
                        val gain = EqBands.MAX_GAIN_DB - normY * (EqBands.MAX_GAIN_DB - EqBands.MIN_GAIN_DB)
                        onBandChange(closest, gain)
                    }
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectDragGestures { change, _ ->
                        change.consume()
                        val padX = 24.dp.toPx()
                        val padY = 20.dp.toPx()
                        val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                        val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
                        val normX = ((change.position.x - padX) / usableW).coerceIn(0f, 1f)
                        val bandIdx = kotlin.math.round(normX * (EqBands.BAND_COUNT - 1)).toInt()
                            .coerceIn(0, EqBands.BAND_COUNT - 1)
                        val normY = ((change.position.y - padY) / usableH).coerceIn(0f, 1f)
                        val gain = EqBands.MAX_GAIN_DB - normY * (EqBands.MAX_GAIN_DB - EqBands.MIN_GAIN_DB)
                        onBandChange(bandIdx, gain)
                    }
                }
        ) {
            val padX = 24.dp.toPx()
            val padY = 20.dp.toPx()
            val w = size.width
            val h = size.height
            val usableW = w - padX * 2f
            val usableH = h - padY * 2f
            val midY = padY + usableH * 0.5f

            // Subtle horizontal dB grid lines (+15, +7.5, 0, -7.5, -15)
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
            for (step in 0..4) {
                val y = padY + usableH * (step / 4f)
                val isZero = step == 2
                drawLine(
                    color = if (isZero) Color(0x33FFFFFF) else Color(0x14FFFFFF),
                    start = Offset(padX * 0.5f, y),
                    end = Offset(w - padX * 0.5f, y),
                    strokeWidth = if (isZero) 1.5f else 1f,
                    pathEffect = if (isZero) null else dash
                )
            }

            // Live FFT spectrum analyzer bars underneath the curve
            val specCount = spectrum.size
            if (specCount > 0) {
                val barSlot = usableW / specCount
                val barWidth = (barSlot * 0.62f).coerceAtLeast(2f)
                for (i in 0 until specCount) {
                    val v = spectrum[i].coerceIn(0f, 1f)
                    if (v < 0.01f) continue
                    val barH = v * (h - 14.dp.toPx())
                    val x = padX + i * barSlot + (barSlot - barWidth) * 0.5f
                    val y = h - barH
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                primary.copy(alpha = 0.28f * if (enabled) 1f else 0.35f),
                                secondary.copy(alpha = 0.06f)
                            ),
                            startY = y,
                            endY = h
                        ),
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                }
            }

            // Mathematical combined biquad EQ curve
            val curvePath = Path()
            val fillPath = Path()
            val maxDisplayDb = 18f
            val n = curveDb.size
            for (i in 0 until n) {
                val t = i.toFloat() / (n - 1).coerceAtLeast(1)
                val x = padX + t * usableW
                val db = curveDb[i].coerceIn(-maxDisplayDb, maxDisplayDb)
                val y = midY - (db / maxDisplayDb) * (usableH * 0.52f)
                if (i == 0) {
                    curvePath.moveTo(x, y)
                    fillPath.moveTo(x, midY)
                    fillPath.lineTo(x, y)
                } else {
                    curvePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(padX + usableW, midY)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.26f),
                        secondary.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    startY = padY,
                    endY = h - padY * 0.5f
                )
            )

            // Soft outer neon glow stroke
            drawPath(
                path = curvePath,
                brush = Brush.horizontalGradient(listOf(primary.copy(alpha = 0.35f), secondary.copy(alpha = 0.35f))),
                style = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            // Crisp inner response line
            drawPath(
                path = curvePath,
                brush = Brush.horizontalGradient(listOf(primary, secondary)),
                style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Interactive node dots for each of the 10 bands
            for (i in 0 until EqBands.BAND_COUNT) {
                val t = i.toFloat() / (EqBands.BAND_COUNT - 1)
                val x = padX + t * usableW
                val g = bandsDb.getOrElse(i) { 0f }.coerceIn(EqBands.MIN_GAIN_DB, EqBands.MAX_GAIN_DB)
                val y = midY - (g / maxDisplayDb) * (usableH * 0.52f)
                drawCircle(
                    color = primary.copy(alpha = 0.28f),
                    radius = 9.dp.toPx(),
                    center = Offset(x, y)
                )
                drawCircle(
                    color = Color(0xFF0A0F1A),
                    radius = 4.6.dp.toPx(),
                    center = Offset(x, y)
                )
                drawCircle(
                    color = primary,
                    radius = 3.0.dp.toPx(),
                    center = Offset(x, y)
                )
            }
        }
    }
}
