package com.pymentor.ai.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Subtle pulsing dot indicator for active system status, inference, or runtime state.
 */
@Composable
fun PulsingStatusDot(
    color: Color = PySignalOrange,
    isPulsing: Boolean = true,
    size: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "status_dot")
    val alpha by if (isPulsing) {
        infiniteTransition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dot_alpha"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(1.0f) }
    }

    Canvas(modifier = modifier.size(size)) {
        drawCircle(
            color = color.copy(alpha = alpha),
            radius = this.size.minDimension / 2f
        )
    }
}

/**
 * DotGrid: Matrix of dots representing memory usage, CPU capacity, or block utilization.
 * Highlighted dots use primary off-white or Signal Orange for peak/warning segments.
 */
@Composable
fun DotGrid(
    fillFraction: Float,
    columns: Int = 12,
    rows: Int = 4,
    accentThreshold: Float = 0.75f,
    modifier: Modifier = Modifier
) {
    val totalDots = columns * rows
    val filledCount = (fillFraction.coerceIn(0f, 1f) * totalDots).roundToInt()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height((rows * 10).dp)
    ) {
        val spacingX = size.width / columns
        val spacingY = size.height / rows
        val radius = (minOf(spacingX, spacingY) * 0.24f).coerceAtLeast(2f)

        var idx = 0
        for (r in 0 until rows) {
            for (c in 0 until columns) {
                val isFilled = idx < filledCount
                val ratio = idx.toFloat() / totalDots.toFloat()
                val color = when {
                    !isFilled -> PyDotInactive
                    ratio >= accentThreshold -> PySignalOrange
                    else -> PyDotActive
                }
                drawCircle(
                    color = color,
                    radius = radius,
                    center = Offset(
                        x = c * spacingX + spacingX / 2f,
                        y = r * spacingY + spacingY / 2f
                    )
                )
                idx++
            }
        }
    }
}

/**
 * DotRing: Circular ring of dots inspired by instrument gauges.
 * Ideal for RAM utilization, Device Tier, or Task Completion percentage.
 */
@Composable
fun DotRing(
    progress: Float,
    centerValue: String,
    centerLabel: String,
    modifier: Modifier = Modifier,
    ringSize: Dp = 104.dp,
    dotCount: Int = 32,
    accentColor: Color = PySignalOrange
) {
    val clamped = progress.coerceIn(0f, 1f)
    val activeDots = (clamped * dotCount).roundToInt()

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerRadius = (size.minDimension / 2f) - 6f
            val innerRadius = outerRadius - 9f

            for (i in 0 until dotCount) {
                val angleRad = (-90.0 + (i.toDouble() / dotCount) * 360.0) * (PI / 180.0)
                val isActive = i < activeDots
                val color = when {
                    !isActive -> PyDotInactive
                    i >= (dotCount * 0.75f).toInt() -> accentColor
                    else -> PyDotActive
                }

                // Outer dot
                drawCircle(
                    color = color,
                    radius = 2.6f,
                    center = Offset(
                        x = cx + (outerRadius * cos(angleRad)).toFloat(),
                        y = cy + (outerRadius * sin(angleRad)).toFloat()
                    )
                )
                // Subtle inner tick dot every 2nd step
                if (i % 2 == 0) {
                    drawCircle(
                        color = if (isActive) color.copy(alpha = 0.55f) else PyDotInactive.copy(alpha = 0.5f),
                        radius = 1.6f,
                        center = Offset(
                            x = cx + (innerRadius * cos(angleRad)).toFloat(),
                            y = cy + (innerRadius * sin(angleRad)).toFloat()
                        )
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerValue,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = PyTextPrimary
            )
            Text(
                text = centerLabel.uppercase(),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                letterSpacing = 0.8.sp,
                color = PyTextSecondary
            )
        }
    }
}

/**
 * MiniBarChart: Dot-matrix vertical column visualizer for real telemetry (tokens/sec, benchmarks).
 * Displays neutral baseline dots when values are empty or unavailable.
 */
@Composable
fun MiniBarChart(
    values: List<Float>,
    maxDotsPerBar: Int = 7,
    modifier: Modifier = Modifier
) {
    val barCount = if (values.isEmpty()) 10 else values.size
    val normalized = if (values.isEmpty()) {
        List(barCount) { 0f }
    } else {
        val maxVal = values.maxOrNull()?.takeIf { it > 0f } ?: 1f
        values.map { (it / maxVal).coerceIn(0f, 1f) }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        val colWidth = size.width / barCount
        val rowHeight = size.height / maxDotsPerBar
        val dotRadius = (minOf(colWidth, rowHeight) * 0.25f).coerceIn(2f, 4.5f)

        normalized.forEachIndexed { colIndex, fraction ->
            val litDots = (fraction * maxDotsPerBar).roundToInt()
            val isPeak = colIndex >= barCount - 2 && litDots > 0

            for (row in 0 until maxDotsPerBar) {
                val invertedRow = maxDotsPerBar - 1 - row
                val isLit = invertedRow < litDots
                val color = when {
                    !isLit -> PyDotInactive
                    isPeak || invertedRow == litDots - 1 -> PySignalOrange
                    else -> PyDotActive
                }
                drawCircle(
                    color = color,
                    radius = dotRadius,
                    center = Offset(
                        x = colIndex * colWidth + colWidth / 2f,
                        y = row * rowHeight + rowHeight / 2f
                    )
                )
            }
        }
    }
}

