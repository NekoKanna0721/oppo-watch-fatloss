package com.watchdemo.sensor.ui

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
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
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ProgressIndicatorDefaults
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SegmentedCircularProgressIndicator
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import androidx.wear.compose.material3.lazy.transformedHeight
import com.watchdemo.sensor.R
import com.watchdemo.sensor.data.FatLossCoach
import com.watchdemo.sensor.data.FatLossMath
import com.watchdemo.sensor.data.FitRepository
import com.watchdemo.sensor.data.MicroWorkoutRoutine
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Feature 1: "今天吃什么？帮我配一顿饭" — 1-tap Chinese school canteen combos
 * matched to remaining calories & protein.
 */
@Composable
fun MealPlannerScreen(
    repository: FitRepository,
    onBack: () -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val today by repository.todaySummary.collectAsState()
    val weights by repository.weights.collectAsState()
    val history by repository.history14d.collectAsState()
    val energy = remember(profile, today, weights, history) {
        FatLossMath.calculateAdaptiveEnergy(profile, today, weights, history)
    }

    val slots = listOf("早饭", "午饭", "晚饭", "外食")
    val defaultIdx = remember {
        when (com.watchdemo.sensor.data.MealSlot.currentByClock()) {
            com.watchdemo.sensor.data.MealSlot.BREAKFAST -> 0
            com.watchdemo.sensor.data.MealSlot.LUNCH -> 1
            com.watchdemo.sensor.data.MealSlot.DINNER -> 2
            else -> 3
        }
    }
    var slotIdx by remember { mutableIntStateOf(defaultIdx) }
    val selectedSlot = slots[slotIdx]
    val combos = remember(selectedSlot) {
        when (selectedSlot) {
            "外食" -> FatLossCoach.canteenCombos.filter { it.slot == "外食" }
            "晚饭" -> FatLossCoach.canteenCombos.filter { it.slot == "晚饭" || it.slot == "加餐" }
            else -> FatLossCoach.canteenCombos.filter { it.slot == selectedSlot }
        }
    }

    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()
    val haptic = LocalHapticFeedback.current
    var justLoggedTitle by remember { mutableStateOf<String?>(null) }

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 32.dp, start = 8.dp, end = 8.dp),
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") { WatchPageHeader(title = "帮我配一顿", transformation = SurfaceTransformation(spec), onBack = onBack) }

            item(key = "remain") {
                Text(
                    text = "剩 ${energy.todayRemainingKcal} 大卡 · 点套餐直接记",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 1,
                )
            }

            if (justLoggedTitle != null) {
                item(key = "toast") {
                    Card(
                        onClick = { justLoggedTitle = null },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Text(
                            text = "已记入：$justLoggedTitle",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item(key = "slot") {
                WatchExpressiveToggleGroup(
                    options = slots,
                    selectedIndex = slotIdx,
                    onSelect = { slotIdx = it },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }

            items(combos, key = { it.id }) { combo ->
                val fitsBudget = combo.kcal <= energy.todayRemainingKcal + 40
                val fitBadge = if (fitsBudget) "✓ 刚好够吃" else "会略超余额"
                TitleCard(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        repository.addCanteenCombo(combo)
                        justLoggedTitle = "${combo.title} (${combo.kcal}大卡)"
                    },
                    title = {
                        Text(
                            text = "${combo.title} · ${combo.kcal}卡",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (fitsBudget) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Text(combo.itemsDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "$fitBadge · 蛋白 ${combo.protein.roundToInt()}g · ${combo.reason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (fitsBudget) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("点卡片 → 就吃这套，直接记上", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

/**
 * Feature 2: "零食要跑几圈？" — Instant school tuck-shop reality check!
 * Converts any snack or custom calorie value into 400m playground laps & walk minutes.
 */
@Composable
fun BurnCalcScreen(
    repository: FitRepository,
    onBack: () -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val haptic = LocalHapticFeedback.current
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    var selectedKcal by remember { mutableIntStateOf(495) }
    var selectedName by remember { mutableStateOf("大包薯片 (约90g)") }
    var selectedTip by remember { mutableStateOf("换成苹果/黄瓜，立省 400 大卡") }

    val laps = FatLossCoach.kcalToTrackLaps(selectedKcal, profile.currentWeightKg)
    val walkMin = FatLossCoach.kcalToWalkMinutes(selectedKcal, profile.currentWeightKg)

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 32.dp, start = 8.dp, end = 8.dp),
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") { WatchPageHeader(title = "要跑几圈？", transformation = SurfaceTransformation(spec), onBack = onBack) }

            // Shocking Reality Check Result Card
            item(key = "result") {
                Card(
                    onClick = {},
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(selectedName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onErrorContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "操场跑 ${"%.1f".format(Locale.US, laps)} 圈",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = "$selectedKcal 大卡 ≈ 快走 $walkMin 分钟",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = selectedTip,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Custom Calorie Adjuster
            item(key = "custom") {
                val s1 = remember { MutableInteractionSource() }
                val s2 = remember { MutableInteractionSource() }
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    spacing = 6.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    CenteredPillButton(
                        text = "-100大卡",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedKcal = (selectedKcal - 100).coerceAtLeast(50)
                            selectedName = "自定义热量"
                            selectedTip = "每少吃 100 大卡 ≈ 少跑 3 圈操场"
                        },
                        modifier = Modifier.weight(1f).animateWidth(s1),
                        interactionSource = s1,
                        textStyle = MaterialTheme.typography.labelMedium,
                    )
                    CenteredPillButton(
                        text = "+100大卡",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedKcal = (selectedKcal + 100).coerceAtMost(1500)
                            selectedName = "自定义热量"
                            selectedTip = "每多吃 100 大卡 ≈ 多快走 18 分钟"
                        },
                        modifier = Modifier.weight(1f).animateWidth(s2),
                        interactionSource = s2,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ),
                        textStyle = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            item(key = "list_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("点小卖部常见零食看看", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            items(FatLossCoach.snackTraps, key = { it.id }) { snack ->
                val sLaps = FatLossCoach.kcalToTrackLaps(snack.kcal, profile.currentWeightKg)
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedKcal = snack.kcal
                        selectedName = "${snack.name} (${snack.portion})"
                        selectedTip = snack.betterSwap
                    },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    label = { Text("${snack.name} · ${snack.kcal}卡", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                    secondaryLabel = { Text("约操场跑 ${"%.1f".format(Locale.US, sLaps)} 圈 · 钠${snack.sodiumMg}mg", maxLines = 1) },
                )
            }
        }
    }
}

/**
 * Feature 3: "课间/宿舍微运动计时器" — Zero heart-rate sensor battery drain!
 * Pure timer + wrist vibration cues for work/rest intervals + auto-logs calories on finish.
 */
@Composable
fun MicroWorkoutScreen(
    repository: FitRepository,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var activeRoutine by remember { mutableStateOf<MicroWorkoutRoutine?>(null) }

    if (activeRoutine != null) {
        MicroWorkoutTimerView(
            routine = activeRoutine!!,
            onFinish = {
                repository.logMicroWorkout(activeRoutine!!)
                vibrateWatch(ctx, isFinish = true)
                activeRoutine = null
            },
            onCancel = { activeRoutine = null },
        )
        return
    }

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
            item(key = "hdr") { WatchPageHeader(title = "课间微运动", transformation = SurfaceTransformation(spec), onBack = onBack) }

            item(key = "intro") {
                Text(
                    text = "不开耗电心率 · 震动提醒换动作",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            items(FatLossCoach.microWorkouts, key = { it.id }) { rt ->
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        activeRoutine = rt
                    },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    icon = {
                        Icon(painterResource(R.drawable.ic_m3_play), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    },
                    label = { Text("${rt.title} (${rt.totalSec / 60}分钟)", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                    secondaryLabel = { Text("消耗约 ${rt.estKcal} 大卡 · ${rt.benefit}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }
    }
}

@Composable
private fun MicroWorkoutTimerView(
    routine: MicroWorkoutRoutine,
    onFinish: () -> Unit,
    onCancel: () -> Unit,
) {
    val ctx = LocalContext.current
    var remainingSec by remember(routine.id) { mutableIntStateOf(routine.totalSec) }
    var isPaused by remember(routine.id) { mutableStateOf(false) }

    val elapsed = routine.totalSec - remainingSec
    val cycle = (routine.workSec + routine.restSec).coerceAtLeast(1)
    val inRest = routine.restSec > 0 && (elapsed % cycle) >= routine.workSec

    LaunchedEffect(routine.id, isPaused) {
        var lastRest = inRest
        while (remainingSec > 0 && !isPaused) {
            delay(1000L)
            remainingSec -= 1
            val nowElapsed = routine.totalSec - remainingSec
            val nowRest = routine.restSec > 0 && (nowElapsed % cycle) >= routine.workSec
            if (nowRest != lastRest && remainingSec > 0) {
                vibrateWatch(ctx, isFinish = false)
                lastRest = nowRest
            }
        }
        if (remainingSec == 0) {
            onFinish()
        }
    }

    val progress = (elapsed.toFloat() / routine.totalSec.coerceAtLeast(1)).coerceIn(0f, 1f)
    val animProg by animateFloatAsState(
        targetValue = progress,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "microProg",
    )
    val ringColor = if (inRest) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 68.dp, start = 8.dp, end = 8.dp),
        edgeButton = {
            EdgeButton(
                onClick = { isPaused = !isPaused },
                buttonSize = EdgeButtonSize.Small,
            ) {
                Text(if (isPaused) "继续计时" else "暂停", style = MaterialTheme.typography.labelLarge)
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") { WatchPageHeader(title = routine.title, transformation = SurfaceTransformation(spec), onBack = onCancel) }

            item(key = "ring") {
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
                        Box(modifier = Modifier.size(116.dp), contentAlignment = Alignment.Center) {
                            SegmentedCircularProgressIndicator(
                                segmentCount = 6,
                                progress = { animProg.coerceAtLeast(0.03f) },
                                modifier = Modifier.fillMaxSize(),
                                strokeWidth = 8.dp,
                                colors = ProgressIndicatorDefaults.colors(
                                    indicatorColor = ringColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ),
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (inRest) "休息一下" else "坚持做！",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ringColor,
                                )
                                val mm = remainingSec / 60
                                val ss = remainingSec % 60
                                Text(
                                    text = "%02d:%02d".format(Locale.US, mm, ss),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (inRest) routine.cueRest else routine.cueWork,
                            style = MaterialTheme.typography.titleSmall,
                            color = ringColor,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            item(key = "done_early") {
                CenteredPillButton(
                    text = "提前完成并记录",
                    onClick = onFinish,
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }
    }
}

private fun vibrateWatch(ctx: Context, isFinish: Boolean) {
    val vib = ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
    if (isFinish) {
        vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 60, 80, 90), intArrayOf(0, 180, 0, 255), -1))
    } else {
        vib.vibrate(VibrationEffect.createOneShot(50L, 180))
    }
}

/**
 * Feature 4: "3步一看就懂 · 新手教程" — Crystal-clear plain-Chinese walkthrough
 * so any student immediately understands how to use the watch app every day.
 */
@Composable
fun TutorialScreen(
    onOpenProfile: () -> Unit,
    onOpenCanteen: () -> Unit,
    onOpenBurnCalc: () -> Unit,
    onOpenWeekly: () -> Unit,
    onBack: () -> Unit,
) {
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 68.dp, start = 8.dp, end = 8.dp),
        edgeButton = {
            EdgeButton(
                onClick = onOpenCanteen,
                buttonSize = EdgeButtonSize.Small,
            ) {
                Text("开始记第一餐", style = MaterialTheme.typography.labelMedium)
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") { WatchPageHeader(title = "一天怎么用", transformation = SurfaceTransformation(spec), onBack = onBack) }

            item(key = "s1") {
                TitleCard(
                    onClick = onOpenProfile,
                    title = { Text("① 首次打开：填身高体重", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Text("只填一次！软件自动算出你「今天还能吃多少卡」，以及早/午/晚每餐预算。", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(3.dp))
                    Text("点我直接去设置 →", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }

            item(key = "s2") {
                TitleCard(
                    onClick = onOpenCanteen,
                    title = { Text("② 食堂打饭：点「记餐」", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Text("选早/午/晚饭 → 挑 70 款食堂菜，菜油大点「去油」；常吃的点★收藏，以后 1 秒记完！", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(3.dp))
                    Text("点我直接进食堂 →", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
            }

            item(key = "s3") {
                TitleCard(
                    onClick = onOpenBurnCalc,
                    title = { Text("③ 课间买零食：先查跑几圈", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Text("想买奶茶薯片前先看「要跑操场几圈」或查「69码」，实在饿了喝水或吃苹果！", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(3.dp))
                    Text("点我算零食圈数 →", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }

            item(key = "s4") {
                TitleCard(
                    onClick = onOpenWeekly,
                    title = { Text("④ 晚上/周末：看周报与围度", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                ) {
                    Text("平时完全不用后台挂着！步数自动计，周末记一次体重或腰围看真实减脂进度。", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(3.dp))
                    Text("点我看 7 天周报 →", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                }
            }
        }
    }
}
