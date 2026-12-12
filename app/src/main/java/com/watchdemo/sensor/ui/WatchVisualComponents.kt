package com.watchdemo.sensor.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.watchdemo.sensor.R
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Rectangular-watch single-row top status bar: merges HH:mm clock + 5-deck dot bar
 * into one compact 22dp pill, reclaiming ~20dp of vertical screen height vs curved TimeText.
 */
@Composable
fun CompactWatchTopBar(
    currentPage: Int?,
    deckLabels: List<String>,
    modifier: Modifier = Modifier,
) {
    val clockText by produceState(initialValue = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())) {
        while (true) {
            value = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            delay(15_000L)
        }
    }
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.90f))
            .padding(horizontal = 9.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = clockText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        if (currentPage != null && deckLabels.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                deckLabels.forEachIndexed { idx, _ ->
                    val active = idx == currentPage
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(if (active) 10.dp else 4.dp)
                            .clip(CircleShape)
                            .background(if (active) activeColor else inactiveColor),
                    )
                }
            }
            Text(
                text = deckLabels.getOrElse(currentPage) { "" },
                style = MaterialTheme.typography.labelSmall,
                color = activeColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

/**
 * Apple/Pixel Watch-grade Dual Concentric Monet Activity Ring:
 * - Outer 270-degree arc: Daily Calorie Budget used (Primary or Error if over)
 * - Inner 270-degree arc: Real-Time Daily Burn progress (Secondary teal/sage)
 * - Subtle radial Monet ambient glow behind center digits.
 */
@Composable
fun DualCalorieBurnRing(
    intakeProgress: Float,
    burnProgress: Float,
    isOverBudget: Boolean,
    centerTopLabel: String,
    centerBigValue: String,
    centerUnitLabel: String,
    modifier: Modifier = Modifier,
) {
    val animIntake by animateFloatAsState(
        targetValue = intakeProgress.coerceIn(0.03f, 1f),
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "dualIntake",
    )
    val animBurn by animateFloatAsState(
        targetValue = burnProgress.coerceIn(0.04f, 1f),
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "dualBurn",
    )

    val outerColor = if (isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val outerTrack = if (isOverBudget) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    val innerColor = MaterialTheme.colorScheme.secondary
    val innerTrack = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
    val glowColor = outerColor.copy(alpha = 0.14f)

    Box(modifier = modifier.size(106.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val center = Offset(w / 2f, h / 2f)

            // Soft Monet ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor, Color.Transparent),
                    center = center,
                    radius = w * 0.48f,
                ),
                radius = w * 0.48f,
                center = center,
            )

            val startAngle = 135f
            val fullSweep = 270f

            // Outer ring (Calorie Budget)
            val outerStroke = 7.dp.toPx()
            val outerPad = outerStroke / 2f + 0.5.dp.toPx()
            val outerSize = Size(w - outerPad * 2, h - outerPad * 2)
            drawArc(
                color = outerTrack,
                startAngle = startAngle,
                sweepAngle = fullSweep,
                useCenter = false,
                topLeft = Offset(outerPad, outerPad),
                size = outerSize,
                style = Stroke(width = outerStroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = outerColor,
                startAngle = startAngle,
                sweepAngle = fullSweep * animIntake,
                useCenter = false,
                topLeft = Offset(outerPad, outerPad),
                size = outerSize,
                style = Stroke(width = outerStroke, cap = StrokeCap.Round),
            )

            // Inner ring (Real-Time Burn Progress)
            val innerStroke = 3.8.dp.toPx()
            val innerPad = outerPad + outerStroke / 2f + 3.dp.toPx() + innerStroke / 2f
            val innerSize = Size(w - innerPad * 2, h - innerPad * 2)
            drawArc(
                color = innerTrack,
                startAngle = startAngle,
                sweepAngle = fullSweep,
                useCenter = false,
                topLeft = Offset(innerPad, innerPad),
                size = innerSize,
                style = Stroke(width = innerStroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = innerColor,
                startAngle = startAngle,
                sweepAngle = fullSweep * animBurn,
                useCenter = false,
                topLeft = Offset(innerPad, innerPad),
                size = innerSize,
                style = Stroke(width = innerStroke, cap = StrokeCap.Round),
            )
        }

        Column(
            modifier = Modifier.padding(top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = centerTopLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = centerBigValue,
                style = MaterialTheme.typography.displayMedium,
                color = if (isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = centerUnitLabel,
                style = MaterialTheme.typography.labelSmall,
                color = outerColor,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/**
 * 240-Degree 5-Zone Live Heart-Rate Speedometer Gauge:
 * Crystal-clear visual indicator showing which fat-burn zone your heart rate is in right now,
 * with a glowing position dot + pulsing heart icon!
 */
@Composable
fun HeartRateZoneGauge(
    hrBpm: Int,
    maxHr: Int,
    zoneLabel: String,
    isLiveMeasuring: Boolean,
    modifier: Modifier = Modifier,
) {
    val pct = ((hrBpm - 50f) / (maxHr - 50f).coerceAtLeast(80f)).coerceIn(0f, 1f)
    val animPct by animateFloatAsState(
        targetValue = pct,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "hrGaugePct",
    )

    val pulseScale = if (isLiveMeasuring) {
        val inf = rememberInfiniteTransition(label = "hrPulse")
        val s by inf.animateFloat(
            initialValue = 0.90f,
            targetValue = 1.18f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "hrPulseScale",
        )
        s
    } else {
        1f
    }

    // 5 harmonious dark-mode Monet-inspired zone colors (clearly distinguishable on AMOLED)
    val zoneColors = listOf(
        Color(0xFF7FA6E8), // Z1 静息
        Color(0xFF7CC4BC), // Z2 散步热身
        Color(0xFF6FE3B0), // Z3 燃脂黄金区 ★
        Color(0xFFEBC074), // Z4 有氧强化
        Color(0xFFFF8C82), // Z5 高强度冲刺
    )
    val activeZoneIdx = when {
        hrBpm < (maxHr * 0.50f) -> 0
        hrBpm < (maxHr * 0.60f) -> 1
        hrBpm <= (maxHr * 0.75f) -> 2
        hrBpm <= (maxHr * 0.85f) -> 3
        else -> 4
    }
    val activeColor = zoneColors[activeZoneIdx]

    Box(modifier = modifier.size(width = 128.dp, height = 96.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val d = minOf(size.width, size.height * 1.18f)
            val left = (size.width - d) / 2f
            val top = 4.dp.toPx()
            val arcSize = Size(d, d)
            val startDeg = 150f
            val totalSweep = 240f
            val gapDeg = 11f
            val segSweep = (totalSweep - gapDeg * 4f) / 5f

            // Subtle glow behind active zone
            val cx = left + d / 2f
            val cy = top + d / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(activeColor.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = d * 0.48f,
                ),
                radius = d * 0.48f,
                center = Offset(cx, cy),
            )

            // Draw 5 color-coded HR zone arcs
            zoneColors.forEachIndexed { idx, col ->
                val isCur = idx == activeZoneIdx
                val sw = if (isCur) 9.dp.toPx() else 6.dp.toPx()
                val segStart = startDeg + idx * (segSweep + gapDeg)
                drawArc(
                    color = if (isCur) col else col.copy(alpha = 0.34f),
                    startAngle = segStart,
                    sweepAngle = segSweep,
                    useCenter = false,
                    topLeft = Offset(left + 5.dp.toPx(), top + 5.dp.toPx()),
                    size = Size(arcSize.width - 10.dp.toPx(), arcSize.height - 10.dp.toPx()),
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
            }

            // Glowing live needle dot on the arc
            val dotAngleRad = ((startDeg + totalSweep * animPct) * PI / 180.0)
            val radius = (d - 10.dp.toPx()) / 2f
            val dotX = cx + (radius * cos(dotAngleRad)).toFloat()
            val dotY = cy + (radius * sin(dotAngleRad)).toFloat()
            drawCircle(color = Color.White, radius = 5.5.dp.toPx(), center = Offset(dotX, dotY))
            drawCircle(color = activeColor, radius = 3.2.dp.toPx(), center = Offset(dotX, dotY))
        }

        Column(
            modifier = Modifier.padding(top = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_m3_favorite),
                    contentDescription = null,
                    tint = activeColor,
                    modifier = Modifier
                        .size(13.dp)
                        .scale(pulseScale),
                )
                Text(
                    text = if (isLiveMeasuring) "实测中" else "BPM",
                    style = MaterialTheme.typography.labelSmall,
                    color = activeColor,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "$hrBpm",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = zoneLabel,
                style = MaterialTheme.typography.labelSmall,
                color = activeColor,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/**
 * Stacked 3-segment visual bar showing exact breakdown of Today's Total Burn:
 * Basal (Natural) + Steps (NEAT) + Workouts/Heart-Rate!
 */
@Composable
fun BurnBreakdownBar(
    naturalKcal: Int,
    stepKcal: Int,
    workoutKcal: Int,
    modifier: Modifier = Modifier,
) {
    val total = (naturalKcal + stepKcal + workoutKcal).coerceAtLeast(1).toFloat()
    val cNat = MaterialTheme.colorScheme.primary
    val cStep = MaterialTheme.colorScheme.secondary
    val cWork = MaterialTheme.colorScheme.error
    val track = MaterialTheme.colorScheme.surfaceContainerHigh

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp),
    ) {
        val h = size.height
        val r = CornerRadius(h / 2f, h / 2f)
        drawRoundRect(color = track, size = size, cornerRadius = r)

        val wNat = (size.width * (naturalKcal / total)).coerceAtLeast(if (naturalKcal > 0) 6f else 0f)
        val wStep = (size.width * (stepKcal / total)).coerceAtLeast(if (stepKcal > 0) 6f else 0f)
        val wWork = (size.width * (workoutKcal / total)).coerceAtLeast(if (workoutKcal > 0) 6f else 0f)
        val scale = if (wNat + wStep + wWork > size.width) size.width / (wNat + wStep + wWork) else 1f

        var x = 0f
        if (wNat > 0f) {
            val seg = wNat * scale
            drawRoundRect(color = cNat, topLeft = Offset(x, 0f), size = Size(seg, h), cornerRadius = r)
            x += seg + 2f
        }
        if (wStep > 0f && x < size.width) {
            val seg = (wStep * scale).coerceAtMost(size.width - x)
            drawRoundRect(color = cStep, topLeft = Offset(x, 0f), size = Size(seg, h), cornerRadius = r)
            x += seg + 2f
        }
        if (wWork > 0f && x < size.width) {
            val seg = (wWork * scale).coerceAtMost(size.width - x)
            drawRoundRect(color = cWork, topLeft = Offset(x, 0f), size = Size(seg, h), cornerRadius = r)
        }
    }
}

val HR_ZONE_PALETTE = listOf(
    Color(0xFF7FA6E8), // Z1 静息
    Color(0xFF7CC4BC), // Z2 热身散步
    Color(0xFF6FE3B0), // Z3 燃脂区
    Color(0xFFEBC074), // Z4 有氧强化
    Color(0xFFFF8C82), // Z5 高强度
)

/**
 * Live or historical heart-rate sparkline curve with faint 5-zone horizontal bands.
 */
@Composable
fun LiveHeartRateSparkline(
    bpmPoints: List<Int>,
    maxHr: Int,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val fillTop = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
    val trackBg = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp),
    ) {
        val w = size.width
        val h = size.height
        drawRoundRect(color = trackBg, size = size, cornerRadius = CornerRadius(10f, 10f))

        if (bpmPoints.size < 2) return@Canvas

        val lo = (bpmPoints.minOrNull() ?: 55).coerceAtMost(60) - 6
        val hi = maxOf((bpmPoints.maxOrNull() ?: 130) + 8, lo + 30)
        val span = (hi - lo).toFloat().coerceAtLeast(1f)

        // Subtle fat-burn zone highlight band (60%..75% maxHr)
        val z3Low = (maxHr * 0.60f)
        val z3High = (maxHr * 0.75f)
        if (z3High > lo && z3Low < hi) {
            val yTop = h * (1f - ((z3High.coerceAtMost(hi.toFloat()) - lo) / span))
            val yBot = h * (1f - ((z3Low.coerceAtLeast(lo.toFloat()) - lo) / span))
            drawRect(
                color = HR_ZONE_PALETTE[2].copy(alpha = 0.14f),
                topLeft = Offset(0f, yTop),
                size = Size(w, (yBot - yTop).coerceAtLeast(2f)),
            )
        }

        val padX = 6f
        val padY = 6f
        val plotW = (w - padX * 2).coerceAtLeast(1f)
        val plotH = (h - padY * 2).coerceAtLeast(1f)

        val linePath = Path()
        val areaPath = Path()
        var lastX = padX
        var lastY = h - padY
        bpmPoints.forEachIndexed { idx, bpm ->
            val x = padX + plotW * (idx.toFloat() / (bpmPoints.size - 1).coerceAtLeast(1))
            val norm = ((bpm - lo) / span).coerceIn(0f, 1f)
            val y = padY + plotH * (1f - norm)
            if (idx == 0) {
                linePath.moveTo(x, y)
                areaPath.moveTo(x, h - padY)
                areaPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                areaPath.lineTo(x, y)
            }
            lastX = x
            lastY = y
        }
        areaPath.lineTo(lastX, h - padY)
        areaPath.close()

        drawPath(
            path = areaPath,
            brush = Brush.verticalGradient(colors = listOf(fillTop, Color.Transparent)),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(color = Color.White, radius = 3.5.dp.toPx(), center = Offset(lastX, lastY))
        drawCircle(color = lineColor, radius = 2.dp.toPx(), center = Offset(lastX, lastY))
    }
}

/**
 * 5-zone stacked time distribution bar matching HeartRateZoneGauge colors (Z1..Z5).
 */
@Composable
fun HrZoneTimeBar(
    zoneSeconds: List<Int>,
    modifier: Modifier = Modifier,
) {
    val total = zoneSeconds.sum().coerceAtLeast(1).toFloat()
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp),
    ) {
        val h = size.height
        val r = CornerRadius(h / 2f, h / 2f)
        drawRoundRect(color = track, size = size, cornerRadius = r)
        var x = 0f
        zoneSeconds.forEachIndexed { idx, sec ->
            if (sec > 0 && x < size.width) {
                val col = HR_ZONE_PALETTE.getOrElse(idx) { HR_ZONE_PALETTE.last() }
                val seg = (size.width * (sec / total)).coerceAtLeast(5f).coerceAtMost(size.width - x)
                drawRoundRect(color = col, topLeft = Offset(x, 0f), size = Size(seg, h), cornerRadius = r)
                x += seg + 2f
            }
        }
    }
}

/**
 * 3-macro calorie-share stacked bar (Protein / Carbs / Fat), matching FoodYou & OpenNutriTracker.
 */
@Composable
fun MacroProportionBar(
    proteinG: Float,
    carbsG: Float,
    fatG: Float,
    modifier: Modifier = Modifier,
) {
    val pKcal = (proteinG * 4f).coerceAtLeast(0f)
    val cKcal = (carbsG * 4f).coerceAtLeast(0f)
    val fKcal = (fatG * 9f).coerceAtLeast(0f)
    val total = (pKcal + cKcal + fKcal).coerceAtLeast(1f)
    val cPro = MaterialTheme.colorScheme.primary
    val cCarb = MaterialTheme.colorScheme.secondary
    val cFat = MaterialTheme.colorScheme.tertiary
    val track = MaterialTheme.colorScheme.surfaceContainerHigh

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(7.dp),
    ) {
        val h = size.height
        val r = CornerRadius(h / 2f, h / 2f)
        drawRoundRect(color = track, size = size, cornerRadius = r)
        if (pKcal + cKcal + fKcal <= 0.1f) return@Canvas

        var x = 0f
        listOf(pKcal to cPro, cKcal to cCarb, fKcal to cFat).forEach { (v, col) ->
            if (v > 0f && x < size.width) {
                val seg = (size.width * (v / total)).coerceAtLeast(5f).coerceAtMost(size.width - x)
                drawRoundRect(color = col, topLeft = Offset(x, 0f), size = Size(seg, h), cornerRadius = r)
                x += seg + 2f
            }
        }
    }
}
