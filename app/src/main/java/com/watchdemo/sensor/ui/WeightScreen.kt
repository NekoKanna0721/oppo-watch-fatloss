package com.watchdemo.sensor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ButtonGroup
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.EdgeButtonSize
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.LinearProgressIndicator
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ProgressIndicatorDefaults
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import androidx.wear.compose.material3.lazy.transformedHeight
import com.watchdemo.sensor.R
import com.watchdemo.sensor.data.FatLossCoach
import com.watchdemo.sensor.data.FatLossMath
import com.watchdemo.sensor.data.FitRepository
import com.watchdemo.sensor.data.WeightEntry
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun WeightScreen(
    repository: FitRepository,
    onBack: () -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val weights by repository.weights.collectAsState()
    val yesterdayNa by repository.yesterdaySodiumMg.collectAsState()
    val today by repository.todaySummary.collectAsState()
    val haptic = LocalHapticFeedback.current
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    var draftKg by remember { mutableFloatStateOf(profile.currentWeightKg) }
    LaunchedEffect(profile.currentWeightKg) { draftKg = profile.currentWeightKg }

    val insight = remember(weights, yesterdayNa, today.intakeSodiumMg) {
        FatLossCoach.analyzeWeightTrend(weights, yesterdayNa, today.intakeSodiumMg)
    }

    val startKg = weights.lastOrNull()?.weightKg ?: profile.currentWeightKg
    val latestKg = weights.firstOrNull()?.weightKg ?: profile.currentWeightKg
    val lostKg = (startKg - latestKg).coerceAtLeast(0f)
    val totalNeedKg = (startKg - profile.targetWeightKg).coerceAtLeast(0.5f)
    val milestoneRatio = (lostKg / totalNeedKg).coerceIn(0f, 1f)
    val remainKg = (latestKg - profile.targetWeightKg).coerceAtLeast(0f)
    val badgeTitle = when {
        remainKg <= 0.1f -> "勋章：达成目标体重！"
        lostKg >= 5f -> "勋章：脱胎换骨 (-${"%.1f".format(Locale.US, lostKg)}kg)"
        lostKg >= 3f -> "勋章：渐入佳境 (-${"%.1f".format(Locale.US, lostKg)}kg)"
        lostKg >= 1f -> "勋章：初战告捷 (-${"%.1f".format(Locale.US, lostKg)}kg)"
        weights.isNotEmpty() -> "勋章：首日启程 (继续加油)"
        else -> "记录首次体重解锁启程勋章"
    }

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 68.dp, start = 8.dp, end = 8.dp),
        edgeButton = {
            EdgeButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    repository.recordWeight(draftKg.coerceIn(30f, 200f))
                },
                buttonSize = EdgeButtonSize.Small,
            ) {
                Text("记录体重", style = MaterialTheme.typography.labelLarge)
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") { WatchPageHeader(title = "体重与勋章", transformation = SurfaceTransformation(spec), onBack = onBack) }

            // Plain-Chinese Insight Card
            item(key = "insight") {
                TitleCard(
                    onClick = {},
                    title = {
                        Text(
                            text = insight.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (insight.isPositive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                        )
                    },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(
                        containerColor = if (insight.isPositive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                    ),
                ) {
                    Text(insight.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }

            // Milestone Progress Card
            item(key = "milestone") {
                Card(
                    onClick = {},
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(badgeTitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { milestoneRatio.coerceAtLeast(0.03f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            colors = ProgressIndicatorDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.tertiary,
                                trackColor = MaterialTheme.colorScheme.tertiaryContainer,
                            ),
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("已瘦 ${"%.1f".format(Locale.US, lostKg)} 公斤", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text("距目标还差 ${"%.1f".format(Locale.US, remainKg)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = FatLossMath.projectedGoalDateText(profile, latestKg),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }

            // Big Readable Scale Value
            item(key = "scale_val") {
                Card(
                    onClick = {},
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "${"%.1f".format(Locale.US, draftKg)} 公斤",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "点下方调数字，再点底栏记录",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Dead-Centered Fine Steppers (-0.1 / +0.1)
            item(key = "step_fine") {
                val m = remember { MutableInteractionSource() }
                val p = remember { MutableInteractionSource() }
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    spacing = 6.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    CenteredPillButton(
                        text = "-0.1",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            draftKg = ((draftKg - 0.1f) * 10f).roundToInt() / 10f
                        },
                        modifier = Modifier.weight(1f).animateWidth(m),
                        interactionSource = m,
                    )
                    CenteredPillButton(
                        text = "+0.1",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            draftKg = ((draftKg + 0.1f) * 10f).roundToInt() / 10f
                        },
                        modifier = Modifier.weight(1f).animateWidth(p),
                        interactionSource = p,
                    )
                }
            }

            // Dead-Centered Coarse Steppers (-0.5 / +0.5)
            item(key = "step_coarse") {
                val m = remember { MutableInteractionSource() }
                val p = remember { MutableInteractionSource() }
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    spacing = 6.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    CenteredPillButton(
                        text = "-0.5",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            draftKg = ((draftKg - 0.5f) * 10f).roundToInt() / 10f
                        },
                        modifier = Modifier.weight(1f).animateWidth(m),
                        height = 34.dp,
                        interactionSource = m,
                        textStyle = MaterialTheme.typography.labelMedium,
                    )
                    CenteredPillButton(
                        text = "+0.5",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            draftKg = ((draftKg + 0.5f) * 10f).roundToInt() / 10f
                        },
                        modifier = Modifier.weight(1f).animateWidth(p),
                        height = 34.dp,
                        interactionSource = p,
                        textStyle = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            if (insight.ewmaPoints.size >= 2) {
                item(key = "chart") {
                    Card(
                        onClick = {},
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text("灰点=称重 · 绿线=去水肿真实线", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            EwmaCanvas(points = insight.ewmaPoints.takeLast(14), targetKg = profile.targetWeightKg)
                        }
                    }
                }
            }

            if (weights.isNotEmpty()) {
                item(key = "hist_hdr") {
                    ListHeader(transformation = SurfaceTransformation(spec)) {
                        Text("历史记录 (点按删除)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(weights.take(8), key = { "wt_${it.id}" }) { entry ->
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            repository.deleteWeight(entry.id)
                        },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        icon = { Icon(painterResource(R.drawable.ic_m3_delete), contentDescription = "删除", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp)) },
                        label = { Text("${"%.1f".format(Locale.US, entry.weightKg)} 公斤") },
                        secondaryLabel = { Text(entry.dateKey) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EwmaCanvas(
    points: List<Pair<WeightEntry, Float>>,
    targetKg: Float,
) {
    val rawColor = MaterialTheme.colorScheme.outline
    val emaColor = MaterialTheme.colorScheme.primary
    val targetColor = MaterialTheme.colorScheme.secondary

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp),
    ) {
        val allY = points.map { it.first.weightKg } + points.map { it.second } + targetKg
        val minY = (allY.minOrNull() ?: 50f) - 0.5f
        val maxY = (allY.maxOrNull() ?: 80f) + 0.5f
        val rangeY = (maxY - minY).coerceAtLeast(1f)
        val stepX = size.width / (points.size - 1).coerceAtLeast(1)

        fun yFor(v: Float): Float = size.height - ((v - minY) / rangeY) * size.height

        val ty = yFor(targetKg)
        drawLine(
            color = targetColor.copy(alpha = 0.55f),
            start = Offset(0f, ty),
            end = Offset(size.width, ty),
            strokeWidth = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
        )

        val rawPath = Path()
        points.forEachIndexed { idx, p ->
            val x = idx * stepX
            val y = yFor(p.first.weightKg)
            if (idx == 0) rawPath.moveTo(x, y) else rawPath.lineTo(x, y)
        }
        drawPath(rawPath, color = rawColor.copy(alpha = 0.65f), style = Stroke(width = 2.5f, cap = StrokeCap.Round))
        points.forEachIndexed { idx, p ->
            drawCircle(color = rawColor, radius = 3.5f, center = Offset(idx * stepX, yFor(p.first.weightKg)))
        }

        val emaPath = Path()
        points.forEachIndexed { idx, p ->
            val x = idx * stepX
            val y = yFor(p.second)
            if (idx == 0) emaPath.moveTo(x, y) else emaPath.lineTo(x, y)
        }
        drawPath(emaPath, color = emaColor, style = Stroke(width = 5f, cap = StrokeCap.Round))
    }
}
