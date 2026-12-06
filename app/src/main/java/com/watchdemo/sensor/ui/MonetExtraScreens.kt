package com.watchdemo.sensor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import androidx.wear.compose.material3.lazy.transformedHeight
import com.watchdemo.sensor.data.FatLossMath
import com.watchdemo.sensor.data.FitRepository
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Monet Dynamic Theme Picker (莫奈取色工坊):
 * Switch live between 6 authentic Google Material You Monet HCT palettes.
 */
@Composable
fun MonetThemeScreen(
    onBack: () -> Unit,
) {
    val current by MonetThemeStore.palette.collectAsState()
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 32.dp, start = 8.dp, end = 8.dp),
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") { WatchPageHeader(title = "莫奈取色", transformation = SurfaceTransformation(spec), onBack = onBack) }

            item(key = "tip") {
                Text(
                    text = "点选色盘，全表实时柔和莫奈换肤",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            items(MonetPalette.entries, key = { it.id }) { p ->
                val selected = p == current
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        MonetThemeStore.select(ctx, p)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (selected) p.scheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = if (selected) p.scheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        secondaryContentColor = if (selected) p.scheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    icon = {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(p.seedPreview)
                                    .then(
                                        if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else Modifier
                                    ),
                            )
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(p.accentPreview),
                            )
                        }
                    },
                    label = {
                        Text(
                            text = if (selected) "${p.title} ✓" else p.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    secondaryLabel = {
                        Text(p.subtitle, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                )
            }
        }
    }
}

/**
 * 7-Day Fat-Loss Weekly Review & Streak (7天减脂周报).
 */
