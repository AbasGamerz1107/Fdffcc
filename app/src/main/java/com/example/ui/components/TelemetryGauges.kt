package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.protocol.EcuConnectionStage
import com.example.ui.theme.DiagnosticAmber
import com.example.ui.theme.HealthyEmerald
import com.example.ui.theme.HondaCrimson
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.TelemetryCyan
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StatusBadgePill(
    stage: EcuConnectionStage,
    isPolling: Boolean,
    modifier: Modifier = Modifier,
) {
    val targetColor = when (stage) {
        EcuConnectionStage.CONNECTED -> HealthyEmerald
        EcuConnectionStage.USB_READY,
        EcuConnectionStage.FTDI_OPENED,
        EcuConnectionStage.FAST_INIT_WAKEUP,
        EcuConnectionStage.SESSION_INIT -> TelemetryCyan
        EcuConnectionStage.DISCONNECTED -> DiagnosticAmber
    }
    val badgeColor by animateColorAsState(targetValue = targetColor, label = "status_color")

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(badgeColor.copy(alpha = 0.14f))
            .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(
                    if (isPolling || stage == EcuConnectionStage.FAST_INIT_WAKEUP || stage == EcuConnectionStage.SESSION_INIT) {
                        badgeColor.copy(alpha = pulseAlpha)
                    } else {
                        badgeColor
                    }
                )
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stage.label,
            style = MaterialTheme.typography.labelMedium,
            color = badgeColor,
        )
    }
}

@Composable
fun TachometerGauge(
    rpm: Int?,
    maxRpm: Int = 12000,
    modifier: Modifier = Modifier,
) {
    val targetFraction = ((rpm ?: 0).toFloat() / maxRpm.toFloat()).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "rpm_fraction",
    )

    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val cyanColor = MaterialTheme.colorScheme.secondary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.35f),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            val diameter = minOf(size.width, size.height) * 0.92f
            val topLeft = Offset(
                (size.width - diameter) / 2f,
                (size.height - diameter) / 2f + diameter * 0.06f,
            )
            val arcSize = Size(diameter, diameter)
            val strokeWidth = diameter * 0.085f
            val startAngle = 145f
            val sweepTotal = 250f

            // Background arc
            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )

            // Redline zone (last 20% of dial: 9.6k - 12k RPM)
            drawArc(
                color = HondaCrimson.copy(alpha = 0.35f),
                startAngle = startAngle + sweepTotal * 0.80f,
                sweepAngle = sweepTotal * 0.20f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )

            // Active RPM sweep
            if (rpm != null && animatedFraction > 0.005f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to cyanColor,
                        0.65f to cyanColor,
                        0.85f to DiagnosticAmber,
                        1.0f to primaryColor,
                        center = Offset(
                            topLeft.x + diameter / 2f,
                            topLeft.y + diameter / 2f,
                        ),
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweepTotal * animatedFraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }

            // Tick marks 0..12
            val center = Offset(topLeft.x + diameter / 2f, topLeft.y + diameter / 2f)
            val outerR = diameter / 2f - strokeWidth * 0.85f
            val innerR = outerR - diameter * 0.045f
            for (step in 0..12) {
                val angleDeg = startAngle + (sweepTotal / 12f) * step
                val rad = angleDeg * (PI / 180.0)
                val p1 = Offset(
                    center.x + (outerR * cos(rad)).toFloat(),
                    center.y + (outerR * sin(rad)).toFloat(),
                )
                val p2 = Offset(
                    center.x + (innerR * cos(rad)).toFloat(),
                    center.y + (innerR * sin(rad)).toFloat(),
                )
                val isRedline = step >= 10
                drawLine(
                    color = if (isRedline) HondaCrimson else labelColor.copy(alpha = 0.7f),
                    start = p1,
                    end = p2,
                    strokeWidth = if (step % 2 == 0) 3.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Needle
            val needleAngleDeg = startAngle + sweepTotal * animatedFraction
            val needleRad = needleAngleDeg * (PI / 180.0)
            val needleLen = diameter * 0.37f
            val needleTip = Offset(
                center.x + (needleLen * cos(needleRad)).toFloat(),
                center.y + (needleLen * sin(needleRad)).toFloat(),
            )
            drawLine(
                color = if (rpm == null) labelColor.copy(alpha = 0.4f) else HondaCrimson,
                start = center,
                end = needleTip,
                strokeWidth = 3.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = if (rpm == null) labelColor.copy(alpha = 0.4f) else HondaCrimson,
                radius = 7.dp.toPx(),
                center = center,
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 68.dp),
        ) {
            Text(
                text = rpm?.toString() ?: "--",
                style = MonoMetricLarge.copy(fontSize = 34.sp),
                color = if (rpm == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "RPM (x1)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun TelemetrySparkline(
    rpmSamples: List<Int>,
    tpsSamples: List<Float>,
    modifier: Modifier = Modifier,
) {
    val rpmColor = MaterialTheme.colorScheme.secondary
    val tpsColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Grafik Tren Real-Time",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendChip(color = rpmColor, label = "RPM")
                LegendChip(color = tpsColor, label = "TPS %")
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.6f))
                .border(1.dp, gridColor, RoundedCornerShape(12.dp))
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (rpmSamples.size < 2 && tpsSamples.size < 2) {
                Text(
                    text = "Menunggu sampel data K-Line dari ECU...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Horizontal reference lines
                    for (i in 1..3) {
                        val y = size.height * (i / 4f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }

                    if (rpmSamples.size >= 2) {
                        val path = Path()
                        val maxVal = (rpmSamples.maxOrNull() ?: 12000).coerceAtLeast(4000).toFloat()
                        rpmSamples.forEachIndexed { idx, v ->
                            val x = size.width * (idx.toFloat() / (rpmSamples.size - 1).coerceAtLeast(1))
                            val y = size.height - (v.toFloat() / maxVal).coerceIn(0f, 1f) * size.height
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = rpmColor,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }

                    if (tpsSamples.size >= 2) {
                        val path = Path()
                        tpsSamples.forEachIndexed { idx, v ->
                            val x = size.width * (idx.toFloat() / (tpsSamples.size - 1).coerceAtLeast(1))
                            val y = size.height - (v / 100f).coerceIn(0f, 1f) * size.height
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = tpsColor,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendChip(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
