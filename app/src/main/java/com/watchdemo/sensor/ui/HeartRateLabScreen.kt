package com.watchdemo.sensor.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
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
import com.watchdemo.sensor.data.FatLossMath
import com.watchdemo.sensor.data.FitRepository
import com.watchdemo.sensor.service.HomeSensorHelper
import com.watchdemo.sensor.service.QuickHrPhase
import java.util.Locale

/**
 * Interactive Heart-Rate Calorie Impact Lab (心率燃脂实验室):
 * Visualizes exactly how heart rate (PPG or simulated) multiplies calorie burn per minute
 * via Keytel (2005), compares against sitting BMR, and lets users log HR-based burn in 1 tap.
 */
@Composable
fun HeartRateBurnLabScreen(
    repository: FitRepository,
    sensorHelper: HomeSensorHelper,
    onRequestPermissions: () -> Unit,
    onBack: () -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val quickHr by sensorHelper.quickHr.collectAsState()
    val restingHrs by repository.restingHrs.collectAsState()
    val haptic = LocalHapticFeedback.current
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    val zones = remember(profile) { FatLossMath.computeHeartRateZones(profile) }
    val sweetZone = zones.getOrNull(2)
    val defaultHr = sweetZone?.let { (it.lowHr + it.highHr) / 2 } ?: 135

    var hrBpm by remember { mutableIntStateOf(defaultHr) }
    var minutes by remember { mutableIntStateOf(30) }
    var loggedMsg by remember { mutableStateOf<String?>(null) }

    // Automatically feed real watch PPG measurement straight into the burn calculator!
    LaunchedEffect(quickHr.liveBpm) {
        val live = quickHr.liveBpm
        if (live != null && live in 45..200) {
            hrBpm = live
        }
    }

    val report = remember(hrBpm, minutes, profile) {
        FatLossMath.analyzeHeartRateBurn(hrBpm, minutes, profile)
    }
    val maxZoneRate = zones.maxOfOrNull { it.kcalPerMin }?.coerceAtLeast(1f) ?: 12f
    val isMeasuring = quickHr.phase == QuickHrPhase.WARMING_UP || quickHr.phase == QuickHrPhase.LOCKING

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 68.dp, start = 8.dp, end = 8.dp),
        edgeButton = {
            EdgeButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    repository.logHeartRateSimulatedWorkout(hrBpm, minutes, report.totalKcal)
                    loggedMsg = "✓ 已记入 +${report.totalKcal}大卡 (${hrBpm}心率·${minutes}分)"
                },
                buttonSize = EdgeButtonSize.Small,
            ) {
                Text("记入 ${report.totalKcal}卡", style = MaterialTheme.typography.labelMedium)
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") { WatchPageHeader(title = "心率耗卡分析", transformation = SurfaceTransformation(spec), onBack = onBack) }

            // Hero Impact Card: Exactly how much this HR burns vs sitting!
            item(key = "hero_hr") {
                Card(
                    onClick = {},
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "心率 $hrBpm · ${report.zoneLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${"%.1f".format(Locale.US, report.kcalPerMin)} 卡/分",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "是静坐的 ${"%.1f".format(Locale.US, report.multiplierVsRest)} 倍消耗",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${minutes}分钟燃 ${report.totalKcal}卡 (多耗+${report.extraVsRestKcal})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "约燃 ${report.fatGrams}g 脂肪 · 抵 ${"%.1f".format(Locale.US, report.riceBowls)} 碗饭",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            item(key = "logged_toast") {
                AnimatedVisibility(visible = loggedMsg != null, enter = fadeIn(), exit = fadeOut()) {
                    Card(
                        onClick = { loggedMsg = null },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this@item, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    ) {
                        Text(
                            text = loggedMsg.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // 1-Tap Real Watch PPG Heart-Rate Link
            item(key = "live_ppg") {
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
                        Icon(painterResource(R.drawable.ic_m3_favorite), contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    },
                    label = {
                        Text(
                            text = if (isMeasuring) "实测中 ${quickHr.liveBpm ?: "--"} (点停)" else "实测当前手表心率",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = if (isMeasuring) quickHr.message else "测出心率自动代入算耗卡",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    },
                )
            }

            // Interactive Heart-Rate Stepper (-10 / +10 bpm)
            item(key = "hr_adj") {
                val s1 = remember { MutableInteractionSource() }
                val s2 = remember { MutableInteractionSource() }
                Column(modifier = Modifier.fillMaxWidth().transformedHeight(this, spec), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("调心率看变化", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$hrBpm 次/分", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    ButtonGroup(
                        modifier = Modifier.fillMaxWidth(),
                        spacing = 6.dp,
                        contentPadding = PaddingValues(0.dp),
                        transformation = SurfaceTransformation(spec),
                    ) {
                        CenteredPillButton(
                            text = "-10 心率",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                hrBpm = (hrBpm - 10).coerceAtLeast(55)
                            },
                            modifier = Modifier.weight(1f).animateWidth(s1),
                            height = 34.dp,
                            interactionSource = s1,
                            textStyle = MaterialTheme.typography.labelMedium,
                        )
                        CenteredPillButton(
                            text = "+10 心率",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                hrBpm = (hrBpm + 10).coerceAtMost(195)
                            },
                            modifier = Modifier.weight(1f).animateWidth(s2),
                            height = 34.dp,
                            interactionSource = s2,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            textStyle = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            // Duration Stepper (-10 / +10 min)
            item(key = "min_adj") {
                val s1 = remember { MutableInteractionSource() }
                val s2 = remember { MutableInteractionSource() }
                Column(modifier = Modifier.fillMaxWidth().transformedHeight(this, spec), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("运动时长", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$minutes 分钟", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                    }
                    ButtonGroup(
                        modifier = Modifier.fillMaxWidth(),
                        spacing = 6.dp,
                        contentPadding = PaddingValues(0.dp),
                        transformation = SurfaceTransformation(spec),
                    ) {
                        CenteredPillButton(
                            text = "-10分",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                minutes = (minutes - 10).coerceAtLeast(5)
                            },
                            modifier = Modifier.weight(1f).animateWidth(s1),
                            height = 34.dp,
                            interactionSource = s1,
                            textStyle = MaterialTheme.typography.labelMedium,
                        )
                        CenteredPillButton(
                            text = "+10分",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                minutes = (minutes + 10).coerceAtMost(120)
                            },
                            modifier = Modifier.weight(1f).animateWidth(s2),
                            height = 34.dp,
                            interactionSource = s2,
                            textStyle = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            // 5 Heart Rate Zones Visual Breakdown
            item(key = "zones_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("我的 5 大心率耗卡区间 (点切换)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }

            items(zones, key = { it.name }) { z ->
                val mid = (z.lowHr + z.highHr) / 2
                val ratio = (z.kcalPerMin / maxZoneRate).coerceIn(0.08f, 1f)
                val accent = if (z.isSweetSpot) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                Card(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        hrBpm = mid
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
                            modifier = Modifier.fillMaxWidth().height(5.dp),
                            colors = ProgressIndicatorDefaults.colors(
                                indicatorColor = accent,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                        )
                        Text(
                            text = "${"%.1f".format(Locale.US, z.kcalPerMin)}卡/分 · 30分燃${z.kcalPer30Min}卡",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = z.tip,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Resting HR Explanation Card
            item(key = "rhr_note") {
                val rhr = restingHrs.firstOrNull()?.bpm
                TitleCard(
                    onClick = {},
                    title = { Text("静息心率有什么用？", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    val rhrLine = if (rhr != null) "你上次静息心率 $rhr 次/分。" else "可点上方实测一次静息心率。"
                    Text(
                        text = "$rhrLine 坚持有氧减脂几周后，静息心率会慢慢变低，说明心肺变强；运动时把心率拉到「燃脂黄金区」，每分钟耗卡比上课静坐高 6~8 倍！",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