@Composable
fun WeeklyReportScreen(
    repository: FitRepository,
    onBack: () -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val today by repository.todaySummary.collectAsState()
    val weights by repository.weights.collectAsState()
    val history by repository.history14d.collectAsState()
    val streakDays by repository.streakDays.collectAsState()

    val energy = remember(profile, today, weights, history) {
        FatLossMath.calculateAdaptiveEnergy(profile, today, weights, history)
    }

    val daysData = remember(history, today) {
        val map = history.associateBy { it.dateKey }
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayNames = arrayOf("日", "一", "二", "三", "四", "五", "六")
        (6 downTo 0).map { offset ->
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val dk = fmt.format(Date(c.timeInMillis))
            val label = dayNames[c.get(Calendar.DAY_OF_WEEK) - 1]
            val intake = if (dk == today.dateKey) today.intakeKcal else (map[dk]?.intakeKcal ?: 0)
            val workout = if (dk == today.dateKey) today.workoutKcal else (map[dk]?.workoutKcal ?: 0)
            Triple(label, intake, workout)
        }
    }

    val loggedDays = daysData.filter { it.second > 0 }
    val avgIntake = if (loggedDays.isNotEmpty()) loggedDays.map { it.second }.average().roundToInt() else 0
    val totalWorkout = daysData.sumOf { it.third }
    val totalDeficit = loggedDays.sumOf { (_, intake, w) ->
        (energy.sedentaryBaseKcal + 160 + w - intake)
    }
    val estJin = totalDeficit / 3850f // 1 斤纯脂肪 ≈ 3850 kcal
    val underCount = loggedDays.count { (_, intake, _) -> intake <= energy.todayTargetKcal + 50 }

    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 32.dp, start = 8.dp, end = 8.dp),
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") { WatchPageHeader(title = "7天减脂周报", transformation = SurfaceTransformation(spec), onBack = onBack) }

            item(key = "summary") {
                TitleCard(
                    onClick = {},
                    title = {
                        Text(
                            text = when {
                                loggedDays.isEmpty() -> "记餐后自动生成周报"
                                estJin >= 0f -> "本周预计瘦 ${"%.2f".format(Locale.US, estJin)} 斤"
                                else -> "本周热量偏高"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (estJin >= 0f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                    },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Text("记录${loggedDays.size}天 · 达标${underCount}天 · 连卡${streakDays}天", style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    Spacer(Modifier.height(2.dp))
                    Text("日均吃 $avgIntake 大卡 · 运动消耗 $totalWorkout 大卡", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }

            item(key = "chart") {
                val barOk = MaterialTheme.colorScheme.primary
                val barOver = MaterialTheme.colorScheme.error
                val barEmpty = MaterialTheme.colorScheme.surfaceContainerHigh
                val targetColor = MaterialTheme.colorScheme.secondary

                Card(
                    onClick = {},
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text("近7天摄入 vs 每日目标(虚线)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(74.dp),
                        ) {
                            val target = energy.todayTargetKcal.coerceAtLeast(1200).toFloat()
                            val maxVal = maxOf(target * 1.25f, (daysData.maxOfOrNull { it.second } ?: 0).toFloat() * 1.1f)
                            val slotW = size.width / 7f
                            val barW = slotW * 0.56f

                            val targetY = size.height * (1f - target / maxVal)
                            drawLine(
                                color = targetColor.copy(alpha = 0.7f),
                                start = Offset(0f, targetY),
                                end = Offset(size.width, targetY),
                                strokeWidth = 2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)),
                            )

                            daysData.forEachIndexed { idx, (_, intake, _) ->
                                val x = idx * slotW + (slotW - barW) / 2f
                                val h = if (intake <= 0) 6f else (size.height * (intake / maxVal)).coerceIn(8f, size.height)
                                val color = when {
                                    intake <= 0 -> barEmpty
                                    intake <= energy.todayTargetKcal + 50 -> barOk
                                    else -> barOver
                                }
                                drawRoundRect(
                                    color = color,
                                    topLeft = Offset(x, size.height - h),
                                    size = Size(barW, h),
                                    cornerRadius = CornerRadius(6f, 6f),
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                            daysData.forEach { (lbl, _, _) ->
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            item(key = "tip") {
                TitleCard(
                    onClick = {},
                    title = { Text("为什么看 7 天总账？", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Text("每累计少吃 3,850 大卡就能真实减掉 1 斤纯脂肪。偶尔食堂吃油了别放弃，只要一周总计在绿线内就照样瘦！", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * 2-Second Zero-Typing Custom Calorie / kJ Quick Logger (手输大卡快记).
 */
@Composable
fun QuickKcalScreen(
    repository: FitRepository,
    onBack: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    var unitIdx by remember { mutableIntStateOf(0) } // 0 = 大卡, 1 = 千焦(kJ)
    var rawValue by remember { mutableIntStateOf(200) }
    var tagIdx by remember { mutableIntStateOf(1) }
    val tags = listOf("食堂", "零食", "饮料")

    val computedKcal = if (unitIdx == 0) rawValue else (rawValue / 4.184f).roundToInt()

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 68.dp, start = 8.dp, end = 8.dp),
        edgeButton = {
            EdgeButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    repository.addManualKcal("手记${tags[tagIdx]}", computedKcal)
                    onBack()
                },
                buttonSize = EdgeButtonSize.Small,
            ) {
                Text("记入 ${computedKcal}卡", style = MaterialTheme.typography.labelMedium)
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") { WatchPageHeader(title = "手输快记", transformation = SurfaceTransformation(spec), onBack = onBack) }

            item(key = "unit") {
                WatchExpressiveToggleGroup(
                    options = listOf("大卡", "千焦kJ"),
                    selectedIndex = unitIdx,
                    onSelect = { next ->
                        if (next != unitIdx) {
                            rawValue = if (next == 1) (rawValue * 4.184f).roundToInt() else (rawValue / 4.184f).roundToInt()
                            unitIdx = next
                        }
                    },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }

            item(key = "val") {
                Card(
                    onClick = {},
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$rawValue ${if (unitIdx == 0) "大卡" else "kJ"}",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (unitIdx == 1) {
                            Text("≈ $computedKcal 大卡 (自动除以4.184)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }

            item(key = "adj1") {
                val s1 = remember { MutableInteractionSource() }
                val s2 = remember { MutableInteractionSource() }
                val step = if (unitIdx == 0) 50 else 200
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    spacing = 6.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    CenteredPillButton(
                        text = "-$step",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            rawValue = (rawValue - step).coerceAtLeast(10)
                        },
                        modifier = Modifier.weight(1f).animateWidth(s1),
                        interactionSource = s1,
                    )
                    CenteredPillButton(
                        text = "+$step",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            rawValue = (rawValue + step).coerceAtMost(9000)
                        },
                        modifier = Modifier.weight(1f).animateWidth(s2),
                        interactionSource = s2,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }

            item(key = "adj2") {
                val s1 = remember { MutableInteractionSource() }
                val s2 = remember { MutableInteractionSource() }
                val step = if (unitIdx == 0) 150 else 500
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    spacing = 6.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    CenteredPillButton(
                        text = "-$step",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            rawValue = (rawValue - step).coerceAtLeast(10)
                        },
                        modifier = Modifier.weight(1f).animateWidth(s1),
                        height = 34.dp,
                        interactionSource = s1,
                        textStyle = MaterialTheme.typography.labelMedium,
                    )
                    CenteredPillButton(
                        text = "+$step",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            rawValue = (rawValue + step).coerceAtMost(9000)
                        },
                        modifier = Modifier.weight(1f).animateWidth(s2),
                        height = 34.dp,
                        interactionSource = s2,
                        textStyle = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            item(key = "tag_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("分类标签", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item(key = "tag") {
                WatchExpressiveToggleGroup(
                    options = tags,
                    selectedIndex = tagIdx,
                    onSelect = { tagIdx = it },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }
        }
    }
}