/**
 * SignalWave: Dot-matrix horizontal waveform for AI thinking / token generation activity.
 * Remains calm/flat when idle, animates subtly when active.
 */
@Composable
fun SignalWave(
    isActive: Boolean,
    dotColumns: Int = 24,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "signal_wave")
    val phase by if (isActive) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wave_phase"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
    ) {
        val stepX = size.width / dotColumns
        val centerY = size.height / 2f
        val maxAmp = size.height * 0.36f

        for (i in 0 until dotColumns) {
            val normX = i.toFloat() / dotColumns.toFloat()
            val envelope = sin(normX * PI).toFloat()
            val amp = if (isActive) {
                sin((normX * 4f * PI) + phase).toFloat() * maxAmp * envelope
            } else {
                0f
            }

            val isCenterAccent = isActive && (i in (dotColumns / 2 - 2)..(dotColumns / 2 + 2))
            // Center baseline dot
            drawCircle(
                color = PyDotInactive,
                radius = 2f,
                center = Offset(i * stepX + stepX / 2f, centerY)
            )
            // Wave dot
            drawCircle(
                color = when {
                    !isActive -> PyTextMuted
                    isCenterAccent -> PySignalOrange
                    else -> PyDotActive
                },
                radius = if (isCenterAccent) 3.2f else 2.4f,
                center = Offset(i * stepX + stepX / 2f, centerY + amp)
            )
        }
    }
}

/**
 * ProgressDots: Connected dot-step progress indicator (e.g. Curriculum or Task stages).
 */
@Composable
fun ProgressDots(
    totalSteps: Int,
    completedSteps: Int,
    modifier: Modifier = Modifier
) {
    val count = totalSteps.coerceIn(2, 10)
    val completed = completedSteps.coerceIn(0, count)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(20.dp)
    ) {
        val padding = 10f
        val usableWidth = (size.width - padding * 2).coerceAtLeast(1f)
        val stepX = usableWidth / (count - 1).coerceAtLeast(1)
        val cy = size.height / 2f

        // Connecting track line
        drawLine(
            color = PySurfaceBorder,
            start = Offset(padding, cy),
            end = Offset(size.width - padding, cy),
            strokeWidth = 2f
        )

        if (completed > 1) {
            val activeEnd = padding + (completed - 1) * stepX
            drawLine(
                color = PySignalOrange,
                start = Offset(padding, cy),
                end = Offset(activeEnd, cy),
                strokeWidth = 2.5f
            )
        }

        for (i in 0 until count) {
            val cx = padding + i * stepX
            val isDone = i < completed
            val isCurrent = i == completed && completed < count
            drawCircle(
                color = when {
                    isDone -> PySignalOrange
                    isCurrent -> PySoftAmber
                    else -> PyCardBackground
                },
                radius = if (isDone || isCurrent) 6f else 4.5f,
                center = Offset(cx, cy)
            )
            if (!isDone && !isCurrent) {
                drawCircle(
                    color = PySurfaceBorder,
                    radius = 4.5f,
                    center = Offset(cx, cy),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
                )
            }
        }
    }
}

/**
 * ActivityLine: Dot-matrix trend sparkline for recent sessions or XP history.
 */
@Composable
fun ActivityLine(
    points: List<Float>,
    modifier: Modifier = Modifier
) {
    val data = if (points.size < 2) listOf(0.2f, 0.2f, 0.2f, 0.2f, 0.2f) else points
    val maxVal = data.maxOrNull()?.takeIf { it > 0f } ?: 1f

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
    ) {
        val pad = 8f
        val stepX = (size.width - pad * 2) / (data.size - 1).coerceAtLeast(1)
        val usableH = (size.height - pad * 2).coerceAtLeast(1f)

        val coords = data.mapIndexed { idx, v ->
            val x = pad + idx * stepX
            val y = size.height - pad - ((v / maxVal).coerceIn(0f, 1f) * usableH)
            Offset(x, y)
        }

        for (i in 0 until coords.size - 1) {
            drawLine(
                color = PyTextSecondary.copy(alpha = 0.55f),
                start = coords[i],
                end = coords[i + 1],
                strokeWidth = 2f
            )
        }

        coords.forEachIndexed { idx, pt ->
            val isLast = idx == coords.lastIndex
            drawCircle(
                color = if (isLast) PySignalOrange else PyDotActive,
                radius = if (isLast) 4.5f else 2.8f,
                center = pt
            )
        }
    }
}
