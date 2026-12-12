package com.watchdemo.sensor.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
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
import androidx.wear.compose.material3.SegmentedCircularProgressIndicator
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import androidx.wear.compose.material3.lazy.TransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.watchdemo.sensor.R
import com.watchdemo.sensor.data.CanteenCatalog
import com.watchdemo.sensor.data.FatLossMath
import com.watchdemo.sensor.data.FitRepository
import com.watchdemo.sensor.data.MealSlot
import com.watchdemo.sensor.service.WorkoutStateHolder
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    repository: FitRepository,
    onOpenCanteenForSlot: (MealSlot) -> Unit,
    onNavigate: (WatchRoute) -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val today by repository.todaySummary.collectAsState()
    val weights by repository.weights.collectAsState()
    val history14d by repository.history14d.collectAsState()
    val favorites by repository.favorites.collectAsState()
    val bodyMetrics by repository.bodyMetrics.collectAsState()
    val streakDays by repository.streakDays.collectAsState()
    val dbStats by repository.dbStats.collectAsState()
    val currentPalette by MonetThemeStore.palette.collectAsState()

    val minuteTick by produceState(initialValue = 0) {
        while (true) {
            delay(60_000L)
            value += 1
        }
    }

    val currentSlot = remember(minuteTick) { MealSlot.currentByClock() }
    val plan = remember(profile) { FatLossMath.calculatePlan(profile) }
    val sweetHrMid = (plan.fatBurnLowHr + plan.fatBurnHighHr) / 2
    val sweetHrPerMin = remember(profile) {
        FatLossMath.analyzeHeartRateBurn(sweetHrMid, 30, profile).kcalPerMin
    }
    val energy = remember(profile, today, weights, history14d, minuteTick) {
        FatLossMath.calculateAdaptiveEnergy(profile, today, weights, history14d)
    }

    val remain = energy.todayRemainingKcal
    val isOver = remain < 0
    val calRatio = (today.intakeKcal.toFloat() / energy.todayTargetKcal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val burnRatio = (energy.burnedSoFarKcal.toFloat() / energy.effectiveTdeeKcal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val proteinRatio = (today.intakeProtein / energy.proteinTargetG.coerceAtLeast(1)).coerceIn(0f, 1f)
    val waterRatio = (today.waterMl / 1500f).coerceIn(0f, 1f)

    // Crystal-clear 1-action guide telling the user EXACTLY what to do right now
    val currentSlotEaten = today.kcalForSlot(currentSlot)
    val currentSlotBudget = FatLossMath.mealSlotBudget(energy.todayTargetKcal, currentSlot)
    val (guideTitle, guideDesc, guideCta, guideAction) = remember(
        currentSlot, currentSlotEaten, currentSlotBudget, remain, today.waterMl, today.intakeSodiumMg, weights.size
    ) {
        when {
            today.intakeSodiumMg >= 1800 -> Quad(
                "现在先做：多喝水排盐",
                "今天已吃盐偏高（钠${today.intakeSodiumMg}mg），防明天水肿涨秤",
                "点此喝水 +1杯 →",
                { repository.addWater(250) },
            )
            isOver -> Quad(
                "今天吃超了，动 3 分钟就好",
                "已多吃 ${abs(remain)} 大卡，来组宿舍微运动平衡一下",
                "点此做课间微运动 →",
                { onNavigate(WatchRoute.MICRO_WORKOUT) },
            )
            currentSlotEaten == 0 && currentSlot == MealSlot.BREAKFAST -> Quad(
                "现在该做：记一下居家早饭",
                "在家早饭建议 ${currentSlotBudget} 卡以内，牛奶燕麦/鸡蛋三明治 1 秒记",
                "去记早饭 (居家/食堂) →",
                { onOpenCanteenForSlot(MealSlot.BREAKFAST) },
            )
            currentSlotEaten == 0 && currentSlot != MealSlot.SNACK -> Quad(
                "现在该做：记一下学校${currentSlot.label}",
                "食堂${currentSlot.label}建议 ${currentSlotBudget} 卡，不认菜名可用「3秒拼盘」",
                "去记${currentSlot.label}（250+款菜）→",
                { onOpenCanteenForSlot(currentSlot) },
            )
            today.waterMl < 750 -> Quad(
                "现在该做：顺手喝杯水",
                "今天只喝了 ${today.waterMl}ml，喝水能明显减少嘴馋",
                "点此直接 +250ml →",
                { repository.addWater(250) },
            )
            weights.isEmpty() -> Quad(
                "顺手做：记一次初始体重",
                "记下当前体重，解锁体重曲线与达标日期预测",
                "去记体重 →",
                { onNavigate(WatchRoute.WEIGHT) },
            )
            else -> Quad(
                "今日节奏很稳！还剩 $remain 卡",
                "想买零食前先查「要跑几圈」，或看 4 步使用指南",
                "看一天怎么用（4步图解）→",
                { onNavigate(WatchRoute.TUTORIAL) },
            )
        }
    }

    val animCal by animateFloatAsState(
        targetValue = calRatio,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "homeCal",
    )
    val animBurn by animateFloatAsState(
        targetValue = burnRatio,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "homeBurn",
    )
    val animProtein by animateFloatAsState(
        targetValue = proteinRatio,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "homeProtein",
    )
    val animWater by animateFloatAsState(
        targetValue = waterRatio,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "homeWater",
    )

    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()
    val haptic = LocalHapticFeedback.current

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 28.dp, bottom = 32.dp, start = 8.dp, end = 8.dp),
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            // 1. Live Workout Banner
            item(key = "live_workout") {
                ActiveWorkoutPill(
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.ACTIVITY) },
                )
            }

            // 2. Monet Hero Card: Viewport 1 shows Remaining + Eaten + Burned + Steps
            item(key = "hero") {
                Card(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNavigate(if (today.dietLogs.isNotEmpty()) WatchRoute.TODAY_DIARY else WatchRoute.PLAN)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier.size(100.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            SegmentedCircularProgressIndicator(
                                segmentCount = 5,
                                progress = { animCal.coerceAtLeast(0.03f) },
                                modifier = Modifier.fillMaxSize(),
                                strokeWidth = 7.5.dp,
                                colors = ProgressIndicatorDefaults.colors(
                                    indicatorColor = if (isOver) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    trackColor = if (isOver) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                ),
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (isOver) "今天多吃了" else "今天还能吃",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOver) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${abs(remain)}",
                                    style = MaterialTheme.typography.displayMedium,
                                    color = if (isOver) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "大卡",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HeroMiniStat(label = "已吃", value = "${today.intakeKcal}", valueColor = MaterialTheme.colorScheme.onSurface)
                            HeroMiniStat(label = "已消耗", value = "${energy.burnedSoFarKcal}", valueColor = MaterialTheme.colorScheme.secondary)
                            HeroMiniStat(label = "步数", value = "${today.dailySteps}", valueColor = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                }
            }

            // 3. Time-Aware 1-Tap Quick Action Buttons (Fits cleanly on viewport 1!)
            item(key = "quick_actions") {
                val eatSource = remember { MutableInteractionSource() }
                val waterSource = remember { MutableInteractionSource() }
                ButtonGroup(
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    spacing = 6.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    CenteredPillButton(
                        text = "记${currentSlot.label}",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenCanteenForSlot(currentSlot)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .animateWidth(eatSource),
                        height = 40.dp,
                        interactionSource = eatSource,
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
                        modifier = Modifier
                            .weight(1f)
                            .animateWidth(waterSource),
                        height = 40.dp,
                        interactionSource = waterSource,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                    )
                }
            }

            // 4. "现在一步怎么做" Crystal-Clear Next Action Card (Solves "不知道怎么用"!)
            item(key = "next_step") {
                TitleCard(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        guideAction()
                    },
                    title = { Text(guideTitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Text(guideDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Text(guideCta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }

            // 5. 4-Meal Diary Card (OpenNutriTracker / MacroTracker style — tap any meal to log!)
            item(key = "meal_diary") {
                Card(
                    onClick = { onOpenCanteenForSlot(currentSlot) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("今日四餐账本", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Text("点哪餐记哪餐", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        MealSlot.entries.forEach { slot ->
                            val eaten = today.kcalForSlot(slot)
                            val budget = FatLossMath.mealSlotBudget(energy.todayTargetKcal, slot)
                            val isNow = slot == currentSlot
                            val overSlot = eaten > budget + 40
                            val placeTag = when (slot) {
                                MealSlot.BREAKFAST -> "居家"
                                MealSlot.LUNCH, MealSlot.DINNER -> "食堂"
                                MealSlot.SNACK -> "零食"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isNow) MaterialTheme.colorScheme.surfaceContainerHigh
                                        else MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenCanteenForSlot(slot)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${slot.label} · $placeTag",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (isNow) FontWeight.Bold else FontWeight.Medium,
                                )
                                Text(
                                    text = if (eaten > 0) "${eaten}/${budget}卡" else "0/${budget}卡 +",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        overSlot -> MaterialTheme.colorScheme.error
                                        eaten > 0 -> MaterialTheme.colorScheme.secondary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                        if (today.dietLogs.isNotEmpty()) {
                            Text(
                                text = "查看 / 撤销今日已吃 (${today.dietLogs.size}条) →",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onNavigate(WatchRoute.TODAY_DIARY)
                                    }
                                    .padding(top = 2.dp),
                            )
                        }
                    }
                }
            }

            // 6. Real-Time Burn Ledger + Heart-Rate Burn Link + Streak Days
            item(key = "burn_ledger") {
                val fullDayDeficit = energy.effectiveTdeeKcal - today.intakeKcal
                val estFatG = (fullDayDeficit / 7.7f).roundToInt()
                val hrWorkouts = today.workouts.filter { it.avgHr > 0 }
                val hrBurnKcal = hrWorkouts.sumOf { it.activeKcal }
                Card(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNavigate(WatchRoute.HR_LAB)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("今日实时消耗", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = "${energy.burnedSoFarKcal} 卡",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { animBurn.coerceAtLeast(0.03f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            colors = ProgressIndicatorDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.secondary,
                                trackColor = MaterialTheme.colorScheme.secondaryContainer,
                            ),
                        )
                        Text(
                            text = "自然 ${energy.naturalBurnSoFarKcal} + 步数 ${energy.stepBurnKcal} + 运动 ${energy.workoutBurnKcal}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (hrBurnKcal > 0) {
                                "心率运动贡献 +${hrBurnKcal}卡 · 燃脂区${plan.fatBurnLowHr}~${plan.fatBurnHighHr}"
                            } else {
                                "燃脂心率 ${plan.fatBurnLowHr}~${plan.fatBurnHighHr} ≈ ${"%.1f".format(Locale.US, sweetHrPerMin)}卡/分 (点看)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = "全天预计 ${energy.effectiveTdeeKcal} 卡 · 连续打卡 ${streakDays} 天",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = if (fullDayDeficit >= 0) {
                                "今日热量缺口 ${fullDayDeficit} 大卡（约合 ${estFatG}g 脂肪）"
                            } else {
                                "已超全天消耗 ${abs(fullDayDeficit)} 大卡"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (fullDayDeficit >= 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            // 7. Protein, Macros & Water Card
            item(key = "bars") {
                Card(
                    onClick = { onNavigate(WatchRoute.TODAY_DIARY) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MetricBarRow(
                            label = "蛋白质 (抗饿保肌肉)",
                            valueText = "${today.intakeProtein.roundToInt()}/${energy.proteinTargetG}g",
                            progress = animProtein,
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primaryContainer,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("碳水 ${today.intakeCarbs.roundToInt()}/${energy.carbsTargetG}g", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("脂肪 ${today.intakeFat.roundToInt()}/${energy.fatTargetG}g", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                        }
                        MetricBarRow(
                            label = "饮水 (排盐消水肿)",
                            valueText = "${today.waterMl}/1500ml",
                            progress = animWater,
                            color = MaterialTheme.colorScheme.secondary,
                            trackColor = MaterialTheme.colorScheme.secondaryContainer,
                        )
                    }
                }
            }

            // === GROUP 1: 吃什么 & 查热量 ===
            item(key = "grp1_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("一、吃什么 & 查热量", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            item(key = "nav_canteen") {
                HomeNavPill(
                    title = "全场景食物库 (${CanteenCatalog.items.size}款)",
                    subtitle = "居家/食堂/KFC麦当劳/奶茶/火锅",
                    iconRes = R.drawable.ic_m3_restaurant,
                    iconTint = MaterialTheme.colorScheme.primary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onOpenCanteenForSlot(currentSlot) },
                )
            }
            item(key = "nav_tray") {
                HomeNavPill(
                    title = "不知道导啥？3秒拼盘",
                    subtitle = "不认菜名点3下 · 支持1秒盲估",
                    iconRes = R.drawable.ic_m3_sparkle,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.TRAY_BUILDER) },
                )
            }
            item(key = "nav_diary") {
                HomeNavPill(
                    title = "今日已吃明细 & 撤销",
                    subtitle = if (today.dietLogs.isNotEmpty()) "已记 ${today.dietLogs.size} 条 · 1键删/吃撑急救" else "查看三餐明细 · 三大营养素",
                    iconRes = R.drawable.ic_m3_plan,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.TODAY_DIARY) },
                )
            }
            item(key = "nav_favorites") {
                HomeNavPill(
                    title = "最近吃过 & 复制昨天",
                    subtitle = if (favorites.isNotEmpty()) "已存 ${favorites.size} 款常吃 · 1秒复刻" else "自动记最近吃过 · 复制昨天",
                    iconRes = R.drawable.ic_m3_favorite,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.FAVORITES) },
                )
            }
            item(key = "nav_mealplan") {
                HomeNavPill(
                    title = "帮我配一顿饭",
                    subtitle = "居家早/食堂/KFC麦当劳减脂套",
                    iconRes = R.drawable.ic_m3_sparkle,
                    iconTint = MaterialTheme.colorScheme.primary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.MEAL_PLANNER) },
                )
            }
            item(key = "nav_quick_kcal") {
                HomeNavPill(
                    title = "手输大卡 / 千焦快记",
                    subtitle = "看包装袋直接输 · 千焦自动换大卡",
                    iconRes = R.drawable.ic_m3_add,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.QUICK_KCAL) },
                )
            }
            item(key = "nav_burn") {
                HomeNavPill(
                    title = "零食要跑几圈？",
                    subtitle = "奶茶薯片折算操场圈数 · 瞬间劝退",
                    iconRes = R.drawable.ic_m3_fire,
                    iconTint = MaterialTheme.colorScheme.error,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.BURN_CALC) },
                )
            }
            item(key = "nav_barcode") {
                HomeNavPill(
                    title = "小卖部 69 码查零食",
                    subtitle = "${dbStats.second}款包装零食 · 查热量查钠",
                    iconRes = R.drawable.ic_m3_barcode,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.BARCODE) },
                )
            }
            item(key = "nav_food") {
                HomeNavPill(
                    title = "能不能吃？查食材",
                    subtitle = "${dbStats.first}种国标食物 · 红绿灯防踩雷",
                    iconRes = R.drawable.ic_m3_search,
                    iconTint = MaterialTheme.colorScheme.primary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.FOOD) },
                )
            }

            // === GROUP 2: 动起来 & 看变化 ===
            item(key = "grp2_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("二、动起来 & 看变化", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                }
            }
            item(key = "nav_hr_lab") {
                HomeNavPill(
                    title = "心率怎么影响耗卡？",
                    subtitle = "5区间每分钟耗卡 · 联动手表心率",
                    iconRes = R.drawable.ic_m3_favorite,
                    iconTint = MaterialTheme.colorScheme.error,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.HR_LAB) },
                )
            }
            item(key = "nav_activity") {
                HomeNavPill(
                    title = "体育课 / 步数 / 心率",
                    subtitle = "今日 ${today.dailySteps} 步 · 省电补录运动",
                    iconRes = R.drawable.ic_m3_steps,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.ACTIVITY) },
                )
            }
            item(key = "nav_micro") {
                HomeNavPill(
                    title = "课间3分钟微运动",
                    subtitle = "开合跳/靠墙站/平板 · 震动计时",
                    iconRes = R.drawable.ic_m3_timer,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.MICRO_WORKOUT) },
                )
            }
            item(key = "nav_weekly") {
                HomeNavPill(
                    title = "7天减脂周报",
                    subtitle = "7天热量柱状图 · 预计已瘦几斤",
                    iconRes = R.drawable.ic_m3_plan,
                    iconTint = MaterialTheme.colorScheme.primary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.WEEKLY_REPORT) },
                )
            }
            item(key = "nav_weight") {
                val latestW = weights.firstOrNull()?.weightKg ?: profile.currentWeightKg
                HomeNavPill(
                    title = "体重曲线 & 勋章",
                    subtitle = "当前 ${"%.1f".format(Locale.US, latestW)}kg · 目标 ${"%.1f".format(Locale.US, profile.targetWeightKg)}kg",
                    iconRes = R.drawable.ic_m3_scale,
                    iconTint = MaterialTheme.colorScheme.primary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.WEIGHT) },
                )
            }
            item(key = "nav_bodyfat") {
                val latestBf = bodyMetrics.firstOrNull()
                HomeNavPill(
                    title = "体脂率 & 腰围分析",
                    subtitle = if (latestBf != null) "体脂 ${"%.1f".format(Locale.US, latestBf.bodyFatPct)}% · 腰围 ${"%.0f".format(Locale.US, latestBf.waistCm)}cm" else "软尺算体脂率 · 腰高比看肚子",
                    iconRes = R.drawable.ic_m3_monitor_heart,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.BODY_FAT) },
                )
            }

            // === GROUP 3: 教程与外观设置 ===
            item(key = "grp3_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("三、使用教程 & 设置", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                }
            }
            item(key = "nav_tut") {
                HomeNavPill(
                    title = "一天怎么用？4步图解",
                    subtitle = "早上→食堂→零食→睡前，一看就懂",
                    iconRes = R.drawable.ic_m3_book,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.TUTORIAL) },
                )
            }
            item(key = "nav_monet") {
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNavigate(WatchRoute.MONET_THEME)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        secondaryContentColor = MaterialTheme.colorScheme.primary,
                    ),
                    icon = {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(13.dp)
                                    .clip(CircleShape)
                                    .background(currentPalette.seedPreview),
                            )
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(currentPalette.accentPreview),
                            )
                        }
                    },
                    label = {
                        Text("莫奈取色换肤", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    secondaryLabel = {
                        Text("当前：${currentPalette.title} · 6套色盘", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                )
            }
            item(key = "nav_plan") {
                HomeNavPill(
                    title = "我的消耗 & 减脂指南",
                    subtitle = "每天消耗约 ${energy.effectiveTdeeKcal} 大卡 · 打卡",
                    iconRes = R.drawable.ic_m3_book,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.PLAN) },
                )
            }
            item(key = "nav_profile") {
                HomeNavPill(
                    title = "个人身体设置",
                    subtitle = "${profile.age}岁 · ${profile.heightCm}cm · 修改目标",
                    iconRes = R.drawable.ic_m3_tune,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.PROFILE) },
                )
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun HeroMiniStat(
    label: String,
    value: String,
    valueColor: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = valueColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun MetricBarRow(
    label: String,
    valueText: String,
    progress: Float,
    color: Color,
    trackColor: Color,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Spacer(Modifier.height(3.dp))
        LinearProgressIndicator(
            progress = { progress.coerceAtLeast(0.02f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            colors = ProgressIndicatorDefaults.colors(
                indicatorColor = color,
                trackColor = trackColor,
            ),
        )
    }
}

@Composable
private fun TransformingLazyColumnItemScope.ActiveWorkoutPill(
    spec: TransformationSpec,
    transform: SurfaceTransformation,
    onClick: () -> Unit,
) {
    val live by WorkoutStateHolder.state.collectAsState()
    AnimatedVisibility(visible = live.isRunning, enter = fadeIn(), exit = fadeOut()) {
        val mm = live.elapsedSec / 60
        val ss = live.elapsedSec % 60
        val hrStr = live.currentHrBpm?.takeIf { it >= 40f }?.let { "${it.roundToInt()} 心率" } ?: "测心率中"
        Button(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .transformedHeight(this@ActiveWorkoutPill, spec),
            transformation = transform,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
            icon = {
                Icon(painterResource(R.drawable.ic_m3_favorite), contentDescription = null, modifier = Modifier.size(18.dp))
            },
            label = { Text("运动中 · $hrStr", maxLines = 1) },
            secondaryLabel = { Text("${live.activeKcal.roundToInt()}大卡 · %02d:%02d".format(mm, ss), maxLines = 1) },
        )
    }
}

@Composable
private fun TransformingLazyColumnItemScope.HomeNavPill(
    title: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
    iconTint: Color,
    spec: TransformationSpec,
    transform: SurfaceTransformation,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    FilledTonalButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        modifier = Modifier
            .fillMaxWidth()
            .transformedHeight(this, spec),
        transformation = transform,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        icon = {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(19.dp),
            )
        },
        label = {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        secondaryLabel = {
            Text(subtitle, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
    )
}
