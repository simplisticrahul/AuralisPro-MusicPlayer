package com.auralis.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auralis.music.ui.theme.AuralisColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tactile precision audiophile rotary dial knob with glowing arc sweep,
 * vertical drag control, and double-tap reset.
 */
@Composable
fun RotaryKnob(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    defaultValue: Float = valueRange.start,
    accentColor: Color = AuralisColors.Cyan,
    enabled: Boolean = true,
    size: Dp = 68.dp,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-4f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val drawAccent = if (enabled) accentColor else AuralisColors.TextMuted

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            modifier = Modifier
                .size(size)
                .pointerInput(enabled, value, valueRange) {
                    if (!enabled) return@pointerInput
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        val deltaFraction = -dragAmount / 180f
                        val next = (value + deltaFraction * span).coerceIn(valueRange.start, valueRange.endInclusive)
                        onValueChange(next)
                    }
                }
                .pointerInput(enabled, defaultValue) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(
                        onDoubleTap = { onValueChange(defaultValue) }
                    )
                }
        ) {
            val strokeW = 5.dp.toPx()
            val inset = strokeW * 1.1f
            val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val startAngle = 135f
            val totalSweep = 270f

            // Background track arc
            drawArc(
                color = Color(0x26FFFFFF),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )

            // Active glowing sweep arc
            if (fraction > 0.01f) {
                drawArc(
                    color = drawAccent.copy(alpha = 0.28f),
                    startAngle = startAngle,
                    sweepAngle = totalSweep * fraction,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeW * 2.1f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = drawAccent,
                    startAngle = startAngle,
                    sweepAngle = totalSweep * fraction,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
            }

            // Inner metallic obsidian dial cap
            val innerR = (this.size.minDimension * 0.34f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF232C40), Color(0xFF0E131F)),
                    center = Offset(center.x - innerR * 0.25f, center.y - innerR * 0.3f),
                    radius = innerR * 1.4f
                ),
                radius = innerR,
                center = center
            )
            drawCircle(
                color = Color(0x24FFFFFF),
                radius = innerR,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // Indicator notch on dial face
            val angleRad = (startAngle + totalSweep * fraction) * (PI / 180.0)
            val notchR = innerR * 0.65f
            val notchPos = Offset(
                center.x + (cos(angleRad) * notchR).toFloat(),
                center.y + (sin(angleRad) * notchR).toFloat()
            )
            drawCircle(
                color = drawAccent,
                radius = 2.8.dp.toPx(),
                center = notchPos
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = valueText,
            color = if (enabled) AuralisColors.TextPrimary else AuralisColors.TextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            color = AuralisColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
