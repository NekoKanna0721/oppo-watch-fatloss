package com.watchdemo.sensor.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ButtonGroup
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import androidx.wear.compose.material3.lazy.transformedHeight
import com.watchdemo.sensor.BuildConfig
import com.watchdemo.sensor.R
import com.watchdemo.sensor.data.FatLossMath
import com.watchdemo.sensor.data.FitRepository
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * DECK 3 — 「进度」7-Day Bar Chart, Weight Trend, Body Fat & Snack Reality Check.
 */
@Composable
fun ProgressDeck(
    repository: FitRepository,
    onNavigate: (WatchRoute) -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val today by repository.todaySummary.collectAsState()
    val weights by repository.weights.collectAsState()
    val bodyMetrics by repository.bodyMetrics.collectAsState()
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

    // Strictly exclude incomplete today from projected fat-loss math so half-eaten days do not inflate deficit.
    val completedDays = daysData.dropLast(1).filter { it.second > 0 }
    val loggedDays = daysData.filter { it.second > 0 }
    val baseDailyBurn = (energy.bmrKcal * profile.activityLevel.factor).roundToInt()
    val totalDeficit = completedDays.sumOf { (_, intake, w) -> (baseDailyBurn + w - intake) }
    val estJin = totalDeficit / 3850f
    val underCount = completedDays.count { (_, intake, _) -> intake <= energy.todayTargetKcal + 50 }
    val latestW = weights.firstOrNull()?.weightKg ?: profile.currentWeightKg
    val goalText = FatLossMath.projectedGoalDateText(profile, latestW)

    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 28.dp, bottom = 28.dp, start = 8.dp, end = 8.dp),
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // 1. HERO 7-DAY BAR CHART CARD (Visible immediately on Viewport 1!)
            item(key = "wk_hero") {
                val barOk = MaterialTheme.colorScheme.primary
                val barOver = MaterialTheme.colorScheme.error
                val barEmpty = MaterialTheme.colorScheme.surfaceContainerHigh
                val targetColor = MaterialTheme.colorScheme.secondary

                Card(
                    onClick = { onNavigate(WatchRoute.WEEKLY_REPORT) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = when {
                                    completedDays.isEmpty() -> "7天减脂周报"
                                    estJin >= 0f -> "近${completedDays.size}天约瘦 ${"%.2f".format(Locale.US, estJin)} 斤"
                                    else -> "近${completedDays.size}天偏高"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = if (estJin >= 0f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                maxLines = 1,
                            )
                            Text("连卡${streakDays}天", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(6.dp))
                        Canvas(modifier = Modifier.fillMaxWidth().height(60.dp)) {
                            val target = energy.todayTargetKcal.coerceAtLeast(1200).toFloat()
                            val maxVal = maxOf(target * 1.25f, (daysData.maxOfOrNull { it.second } ?: 0).toFloat() * 1.1f)
                            val slotW = size.width / 7f
                            val barW = slotW * 0.56f

                            val targetY = size.height * (1f - target / maxVal)
                            drawLine(
                                color = targetColor.copy(alpha = 0.72f),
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
                        Spacer(Modifier.height(3.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                            daysData.forEach { (lbl, _, _) ->
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "完整${completedDays.size}天 · 达标${underCount}天 · 目标${energy.todayTargetKcal}卡",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }

            // 2. WEIGHT & GOAL DATE PILL (Visible right below chart on Viewport 1!)
            item(key = "p_weight") {
                FilledTonalButton(
                    onClick = { onNavigate(WatchRoute.WEIGHT) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        secondaryContentColor = MaterialTheme.colorScheme.primary,
                    ),
                    icon = { Icon(painterResource(R.drawable.ic_m3_scale), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) },
                    label = { Text("体重 ${"%.1f".format(Locale.US, latestW)} → ${"%.1f".format(Locale.US, profile.targetWeightKg)}kg", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                    secondaryLabel = { Text(goalText, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }

            // 3. BODY FAT & WAISTLINE CARD
            item(key = "p_bodyfat") {
                val latestBf = bodyMetrics.firstOrNull()
                FilledTonalButton(
                    onClick = { onNavigate(WatchRoute.BODY_FAT) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    icon = { Icon(painterResource(R.drawable.ic_m3_monitor_heart), contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp)) },
                    label = { Text("体脂率 & 腰围分析", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                    secondaryLabel = {
                        Text(
                            text = if (latestBf != null) "体脂 ${"%.1f".format(Locale.US, latestBf.bodyFatPct)}% · 腰围 ${"%.0f".format(Locale.US, latestBf.waistCm)}cm" else "软尺海军法 · 平台期看腰围",
                            maxLines = 1,
                        )
                    },
                )
            }

            // 4. SNACK REALITY CHECK
            item(key = "p_burn") {
                FilledTonalButton(
                    onClick = { onNavigate(WatchRoute.BURN_CALC) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    icon = { Icon(painterResource(R.drawable.ic_m3_fire), contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) },
                    label = { Text("零食要跑操场几圈？", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                    secondaryLabel = { Text("薯片奶茶折算圈数 · 瞬间劝退", maxLines = 1) },
                )
            }

            // 5. DAILY HABITS & GUIDE
            item(key = "p_plan") {
                FilledTonalButton(
                    onClick = { onNavigate(WatchRoute.PLAN) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    icon = { Icon(painterResource(R.drawable.ic_m3_book), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp)) },
                    label = { Text("消耗详解 & 校园干货", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                    secondaryLabel = { Text("每日消耗约 ${energy.effectiveTdeeKcal} 大卡 · 习惯打卡", maxLines = 1) },
                )
            }
        }
    }
}

/**
 * DECK 4 — 「设置」Live 3x2 Monet Dynamic Color Studio, Profile, Walkthrough, JSON Export & OSS About.
 */
@Composable
fun SettingsMonetDeck(
    repository: FitRepository,
    onNavigate: (WatchRoute) -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val currentPalette by MonetThemeStore.palette.collectAsState()
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()
    var exportStatus by remember { mutableStateOf<String?>(null) }

    val row1Palettes = remember { MonetPalette.entries.take(3) }
    val row2Palettes = remember { MonetPalette.entries.drop(3) }

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 28.dp, bottom = 28.dp, start = 8.dp, end = 8.dp),
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "m_hdr") {
                Text(
                    text = "配色主题 · ${currentPalette.title.substringAfter("· ")}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // 3x2 Live Tactile Monet Swatch Grid (Tap ANY tile -> instant whole-watch color morph!)
            item(key = "m_row1") {
                MonetSwatchRow(
                    palettes = row1Palettes,
                    selected = currentPalette,
                    onPick = { p ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        MonetThemeStore.select(ctx, p)
                    },
                    modifier = Modifier.transformedHeight(this, spec),
                )
            }
            item(key = "m_row2") {
                MonetSwatchRow(
                    palettes = row2Palettes,
                    selected = currentPalette,
                    onPick = { p ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        MonetThemeStore.select(ctx, p)
                    },
                    modifier = Modifier.transformedHeight(this, spec),
                )
            }

            // Personal Body Settings Card
            item(key = "s_profile") {
                FilledTonalButton(
                    onClick = { onNavigate(WatchRoute.PROFILE) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    icon = { Icon(painterResource(R.drawable.ic_m3_tune), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) },
                    label = { Text("个人身体参数", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                    secondaryLabel = { Text("${profile.age}岁·${profile.heightCm}cm · 目标${"%.0f".format(Locale.US, profile.targetWeightKg)}kg", maxLines = 1) },
                )
            }

            // 4-Step Guide
            item(key = "s_tut") {
                FilledTonalButton(
                    onClick = { onNavigate(WatchRoute.TUTORIAL) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    icon = { Icon(painterResource(R.drawable.ic_m3_book), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp)) },
                    label = { Text("一天怎么用？4步图解", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                    secondaryLabel = { Text("早/午/晚/零食操作一看就懂", maxLines = 1) },
                )
            }

            // Full Offline JSON Backup & Restore (all 11 SQLite tables)
            item(key = "s_export") {
                val b1 = remember { MutableInteractionSource() }
                val b2 = remember { MutableInteractionSource() }
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    spacing = 5.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    CenteredPillButton(
                        text = "导出全量备份",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            repository.exportOfflineBackupJson(ctx) { msg -> exportStatus = msg }
                        },
                        modifier = Modifier.weight(1f).animateWidth(b1),
                        height = 36.dp,
                        interactionSource = b1,
                        textStyle = MaterialTheme.typography.labelSmall,
                    )
                    CenteredPillButton(
                        text = "恢复最近备份",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            repository.importLatestBackupJson(ctx) { msg -> exportStatus = msg }
                        },
                        modifier = Modifier.weight(1f).animateWidth(b2),
                        height = 36.dp,
                        interactionSource = b2,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                        textStyle = MaterialTheme.typography.labelSmall,
                    )
                }
            }

            item(key = "s_export_msg") {
                AnimatedVisibility(visible = exportStatus != null, enter = fadeIn(), exit = fadeOut()) {
                    Text(
                        text = exportStatus.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Open-Source About Card
            item(key = "s_about") {
                TitleCard(
                    onClick = {},
                    title = { Text("轻脂手表 v${BuildConfig.VERSION_NAME} · MIT", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Text("本地离线存储 · 无网络权限", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(2.dp))
                    Text("GitHub: NekoKanna0721/oppo-watch-fatloss", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun MonetSwatchRow(
    palettes: List<MonetPalette>,
    selected: MonetPalette,
    onPick: (MonetPalette) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        palettes.forEach { p ->
            val isSel = p == selected
            val shortName = p.title.substringAfter("· ")
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSel) p.scheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer)
                    .then(
                        if (isSel) Modifier.border(1.5.dp, p.seedPreview, RoundedCornerShape(14.dp))
                        else Modifier
                    )
                    .clickable { onPick(p) }
                    .padding(vertical = 7.dp, horizontal = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(13.dp).clip(CircleShape).background(p.seedPreview))
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(p.accentPreview))
                }
                Text(
                    text = shortName,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSel) p.scheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}
