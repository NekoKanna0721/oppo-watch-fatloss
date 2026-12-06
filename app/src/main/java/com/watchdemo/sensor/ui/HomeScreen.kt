package com.watchdemo.sensor.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextAlign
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
import com.watchdemo.sensor.data.FatLossCoach
import com.watchdemo.sensor.data.FatLossMath
import com.watchdemo.sensor.data.FitRepository
import com.watchdemo.sensor.service.WorkoutStateHolder
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    repository: FitRepository,
    onNavigate: (WatchRoute) -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val today by repository.todaySummary.collectAsState()
    val weights by repository.weights.collectAsState()
    val history14d by repository.history14d.collectAsState()
    val yesterdayNa by repository.yesterdaySodiumMg.collectAsState()
    val dbStats by repository.dbStats.collectAsState()
    val currentPalette by MonetThemeStore.palette.collectAsState()

    // Lightweight 60s foreground tick so real-time burned-so-far stays accurate while viewing
    val minuteTick by produceState(initialValue = 0) {
        while (true) {
            delay(60_000L)
            value += 1
        }
    }

    val energy = remember(profile, today, weights, history14d, minuteTick) {
        FatLossMath.calculateAdaptiveEnergy(profile, today, weights, history14d)
    }
    val advice = remember(profile, today, energy, weights, yesterdayNa) {
        FatLossCoach.buildCampusAdvice(profile, today, energy, weights, yesterdayNa)
    }

    val remain = energy.todayRemainingKcal
    val isOver = remain < 0
    val calRatio = (today.intakeKcal.toFloat() / energy.todayTargetKcal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val burnRatio = (energy.burnedSoFarKcal.toFloat() / energy.effectiveTdeeKcal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val proteinRatio = (today.intakeProtein / energy.proteinTargetG.coerceAtLeast(1)).coerceIn(0f, 1f)
    val waterRatio = (today.waterMl / 1500f).coerceIn(0f, 1f)

    // Auto 4-step daily mission progress
    val doneDiet = today.intakeKcal > 0
    val doneWater = today.waterMl >= 1500
    val doneMove = today.dailySteps >= 5000L || today.workoutKcal >= 30
    val doneBudget = !isOver && today.intakeSodiumMg < 2000
    val doneCount = listOf(doneDiet, doneWater, doneMove, doneBudget).count { it }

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
            // 1. Live Workout Banner (only shows while active)
            item(key = "live_workout") {
                ActiveWorkoutPill(
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.ACTIVITY) },
                )
            }

            // 2. Monet Hero Card: First viewport shows BOTH "今天还能吃" AND "已吃 / 已消耗 / 步数"
            item(key = "hero") {
                Card(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNavigate(WatchRoute.PLAN)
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
                            HeroMiniStat(
                                label = "已吃",
                                value = "${today.intakeKcal}",
                                valueColor = MaterialTheme.colorScheme.onSurface,
                            )
                            HeroMiniStat(
                                label = "已消耗",
                                value = "${energy.burnedSoFarKcal}",
                                valueColor = MaterialTheme.colorScheme.secondary,
                            )
                            HeroMiniStat(
                                label = "步数",
                                value = "${today.dailySteps}",
                                valueColor = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }
            }

            // 3. Dead-Centered Expressive Quick Action Buttons (Immediately visible on viewport 1!)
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
                        text = "食堂记餐",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNavigate(WatchRoute.CANTEEN)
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

            // 4. Real-Time Burn & Deficit Ledger Card (Plain Chinese!)
            item(key = "burn_ledger") {
                val fullDayDeficit = energy.effectiveTdeeKcal - today.intakeKcal
                val estFatG = (fullDayDeficit / 7.7f).roundToInt()
                Card(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNavigate(WatchRoute.ACTIVITY)
                    },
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
                            text = "自然基础 ${energy.naturalBurnSoFarKcal} + 步数 ${energy.stepBurnKcal} + 运动 ${energy.workoutBurnKcal}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "全天预计消耗 ${energy.effectiveTdeeKcal} 大卡 · 减脂目标 ${energy.todayTargetKcal} 大卡",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = if (fullDayDeficit >= 0) {
                                "当前热量缺口 ${fullDayDeficit} 大卡（约合 ${estFatG}g 脂肪）"
                            } else {
                                "今日摄入已超全天消耗 ${abs(fullDayDeficit)} 大卡"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (fullDayDeficit >= 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            // 5. Beginner-Friendly "今天要做这4件事" Auto-Mission Card
            item(key = "mission4") {
                Card(
                    onClick = { onNavigate(WatchRoute.TUTORIAL) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("今日 4 步减脂任务", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Text("$doneCount / 4", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        MissionLine(done = doneDiet, text = "记下今天吃的饭 (${today.intakeKcal}大卡)")
                        MissionLine(done = doneWater, text = "喝够 6 杯水 (${today.waterMl}/1500ml)")
                        MissionLine(done = doneMove, text = "走够 5000 步或运动 (${today.dailySteps}步)")
                        MissionLine(done = doneBudget, text = "不超热量且少吃咸 (钠${today.intakeSodiumMg}mg)")
                        Spacer(Modifier.height(2.dp))
                        Text("不会用？点此看 3 步新手教程 →", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }

            // 6. Protein & Water Bars
            item(key = "bars") {
                Card(
                    onClick = { onNavigate(WatchRoute.CANTEEN) },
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

            // 7. Plain-Chinese Campus Advice Card
            item(key = "coach") {
                val (cardBg, accentFg) = when (advice.tone) {
                    "CORAL" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
                    "GOLD" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
                    "BLUE" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
                }
                TitleCard(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val route = WatchRoute.entries.firstOrNull { it.name == advice.ctaTarget } ?: WatchRoute.CANTEEN
                        onNavigate(route)
                    },
                    title = { Text("${advice.badge} · ${advice.headline}", style = MaterialTheme.typography.titleSmall, color = accentFg) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                ) {
                    Text(advice.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Text("点此 → ${advice.ctaLabel}", style = MaterialTheme.typography.labelMedium, color = accentFg, fontWeight = FontWeight.Bold)
                }
            }

            // 8. Practical Student Tools (Plain Chinese, zero jargon!)
            item(key = "nav_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("常用校园功能", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            item(key = "nav_canteen") {
                HomeNavPill(
                    title = "食堂热量大全 (${CanteenCatalog.items.size}种)",
                    subtitle = "早饭/荤素/面饭/零食 · 去油半份",
                    iconRes = R.drawable.ic_m3_restaurant,
                    iconTint = MaterialTheme.colorScheme.primary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.CANTEEN) },
                )
            }
            item(key = "nav_mealplan") {
                HomeNavPill(
                    title = "帮我配一顿饭",
                    subtitle = "早/午/晚食堂套餐 · 点一下就记",
                    iconRes = R.drawable.ic_m3_sparkle,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.MEAL_PLANNER) },
                )
            }
            item(key = "nav_quick_kcal") {
                HomeNavPill(
                    title = "手输大卡 / 千焦快记",
                    subtitle = "看包装直接输热量 · 2秒记完",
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
                    subtitle = "薯片奶茶折算操场圈数 · 瞬间劝退",
                    iconRes = R.drawable.ic_m3_fire,
                    iconTint = MaterialTheme.colorScheme.error,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.BURN_CALC) },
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
            item(key = "nav_barcode") {
                HomeNavPill(
                    title = "小卖部 69 码查零食",
                    subtitle = "${dbStats.second}款零食 · 千焦自动换大卡",
                    iconRes = R.drawable.ic_m3_barcode,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.BARCODE) },
                )
            }
            item(key = "nav_food") {
                HomeNavPill(
                    title = "能不能吃？查食物",
                    subtitle = "${dbStats.first}种食物 · 红绿灯查盐查热量",
                    iconRes = R.drawable.ic_m3_search,
                    iconTint = MaterialTheme.colorScheme.primary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.FOOD) },
                )
            }
            item(key = "nav_activity") {
                HomeNavPill(
                    title = "体育课 / 步数 / 心率",
                    subtitle = "今日 ${today.dailySteps} 步 · 零耗电补录运动",
                    iconRes = R.drawable.ic_m3_steps,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.ACTIVITY) },
                )
            }
            item(key = "nav_weight") {
                val latestW = weights.firstOrNull()?.weightKg ?: profile.currentWeightKg
                HomeNavPill(
                    title = "体重记录 & 勋章",
                    subtitle = "当前 ${"%.1f".format(Locale.US, latestW)} 公斤 · 目标 ${"%.1f".format(Locale.US, profile.targetWeightKg)}",
                    iconRes = R.drawable.ic_m3_scale,
                    iconTint = MaterialTheme.colorScheme.primary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.WEIGHT) },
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
            item(key = "nav_tut") {
                HomeNavPill(
                    title = "新手 3 步使用教程",
                    subtitle = "看不懂点这里 · 10秒看明白",
                    iconRes = R.drawable.ic_m3_book,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    spec = spec,
                    transform = SurfaceTransformation(spec),
                    onClick = { onNavigate(WatchRoute.TUTORIAL) },
                )
            }
        }
    }
}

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
private fun MissionLine(done: Boolean, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = if (done) "✓" else "○",
            style = MaterialTheme.typography.labelMedium,
            color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (done) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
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
