package com.watchdemo.sensor.ui

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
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
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import androidx.wear.compose.material3.lazy.transformedHeight
import com.watchdemo.sensor.R
import com.watchdemo.sensor.data.FatLossCoach
import com.watchdemo.sensor.data.FatLossMath
import com.watchdemo.sensor.data.FitRepository
import com.watchdemo.sensor.service.HomeSensorHelper
import com.watchdemo.sensor.service.QuickHrPhase
import com.watchdemo.sensor.service.WearStatus
import com.watchdemo.sensor.service.WorkoutSensorService
import com.watchdemo.sensor.service.WorkoutStateHolder
import kotlin.math.roundToInt

@Composable
fun ActivityScreen(
    repository: FitRepository,
    sensorHelper: HomeSensorHelper,
    hasPermissions: () -> Boolean,
    onRequestPermissions: () -> Unit,
    onOpenHrLab: () -> Unit,
    onBack: () -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val today by repository.todaySummary.collectAsState()
    val recentWorkouts by repository.recentWorkouts.collectAsState()
    val live by WorkoutStateHolder.state.collectAsState()
    val quickHr by sensorHelper.quickHr.collectAsState()
    val restingHrs by repository.restingHrs.collectAsState()

    val plan = remember(profile) { FatLossMath.calculatePlan(profile) }
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()
    var presetIdx by remember { mutableIntStateOf(0) }
    val hrPreset = FatLossCoach.workoutPresets[presetIdx]

    if (live.isRunning) {
        val progress = (live.activeKcal / live.targetKcal.coerceAtLeast(30).toFloat()).coerceIn(0f, 1f)
        val animProg by animateFloatAsState(
            targetValue = progress,
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            label = "liveWork",
        )
        val hrValid = live.currentHrBpm != null && live.currentHrBpm!! >= 45f
        val zone = FatLossMath.hrZoneLabel(live.currentHrBpm, profile)
        val ringColor = when {
            live.wearStatus == WearStatus.OFF_BODY -> MaterialTheme.colorScheme.tertiary
            zone == "燃脂黄金区" -> MaterialTheme.colorScheme.primary
            zone == "高强度无氧" -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.secondary
        }

        ScreenScaffold(
            scrollState = listState,
            contentPadding = PaddingValues(top = 30.dp, bottom = 68.dp, start = 8.dp, end = 8.dp),
            edgeButton = {
                EdgeButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        WorkoutSensorService.stopWorkout(ctx, save = true)
                    },
                    buttonSize = EdgeButtonSize.Small,
                ) {
                    Text("保存结束", style = MaterialTheme.typography.labelLarge)
                }
            },
        ) { contentPadding ->
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                item(key = "hdr") { WatchPageHeader(title = live.goalName, transformation = SurfaceTransformation(spec), onBack = onBack) }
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
                                    progress = { animProg.coerceAtLeast(0.04f) },
                                    modifier = Modifier.fillMaxSize(),
                                    strokeWidth = 8.dp,
                                    colors = ProgressIndicatorDefaults.colors(
                                        indicatorColor = ringColor,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ),
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (hrValid) "${live.currentHrBpm!!.roundToInt()}" else "--",
                                        style = MaterialTheme.typography.displayMedium,
                                        color = ringColor,
                                    )
                                    Text(
                                        text = if (hrValid) zone else "测心率中",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    val mm = live.elapsedSec / 60
                                    val ss = live.elapsedSec % 60
                                    Text(
                                        text = "%02d:%02d · ${live.activeKcal.roundToInt()}卡".format(mm, ss),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(live.coachCue, style = MaterialTheme.typography.titleSmall, color = ringColor)
                            val rateText = if (live.currentKcalPerMin > 0.2f) "${"%.1f".format(java.util.Locale.US, live.currentKcalPerMin)}卡/分 · " else ""
                            Text("$rateText${FatLossCoach.burnEquivalentText(live.activeKcal)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (live.hrHistory.size >= 2 || live.zoneSeconds.sum() > 0) {
                    item(key = "live_curve") {
                        val fatMin = live.zoneSeconds.getOrElse(2) { 0 } / 60
                        val fatSec = live.zoneSeconds.getOrElse(2) { 0 } % 60
                        Card(
                            onClick = {},
                            modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                            transformation = SurfaceTransformation(spec),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("心率曲线", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    Text("燃脂区 %02d:%02d".format(fatMin, fatSec), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                                if (live.hrHistory.size >= 2) {
                                    LiveHeartRateSparkline(bpmPoints = live.hrHistory, maxHr = plan.maxHr)
                                }
                                if (live.zoneSeconds.sum() > 0) {
                                    HrZoneTimeBar(zoneSeconds = live.zoneSeconds)
                                    Text(
                                        text = "均${live.avgHrBpm} · 峰值${live.maxHrBpm} · 步数${live.sessionSteps}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
                item(key = "autopause") {
                    SwitchButton(
                        checked = live.autoPauseHrOnOffBody,
                        onCheckedChange = { WorkoutSensorService.setAutoPause(ctx, it) },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        label = { Text("摘表自动停测", maxLines = 1) },
                        secondaryLabel = { Text("省电不亮绿灯", maxLines = 1) },
                    )
                }
                item(key = "discard") {
                    CenteredPillButton(
                        text = "放弃本次记录",
                        onClick = { WorkoutSensorService.stopWorkout(ctx, save = false) },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                    )
                }
            }
        }
        return
    }

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 32.dp, start = 8.dp, end = 8.dp),
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") { WatchPageHeader(title = "运动与步数", transformation = SurfaceTransformation(spec), onBack = onBack) }

            // Prominent Heart-Rate Calorie Impact Banner
            item(key = "hr_lab_entry") {
                val sweetMid = (plan.fatBurnLowHr + plan.fatBurnHighHr) / 2
                val sweetRate = FatLossMath.analyzeHeartRateBurn(sweetMid, 30, profile).kcalPerMin
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenHrLab()
                    },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        secondaryContentColor = MaterialTheme.colorScheme.primary,
                    ),
                    icon = {
                        Icon(painterResource(R.drawable.ic_m3_favorite), contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    },
                    label = { Text("心率怎么影响耗卡？", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                    secondaryLabel = {
                        Text(
                            text = "燃脂${plan.fatBurnLowHr}~${plan.fatBurnHighHr} ≈ ${"%.1f".format(java.util.Locale.US, sweetRate)}卡/分",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    },
                )
            }

            item(key = "quick_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("省电快速补录 (推荐)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            items(FatLossCoach.quickActivities, key = { it.id }) { act ->
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        repository.logQuickActivity(act)
                    },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    icon = {
                        Icon(painterResource(R.drawable.ic_m3_fire), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    },
                    label = { Text(act.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = { Text("+${act.kcal}大卡 · ${act.hint}", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }

            item(key = "step_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("今日步数 · ${today.dailySteps} 步", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                }
            }
            item(key = "step_sync") {
                val s1 = remember { MutableInteractionSource() }
                val s2 = remember { MutableInteractionSource() }
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    spacing = 6.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    CenteredPillButton(
                        text = "-1000步",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            repository.adjustDailyStepsManual(-1000L)
                        },
                        modifier = Modifier.weight(1f).animateWidth(s1),
                        interactionSource = s1,
                        textStyle = MaterialTheme.typography.labelMedium,
                    )
                    CenteredPillButton(
                        text = "+1000步",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            repository.adjustDailyStepsManual(1000L)
                        },
                        modifier = Modifier.weight(1f).animateWidth(s2),
                        interactionSource = s2,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                        textStyle = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            item(key = "rhr_card") {
                val isMeasuring = quickHr.phase == QuickHrPhase.WARMING_UP || quickHr.phase == QuickHrPhase.LOCKING
                val latestRhr = restingHrs.firstOrNull()?.bpm
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        when {
                            isMeasuring -> sensorHelper.cancelQuickHrCheck()
                            quickHr.phase == QuickHrPhase.NO_PERMISSION -> onRequestPermissions()
                            else -> sensorHelper.startQuickHrCheck()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isMeasuring) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    icon = {
                        Icon(painterResource(R.drawable.ic_m3_monitor_heart), contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    },
                    label = {
                        Text(
                            text = when {
                                isMeasuring -> quickHr.liveBpm?.let { "锁定中 $it (点停)" } ?: "测心率 ${quickHr.elapsedSec}秒"
                                latestRhr != null -> "测静息心率 (上次$latestRhr)"
                                else -> "一键测静息心率"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = if (isMeasuring) quickHr.message else "测完立刻关闭，平时不耗电",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }

            item(key = "hr_work_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("实时心率跟练 (燃脂${plan.fatBurnLowHr}~${plan.fatBurnHighHr})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
            item(key = "hr_preset") {
                WatchExpressiveToggleGroup(
                    options = listOf("快走", "慢跑", "体育课"),
                    selectedIndex = presetIdx.coerceAtMost(2),
                    onSelect = { presetIdx = it },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }
            item(key = "hr_start") {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (!hasPermissions()) {
                            onRequestPermissions()
                        } else {
                            WorkoutSensorService.startWorkout(
                                context = ctx,
                                autoPauseOnOffBody = live.autoPauseHrOnOffBody,
                                goalName = hrPreset.name,
                                targetKcal = hrPreset.targetKcal,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    icon = { Icon(painterResource(R.drawable.ic_m3_play), contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text("开始 ${hrPreset.name}", maxLines = 1) },
                    secondaryLabel = { Text("目标 ${hrPreset.targetKcal}大卡 · 摘表自动停", maxLines = 1) },
                )
            }

            if (recentWorkouts.isNotEmpty()) {
                item(key = "rec_hdr") {
                    ListHeader(transformation = SurfaceTransformation(spec)) {
                        Text("近期运动记录", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(recentWorkouts.take(5), key = { "w_${it.id}" }) { w ->
                    TitleCard(
                        onClick = {},
                        title = { Text("${w.dateKey} · 消耗 ${w.activeKcal} 大卡", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                    ) {
                        val hrPart = if (w.avgHr > 0) "均心率 ${w.avgHr}" else "手动补录"
                        Text("${w.durationSec / 60}分钟 · $hrPart · ${w.steps}步", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (w.zoneSummary.isNotBlank()) {
                            Text("区间分布：${w.zoneSummary}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
