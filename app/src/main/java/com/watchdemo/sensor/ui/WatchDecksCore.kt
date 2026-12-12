package com.watchdemo.sensor.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ButtonGroup
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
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
import com.watchdemo.sensor.data.CanteenCatalog
import com.watchdemo.sensor.data.FatLossCoach
import com.watchdemo.sensor.data.FatLossMath
import com.watchdemo.sensor.data.FitRepository
import com.watchdemo.sensor.data.MealSlot
import com.watchdemo.sensor.service.HomeSensorHelper
import com.watchdemo.sensor.service.QuickHrPhase
import com.watchdemo.sensor.service.WorkoutSensorService
import com.watchdemo.sensor.service.WorkoutStateHolder
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * DECK 0 — 「今日」Watch-Face Dual-Ring Cockpit:
 * Zero clutter. Viewport 1 fits Dual Concentric Monet Ring + Eaten/Burned/Steps + Primary Actions.
 * Below: Only 4 high-signal cards (4-Meal Progress, Macros/Water, Today's Latest Logs + Undo, Coach Tip).
 */
@Composable
fun TodayDeck(
    repository: FitRepository,
    onJumpToDeck: (Int) -> Unit,
    onOpenCanteenForSlot: (MealSlot) -> Unit,
    onNavigate: (WatchRoute) -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val today by repository.todaySummary.collectAsState()
    val weights by repository.weights.collectAsState()
    val history14d by repository.history14d.collectAsState()
    val streakDays by repository.streakDays.collectAsState()
    val liveWorkout by WorkoutStateHolder.state.collectAsState()

    val minuteTick by produceState(initialValue = 0) {
        while (true) {
            delay(60_000L)
            value += 1
        }
    }

    val currentSlot = remember(minuteTick) { MealSlot.currentByClock() }
    val energy = remember(profile, today, weights, history14d, minuteTick) {
        FatLossMath.calculateAdaptiveEnergy(profile, today, weights, history14d)
    }

    val remain = energy.todayRemainingKcal
    val isOver = remain < 0
    val intakeRatio = (today.intakeKcal.toFloat() / energy.todayTargetKcal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val burnRatio = (energy.burnedSoFarKcal.toFloat() / energy.effectiveTdeeKcal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val proteinRatio = (today.intakeProtein / energy.proteinTargetG.coerceAtLeast(1)).coerceIn(0f, 1f)
    val waterRatio = (today.waterMl / 1500f).coerceIn(0f, 1f)

    val animPro by animateFloatAsState(proteinRatio, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "tPro")
    val animWat by animateFloatAsState(waterRatio, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "tWat")

    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()
    val haptic = LocalHapticFeedback.current

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 28.dp, bottom = 28.dp, start = 8.dp, end = 8.dp),
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Live workout floating banner if running
            if (liveWorkout.isRunning) {
                item(key = "live_run") {
                    val mm = liveWorkout.elapsedSec / 60
                    val ss = liveWorkout.elapsedSec % 60
                    val hr = liveWorkout.currentHrBpm?.takeIf { it >= 45f }?.roundToInt()?.toString() ?: "--"
                    Button(
                        onClick = { onNavigate(WatchRoute.ACTIVITY) },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                        icon = { Icon(painterResource(R.drawable.ic_m3_favorite), contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("跟练中 · 心率 $hr", maxLines = 1) },
                        secondaryLabel = { Text("${liveWorkout.activeKcal.roundToInt()}卡 · %02d:%02d".format(mm, ss), maxLines = 1) },
                    )
                }
            }

            // 1. HERO DUAL-ARC WATCH FACE CARD (Fits 100% cleanly on Viewport 1!)
            item(key = "hero") {
                Card(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNavigate(if (today.dietLogs.isNotEmpty()) WatchRoute.TODAY_DIARY else WatchRoute.PLAN)
                    },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        DualCalorieBurnRing(
                            intakeProgress = intakeRatio,
                            burnProgress = burnRatio,
                            isOverBudget = isOver,
                            centerTopLabel = if (isOver) "多吃了" else "还能吃",
                            centerBigValue = "${abs(remain)}",
                            centerUnitLabel = "大卡",
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DeckMiniStat(
                                label = "已吃",
                                value = "${today.intakeKcal}",
                                color = MaterialTheme.colorScheme.onSurface,
                                onClick = { onNavigate(WatchRoute.TODAY_DIARY) },
                            )
                            DeckMiniStat(
                                label = "已消耗",
                                value = "${energy.burnedSoFarKcal}",
                                color = MaterialTheme.colorScheme.secondary,
                                onClick = { onJumpToDeck(2) },
                            )
                            DeckMiniStat(
                                label = "步数",
                                value = "${today.dailySteps}",
                                color = MaterialTheme.colorScheme.tertiary,
                                onClick = { onJumpToDeck(2) },
                            )
                        }
                    }
                }
            }

            // 2. GIANT THUMB ACTION BAR (Always visible on Viewport 1!)
            item(key = "actions") {
                val s1 = remember { MutableInteractionSource() }
                val s2 = remember { MutableInteractionSource() }
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    spacing = 6.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    CenteredPillButton(
                        text = "+ 记${currentSlot.label}",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onJumpToDeck(1)
                        },
                        modifier = Modifier.weight(1.08f).animateWidth(s1),
                        height = 38.dp,
                        interactionSource = s1,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                    CenteredPillButton(
                        text = "+1杯水",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            repository.addWater(250)
                        },
                        modifier = Modifier.weight(0.92f).animateWidth(s2),
                        height = 38.dp,
                        interactionSource = s2,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                    )
                }
            }

            // 3. VISUAL 4-MEAL PROGRESS CARD (Tap any slot to log directly!)
            item(key = "meals4") {
                Card(
                    onClick = { onJumpToDeck(1) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("今日四餐进度", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Text("左滑记餐/心率 →", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        MealSlot.entries.forEach { slot ->
                            val eaten = today.kcalForSlot(slot)
                            val budget = FatLossMath.mealSlotBudget(energy.todayTargetKcal, slot)
                            val ratio = (eaten.toFloat() / budget.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val isNow = slot == currentSlot
                            val overSlot = eaten > budget + 40
                            val place = when (slot) {
                                MealSlot.BREAKFAST -> "居家"
                                MealSlot.LUNCH, MealSlot.DINNER -> "食堂"
                                MealSlot.SNACK -> "零食"
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (isNow) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenCanteenForSlot(slot)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        text = "${slot.label}·$place",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (isNow) FontWeight.Bold else FontWeight.Medium,
                                    )
                                    Text(
                                        text = if (eaten > 0) "$eaten/$budget" else "0/$budget +",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when {
                                            overSlot -> MaterialTheme.colorScheme.error
                                            eaten > 0 -> MaterialTheme.colorScheme.secondary
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { ratio.coerceAtLeast(0.02f) },
                                    modifier = Modifier.fillMaxWidth().height(3.5.dp),
                                    colors = ProgressIndicatorDefaults.colors(
                                        indicatorColor = when {
                                            overSlot -> MaterialTheme.colorScheme.error
                                            isNow -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.secondary
                                        },
                                        trackColor = MaterialTheme.colorScheme.surfaceContainer,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            // 4. MACROS & WATER CARD (3-Macro Ratio Bar + Protein + Water)
            item(key = "macros_water") {
                Card(
                    onClick = { onNavigate(WatchRoute.TODAY_DIARY) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        MacroProportionBar(
                            proteinG = today.intakeProtein,
                            carbsG = today.intakeCarbs,
                            fatG = today.intakeFat,
                        )
                        CompactBarRow("蛋白质", "${today.intakeProtein.roundToInt()}/${energy.proteinTargetG}g", animPro, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("碳水 ${today.intakeCarbs.roundToInt()}/${energy.carbsTargetG}g", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text("脂肪 ${today.intakeFat.roundToInt()}/${energy.fatTargetG}g", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                        }
                        CompactBarRow("饮水", "${today.waterMl}/1500ml", animWat, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer)
                        Text(
                            text = "钠 ${today.intakeSodiumMg}mg · 已连续记录 ${streakDays} 天",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (today.intakeSodiumMg >= 2000) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 5. TODAY'S LOGS PREVIEW + 1-TAP UNDO
            item(key = "recent_diary") {
                val deficit = energy.effectiveTdeeKcal - today.intakeKcal
                val fatG = (deficit / 7.7f).roundToInt()
                TitleCard(
                    onClick = { onNavigate(WatchRoute.TODAY_DIARY) },
                    title = {
                        Text(
                            text = if (today.dietLogs.isNotEmpty()) "今日已记 ${today.dietLogs.size} 条明细" else "今日热量缺口预测",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    if (today.dietLogs.isEmpty()) {
                        Text("按当前代谢全天预计消耗 ${energy.effectiveTdeeKcal} 大卡，左滑一页立刻记餐！", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        today.dietLogs.take(2).forEach { log ->
                            Text(
                                text = "• [${log.mealSlot.label}] ${log.name} (${log.kcal}卡)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = if (deficit >= 0) "当前缺口 ${deficit}卡 (约瘦${fatG}g) · 点此管理/撤销 →" else "已超全天消耗 · 点此看吃撑急救 →",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (deficit >= 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

/**
 * DECK 1 — 「记餐」1-Swipe Fast Food Logger Hub:
 * Everything for logging meals is RIGHT HERE with 1 swipe from Home!
 * 3-Sec Tray Builder + Smart Meal Combos + Auto Recent Meals + 260+ Foods (11 Scenes) + Barcode/1662 DB.
 */
@Composable
fun FoodLogDeck(
    repository: FitRepository,
    activeSlot: MealSlot,
    onSelectSlot: (MealSlot) -> Unit,
    onOpenScene: (String, MealSlot) -> Unit,
    onOpenTrayBuilder: (MealSlot) -> Unit,
    onNavigate: (WatchRoute) -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val today by repository.todaySummary.collectAsState()
    val weights by repository.weights.collectAsState()
    val history by repository.history14d.collectAsState()
    val recentMeals by repository.recentMeals.collectAsState()
    val dbStats by repository.dbStats.collectAsState()

    val energy = remember(profile, today, weights, history) {
        FatLossMath.calculateAdaptiveEnergy(profile, today, weights, history)
    }
    val orderedScenes = remember(activeSlot) { CanteenCatalog.orderedScenesForSlot(activeSlot) }

    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()
    val haptic = LocalHapticFeedback.current
    var quickToast by remember { mutableStateOf<String?>(null) }

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 28.dp, bottom = 28.dp, start = 8.dp, end = 8.dp),
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // 1. Compact Budget + Slot Strip
            item(key = "log_budget") {
                val remain = energy.todayRemainingKcal
                val slotEaten = today.kcalForSlot(activeSlot)
                val slotBudget = FatLossMath.mealSlotBudget(energy.todayTargetKcal, activeSlot)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable { onNavigate(WatchRoute.TODAY_DIARY) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${activeSlot.label} $slotEaten/$slotBudget",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (remain >= 0) "剩 ${remain}卡" else "超 ${abs(remain)}卡",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (remain >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // 2. 4-Slot Meal Picker
            item(key = "log_slots") {
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    spacing = 3.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    MealSlot.entries.forEach { slot ->
                        val src = remember { MutableInteractionSource() }
                        val sel = slot == activeSlot
                        CenteredPillButton(
                            text = slot.label,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectSlot(slot)
                            },
                            modifier = Modifier.weight(1f).animateWidth(src),
                            height = 30.dp,
                            interactionSource = src,
                            colors = if (sel) {
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary,
                                )
                            } else {
                                ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            textStyle = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }

            // 3. Primary Power Bar: 3-Sec Tray Builder + Smart Meal Planner
            item(key = "power_row1") {
                val s1 = remember { MutableInteractionSource() }
                val s2 = remember { MutableInteractionSource() }
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    spacing = 5.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    CenteredPillButton(
                        text = "3秒拼盘",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenTrayBuilder(activeSlot)
                        },
                        modifier = Modifier.weight(1f).animateWidth(s1),
                        height = 38.dp,
                        interactionSource = s1,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                    CenteredPillButton(
                        text = "帮我配餐",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNavigate(WatchRoute.MEAL_PLANNER)
                        },
                        modifier = Modifier.weight(1f).animateWidth(s2),
                        height = 38.dp,
                        interactionSource = s2,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }

            // 4. Secondary Quick Row: Recent/Favorites + Manual Kcal/kJ
            item(key = "power_row2") {
                val s1 = remember { MutableInteractionSource() }
                val s2 = remember { MutableInteractionSource() }
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    spacing = 5.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    CenteredPillButton(
                        text = "常吃/复制",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNavigate(WatchRoute.FAVORITES)
                        },
                        modifier = Modifier.weight(1f).animateWidth(s1),
                        height = 33.dp,
                        interactionSource = s1,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                        textStyle = MaterialTheme.typography.labelSmall,
                    )
                    CenteredPillButton(
                        text = "手输卡/kJ",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNavigate(WatchRoute.QUICK_KCAL)
                        },
                        modifier = Modifier.weight(1f).animateWidth(s2),
                        height = 33.dp,
                        interactionSource = s2,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ),
                        textStyle = MaterialTheme.typography.labelSmall,
                    )
                }
            }

            // Quick Undo Toast when tapping inline recent meal
            item(key = "inline_toast") {
                AnimatedVisibility(visible = quickToast != null, enter = fadeIn(), exit = fadeOut()) {
                    Card(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            repository.undoLastDietLog { quickToast = null }
                        },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this@item, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Text(
                            text = "${quickToast.orEmpty()} (点此撤销)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // 5. Instant 1-Tap Recent Meals (Top 3 right inline!)
            if (recentMeals.isNotEmpty()) {
                item(key = "rec_hdr") {
                    ListHeader(transformation = SurfaceTransformation(spec)) {
                        Text("最近吃过 · 点 1 下即记", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
                items(recentMeals.take(3), key = { "qrec_${it.title}" }) { rec ->
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            repository.logFavoriteMeal(rec, activeSlot)
                            quickToast = "✓ 已记${activeSlot.label} +${rec.kcal}卡"
                        },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        icon = { Icon(painterResource(R.drawable.ic_m3_add), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(17.dp)) },
                        label = { Text(rec.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        secondaryLabel = { Text("${rec.kcal}卡 · 吃过${rec.useCount}次", maxLines = 1) },
                    )
                }
            }

            // 6. 11 Smart-Ordered Food Scenes (260+ items!)
            item(key = "scenes_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("全场景美食库 (${CanteenCatalog.items.size}款)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            items(orderedScenes, key = { "sc_${it.id}" }) { scene ->
                val count = remember(scene.id) { CanteenCatalog.itemsForScene(scene.id).size }
                val tint = when (scene.id) {
                    "快餐连锁", "火锅烤肉" -> MaterialTheme.colorScheme.error
                    "奶茶咖啡", "水果零食" -> MaterialTheme.colorScheme.tertiary
                    "居家早饭", "食堂素菜" -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.primary
                }
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenScene(scene.id, activeSlot)
                    },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    icon = { Icon(painterResource(R.drawable.ic_m3_restaurant), contentDescription = null, tint = tint, modifier = Modifier.size(18.dp)) },
                    label = { Text("${scene.title} ($count)", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = { Text(scene.subtitle, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }

            // 7. Barcode + 1,662 National Food DB
            item(key = "db_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("扫码查零食 & 国标库", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item(key = "db_barcode") {
                FilledTonalButton(
                    onClick = { onNavigate(WatchRoute.BARCODE) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    icon = { Icon(painterResource(R.drawable.ic_m3_barcode), contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp)) },
                    label = { Text("小卖部 69 码查零食", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                    secondaryLabel = { Text("${dbStats.second}款包装零食 · 查卡查钠", maxLines = 1) },
                )
            }
            item(key = "db_food") {
                FilledTonalButton(
                    onClick = { onNavigate(WatchRoute.FOOD) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    icon = { Icon(painterResource(R.drawable.ic_m3_search), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) },
                    label = { Text("国标食材红绿灯", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                    secondaryLabel = { Text("${dbStats.first}种食材 · GB 28050 高钠预警", maxLines = 1) },
                )
            }
        }
    }
}

/**
 * DECK 2 — 「心率」LIVE Heart-Rate & Calorie Burn Cockpit:
 * Completely solves "心率什么的看不清楚"!
 * Viewport 1: 240-deg 5-Zone Live Speedometer Gauge + Live Burn Rate (kcal/min & x-Resting) +
 *             Giant [ 实测心率 ] & [ 跟练燃脂 ] buttons.
 * Scroll down: Today's 3-color Burn Breakdown + Interactive HR Burn Simulator + 5-Zone Table + Quick Workouts!
 */
@Composable
fun HeartRateBurnDeck(
    repository: FitRepository,
    sensorHelper: HomeSensorHelper,
    hasPermissions: () -> Boolean,
    onRequestPermissions: () -> Unit,
    onNavigate: (WatchRoute) -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val today by repository.todaySummary.collectAsState()
    val weights by repository.weights.collectAsState()
    val history by repository.history14d.collectAsState()
    val quickHr by sensorHelper.quickHr.collectAsState()
    val restingHrs by repository.restingHrs.collectAsState()
    val liveWorkout by WorkoutStateHolder.state.collectAsState()

    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    val plan = remember(profile) { FatLossMath.calculatePlan(profile) }
    val zones = remember(profile) { FatLossMath.computeHeartRateZones(profile) }
    val energy = remember(profile, today, weights, history) {
        FatLossMath.calculateAdaptiveEnergy(profile, today, weights, history)
    }

    val sweetMid = (plan.fatBurnLowHr + plan.fatBurnHighHr) / 2
    var simHr by remember { mutableIntStateOf(restingHrs.firstOrNull()?.bpm ?: sweetMid) }
    var simMinutes by remember { mutableIntStateOf(30) }
    var loggedMsg by remember { mutableStateOf<String?>(null) }

    val isMeasuring = quickHr.phase == QuickHrPhase.WARMING_UP || quickHr.phase == QuickHrPhase.LOCKING
    LaunchedEffect(quickHr.liveBpm) {
        val bpm = quickHr.liveBpm
        if (bpm != null && bpm in 45..200) {
            simHr = bpm
        }
    }

    val displayHr = when {
        liveWorkout.isRunning && liveWorkout.currentHrBpm != null && liveWorkout.currentHrBpm!! >= 45f -> liveWorkout.currentHrBpm!!.roundToInt()
        quickHr.liveBpm != null && quickHr.liveBpm!! in 45..200 -> quickHr.liveBpm!!
        else -> simHr
    }
    val hrReport = remember(displayHr, simMinutes, profile) {
        FatLossMath.analyzeHeartRateBurn(displayHr, simMinutes, profile)
    }
    val maxZoneRate = zones.maxOfOrNull { it.kcalPerMin }?.coerceAtLeast(1f) ?: 12f

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 28.dp, bottom = 28.dp, start = 8.dp, end = 8.dp),
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // 1. HERO 240-DEGREE 5-ZONE LIVE HEART-RATE SPEEDOMETER CARD (Viewport 1!)
            item(key = "hr_hero") {
                Card(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        when {
                            isMeasuring -> sensorHelper.cancelQuickHrCheck()
                            !hasPermissions() -> onRequestPermissions()
                            else -> sensorHelper.startQuickHrCheck()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        HeartRateZoneGauge(
                            hrBpm = displayHr,
                            maxHr = plan.maxHr,
                            zoneLabel = hrReport.zoneLabel,
                            isLiveMeasuring = isMeasuring || liveWorkout.isRunning,
                        )
                        Text(
                            text = "${"%.1f".format(Locale.US, hrReport.kcalPerMin)} 卡/分 · 静坐的 ${"%.1f".format(Locale.US, hrReport.multiplierVsRest)} 倍",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Text(
                            text = if (isMeasuring) quickHr.message else "持续${simMinutes}分燃 ${hrReport.totalKcal}卡 (抵${"%.1f".format(Locale.US, hrReport.riceBowls)}碗饭)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // 2. GIANT LIVE PPG + LIVE WORKOUT BUTTONS (Viewport 1!)
            item(key = "hr_actions") {
                val s1 = remember { MutableInteractionSource() }
                val s2 = remember { MutableInteractionSource() }
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    spacing = 6.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    CenteredPillButton(
                        text = if (isMeasuring) "停测心率" else "实测心率",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            when {
                                isMeasuring -> sensorHelper.cancelQuickHrCheck()
                                !hasPermissions() -> onRequestPermissions()
                                else -> sensorHelper.startQuickHrCheck()
                            }
                        },
                        modifier = Modifier.weight(1f).animateWidth(s1),
                        height = 38.dp,
                        interactionSource = s1,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isMeasuring) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            contentColor = if (isMeasuring) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                    CenteredPillButton(
                        text = if (liveWorkout.isRunning) "跟练中" else "心率跟练",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNavigate(WatchRoute.ACTIVITY)
                        },
                        modifier = Modifier.weight(1f).animateWidth(s2),
                        height = 38.dp,
                        interactionSource = s2,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                    )
                }
            }

            // 3. TODAY'S 3-COLOR BURN BREAKDOWN CARD
            item(key = "burn_split") {
                Card(
                    onClick = {},
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("今日消耗拆解", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                            Text("${energy.burnedSoFarKcal} 卡", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        }
                        BurnBreakdownBar(
                            naturalKcal = energy.naturalBurnSoFarKcal,
                            stepKcal = energy.stepBurnKcal,
                            workoutKcal = energy.workoutBurnKcal,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("基础 ${energy.naturalBurnSoFarKcal}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text("步数 ${energy.stepBurnKcal}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text("运动 ${energy.workoutBurnKcal}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                        val b1 = remember { MutableInteractionSource() }
                        val b2 = remember { MutableInteractionSource() }
                        ButtonGroup(modifier = Modifier.fillMaxWidth(), spacing = 5.dp, contentPadding = PaddingValues(0.dp)) {
                            CenteredPillButton(
                                text = "-1000步",
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    repository.adjustDailyStepsManual(-1000L)
                                },
                                modifier = Modifier.weight(1f).animateWidth(b1),
                                height = 30.dp,
                                interactionSource = b1,
                                textStyle = MaterialTheme.typography.labelSmall,
                            )
                            CenteredPillButton(
                                text = "+1000步",
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    repository.adjustDailyStepsManual(1000L)
                                },
                                modifier = Modifier.weight(1f).animateWidth(b2),
                                height = 30.dp,
                                interactionSource = b2,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                                textStyle = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }

            // 3.5 RESTING HEART-RATE TREND CURVE (or Live Workout HR Curve)
            if (liveWorkout.isRunning && liveWorkout.hrHistory.size >= 2) {
                item(key = "live_hr_spark") {
                    Card(
                        onClick = { onNavigate(WatchRoute.ACTIVITY) },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("实时运动心率曲线", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text("均 ${liveWorkout.avgHrBpm}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                            LiveHeartRateSparkline(bpmPoints = liveWorkout.hrHistory, maxHr = plan.maxHr)
                            if (liveWorkout.zoneSeconds.sum() > 0) {
                                HrZoneTimeBar(zoneSeconds = liveWorkout.zoneSeconds)
                            }
                        }
                    }
                }
            } else if (restingHrs.size >= 2) {
                item(key = "rhr_spark") {
                    val ordered = remember(restingHrs) { restingHrs.take(14).reversed().map { it.bpm } }
                    val avgRhr = ordered.average().roundToInt()
                    Card(
                        onClick = {},
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("静息心率趋势 (${ordered.size}次)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text("均值 $avgRhr", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                            LiveHeartRateSparkline(bpmPoints = ordered, maxHr = plan.maxHr)
                        }
                    }
                }
            }

            // 4. INTERACTIVE HEART-RATE IMPACT SIMULATOR
            item(key = "sim_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("调心率/时长 · 看耗卡变化", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            item(key = "sim_hr") {
                val s1 = remember { MutableInteractionSource() }
                val s2 = remember { MutableInteractionSource() }
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    spacing = 5.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    CenteredPillButton(
                        text = "-10 心率",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            simHr = (simHr - 10).coerceAtLeast(55)
                        },
                        modifier = Modifier.weight(1f).animateWidth(s1),
                        height = 33.dp,
                        interactionSource = s1,
                        textStyle = MaterialTheme.typography.labelSmall,
                    )
                    CenteredPillButton(
                        text = "+10 心率",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            simHr = (simHr + 10).coerceAtMost(195)
                        },
                        modifier = Modifier.weight(1f).animateWidth(s2),
                        height = 33.dp,
                        interactionSource = s2,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        textStyle = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            item(key = "sim_min") {
                val s1 = remember { MutableInteractionSource() }
                val s2 = remember { MutableInteractionSource() }
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    spacing = 5.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    CenteredPillButton(
                        text = "-10分",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            simMinutes = (simMinutes - 10).coerceAtLeast(10)
                        },
                        modifier = Modifier.weight(0.85f).animateWidth(s1),
                        height = 33.dp,
                        interactionSource = s1,
                        textStyle = MaterialTheme.typography.labelSmall,
                    )
                    CenteredPillButton(
                        text = "记入 +${hrReport.extraVsRestKcal}净卡",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            repository.logHeartRateSimulatedWorkout(displayHr, simMinutes, hrReport.extraVsRestKcal)
                            loggedMsg = "✓ 已记入净运动消耗 +${hrReport.extraVsRestKcal}大卡"
                        },
                        modifier = Modifier.weight(1.3f).animateWidth(s2),
                        height = 33.dp,
                        interactionSource = s2,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                        textStyle = MaterialTheme.typography.labelSmall,
                    )
                }
            }

            item(key = "sim_toast") {
                AnimatedVisibility(visible = loggedMsg != null, enter = fadeIn(), exit = fadeOut()) {
                    Card(
                        onClick = { loggedMsg = null },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this@item, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Text(loggedMsg.orEmpty(), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // 5. 5 HEART-RATE ZONES VISUAL REFERENCE (Tap any zone to snap dial!)
            item(key = "z_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("我的 5 大心率区间 (点切换)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
            items(zones, key = { "dz_${it.name}" }) { z ->
                val mid = (z.lowHr + z.highHr) / 2
                val ratio = (z.kcalPerMin / maxZoneRate).coerceIn(0.08f, 1f)
                val accent = if (z.isSweetSpot) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                Card(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        simHr = mid
                    },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(
                        containerColor = if (z.isSweetSpot) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(z.name, style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.Bold)
                            Text("${z.lowHr}~${z.highHr}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier.fillMaxWidth().height(4.5.dp),
                            colors = ProgressIndicatorDefaults.colors(indicatorColor = accent, trackColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        )
                        Text("${"%.1f".format(Locale.US, z.kcalPerMin)}卡/分 · 30分燃${z.kcalPer30Min}卡", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                    }
                }
            }

            // 6. Zero-Battery Quick Workout Log & 3-Min Break Micro-Workout
            item(key = "qw_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("省电运动补录 & 微运动", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item(key = "micro_entry") {
                FilledTonalButton(
                    onClick = { onNavigate(WatchRoute.MICRO_WORKOUT) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    icon = { Icon(painterResource(R.drawable.ic_m3_timer), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp)) },
                    label = { Text("课间 3 分钟微运动", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                    secondaryLabel = { Text("震动提醒 · 不亮心率灯零耗电", maxLines = 1) },
                )
            }
            items(FatLossCoach.quickActivities.take(4), key = { "qa_${it.id}" }) { act ->
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        repository.logQuickActivity(act)
                        loggedMsg = "✓ 已补录：${act.title} +${act.kcal}卡"
                    },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    icon = { Icon(painterResource(R.drawable.ic_m3_fire), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp)) },
                    label = { Text(act.title, style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                    secondaryLabel = { Text("+${act.kcal}大卡 · ${act.hint}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }
    }
}

@Composable
private fun DeckMiniStat(
    label: String,
    value: String,
    color: Color,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleSmall, color = color, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun CompactBarRow(
    label: String,
    valueText: String,
    progress: Float,
    color: Color,
    trackColor: Color,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Spacer(Modifier.height(2.dp))
        LinearProgressIndicator(
            progress = { progress.coerceAtLeast(0.02f) },
            modifier = Modifier.fillMaxWidth().height(5.dp),
            colors = ProgressIndicatorDefaults.colors(indicatorColor = color, trackColor = trackColor),
        )
    }
}
