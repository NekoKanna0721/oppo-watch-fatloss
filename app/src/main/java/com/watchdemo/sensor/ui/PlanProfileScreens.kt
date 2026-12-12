package com.watchdemo.sensor.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.ButtonGroup
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.EdgeButtonSize
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import androidx.wear.compose.material3.lazy.transformedHeight
import com.watchdemo.sensor.BuildConfig
import com.watchdemo.sensor.R
import com.watchdemo.sensor.data.ActivityLevel
import com.watchdemo.sensor.data.FatLossGuideContent
import com.watchdemo.sensor.data.FatLossMath
import com.watchdemo.sensor.data.FitRepository
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun PlanScreen(
    repository: FitRepository,
    onOpenProfile: () -> Unit,
    onBack: () -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val today by repository.todaySummary.collectAsState()
    val weights by repository.weights.collectAsState()
    val history14d by repository.history14d.collectAsState()
    val checklist by repository.checklist.collectAsState()

    val plan = remember(profile) { FatLossMath.calculatePlan(profile) }
    val energy = remember(profile, today, weights, history14d) {
        FatLossMath.calculateAdaptiveEnergy(profile, today, weights, history14d)
    }

    var expandedChapter by remember { mutableIntStateOf(1) }
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 68.dp, start = 8.dp, end = 8.dp),
        edgeButton = {
            EdgeButton(
                onClick = onOpenProfile,
                buttonSize = EdgeButtonSize.Small,
            ) {
                Text("修改身体设置", style = MaterialTheme.typography.labelMedium)
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") {
                WatchPageHeader(
                    title = "消耗与指南",
                    transformation = SurfaceTransformation(spec),
                    onBack = onBack,
                    trailingIcon = R.drawable.ic_m3_tune,
                    onTrailingClick = onOpenProfile,
                )
            }

            // 100% Plain-Chinese Daily Burn Explanation Card (Zero English jargon!)
            item(key = "adaptive") {
                TitleCard(
                    onClick = onOpenProfile,
                    title = { Text("每天总消耗约 ${energy.effectiveTdeeKcal} 大卡", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Text("为了稳稳瘦，建议今天吃 ${energy.todayTargetKcal} 大卡", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(3.dp))
                    Text("其中：日常静坐 ${energy.sedentaryBaseKcal} + 走动运动 ${energy.measuredActivityKcal}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(3.dp))
                    Text("每天建议：蛋白 ${energy.proteinTargetG}g · 脂肪 ${energy.fatTargetG}g · 主食 ${energy.carbsTargetG}g", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(3.dp))
                    val weeklyLoss = (profile.dailyDeficitKcal * 7f / 7700f)
                    Text("当前体型：${plan.bmiLabel} · 预计每周瘦 ${"%.2f".format(Locale.US, weeklyLoss)} 公斤", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
            }

            item(key = "chk_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("今日减脂习惯打卡", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item(key = "chk_1") {
                SwitchButton(
                    checked = checklist.weighed,
                    onCheckedChange = { v -> repository.toggleChecklist { it.copy(weighed = v) } },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    label = { Text("食堂少油 / 涮油") },
                )
            }
            item(key = "chk_2") {
                SwitchButton(
                    checked = checklist.underCalorie,
                    onCheckedChange = { v -> repository.toggleChecklist { it.copy(underCalorie = v) } },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    label = { Text("没吃超今日热量") },
                )
            }
            item(key = "chk_3") {
                SwitchButton(
                    checked = checklist.underSodium,
                    onCheckedChange = { v -> repository.toggleChecklist { it.copy(underSodium = v) } },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    label = { Text("清淡少盐防浮肿") },
                )
            }
            item(key = "chk_4") {
                SwitchButton(
                    checked = checklist.workedOut,
                    onCheckedChange = { v -> repository.toggleChecklist { it.copy(workedOut = v) } },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    label = { Text("完成走动 / 运动") },
                )
            }

            item(key = "guide_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("校园减脂干货 (点开看)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(FatLossGuideContent.chapters, key = { "ch_${it.id}" }) { ch ->
                val isOpen = expandedChapter == ch.id
                TitleCard(
                    onClick = { expandedChapter = if (isOpen) -1 else ch.id },
                    title = { Text(ch.title, style = MaterialTheme.typography.titleSmall) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec())
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                ) {
                    Text(ch.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    if (isOpen) {
                        Spacer(Modifier.height(4.dp))
                        ch.bullets.forEach { b ->
                            Text("• $b", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(3.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    repository: FitRepository,
    onBack: () -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()
    var exportStatus by remember { mutableStateOf<String?>(null) }

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 32.dp, start = 8.dp, end = 8.dp),
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") { WatchPageHeader(title = "个人参数", transformation = SurfaceTransformation(spec), onBack = onBack) }

            item(key = "gender") {
                WatchExpressiveToggleGroup(
                    options = listOf("男生", "女生"),
                    selectedIndex = if (profile.isMale) 0 else 1,
                    onSelect = { idx -> repository.updateProfile(profile.copy(isMale = idx == 0)) },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }

            item(key = "age") {
                WearStepperRow(
                    title = "年龄 · ${profile.age} 岁",
                    onMinus = { repository.updateProfile(profile.copy(age = (profile.age - 1).coerceAtLeast(13))) },
                    onPlus = { repository.updateProfile(profile.copy(age = (profile.age + 1).coerceAtMost(85))) },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }
            item(key = "height") {
                WearStepperRow(
                    title = "身高 · ${profile.heightCm} cm",
                    onMinus = { repository.updateProfile(profile.copy(heightCm = (profile.heightCm - 1).coerceAtLeast(130))) },
                    onPlus = { repository.updateProfile(profile.copy(heightCm = (profile.heightCm + 1).coerceAtMost(215))) },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }
            item(key = "target") {
                WearStepperRow(
                    title = "目标体重 · ${"%.1f".format(Locale.US, profile.targetWeightKg)} 公斤",
                    onMinus = {
                        val next = ((profile.targetWeightKg - 0.5f) * 10f).roundToInt() / 10f
                        repository.updateProfile(profile.copy(targetWeightKg = next.coerceAtLeast(35f)))
                    },
                    onPlus = {
                        val next = ((profile.targetWeightKg + 0.5f) * 10f).roundToInt() / 10f
                        repository.updateProfile(profile.copy(targetWeightKg = next.coerceAtMost(160f)))
                    },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }
            item(key = "deficit") {
                WearStepperRow(
                    title = "每天少吃 · ${profile.dailyDeficitKcal} 大卡",
                    onMinus = { repository.updateProfile(profile.copy(dailyDeficitKcal = (profile.dailyDeficitKcal - 50).coerceAtLeast(200))) },
                    onPlus = { repository.updateProfile(profile.copy(dailyDeficitKcal = (profile.dailyDeficitKcal + 50).coerceAtMost(650))) },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }
            item(key = "sodium") {
                WearStepperRow(
                    title = "高盐红线 · ${profile.highSodiumThresholdMg} mg",
                    onMinus = { repository.updateProfile(profile.copy(highSodiumThresholdMg = (profile.highSodiumThresholdMg - 50).coerceAtLeast(300))) },
                    onPlus = { repository.updateProfile(profile.copy(highSodiumThresholdMg = (profile.highSodiumThresholdMg + 50).coerceAtMost(1000))) },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }
            item(key = "act_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("平时在学校活动量", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item(key = "act_sel") {
                val levels = ActivityLevel.entries
                val idx = levels.indexOf(profile.activityLevel).coerceIn(0, levels.lastIndex)
                val shortLabels = listOf("久坐", "走动", "常跑", "特长")
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    spacing = 3.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    shortLabels.forEachIndexed { i, lbl ->
                        val src = remember { MutableInteractionSource() }
                        val sel = i == idx
                        CenteredPillButton(
                            text = lbl,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                repository.updateProfile(profile.copy(activityLevel = levels[i]))
                            },
                            modifier = Modifier.weight(1f).animateWidth(src),
                            height = 32.dp,
                            interactionSource = src,
                            colors = if (sel) {
                                androidx.wear.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                androidx.wear.compose.material3.ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            textStyle = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
            item(key = "export_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("全量备份与恢复", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item(key = "export_btn") {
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
                        height = 35.dp,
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
                        height = 35.dp,
                        interactionSource = b2,
                        colors = androidx.wear.compose.material3.ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                        textStyle = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            if (exportStatus != null) {
                item(key = "export_msg") {
                    Text(
                        text = exportStatus.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item(key = "about_oss") {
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
private fun WearStepperRow(
    title: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
) {
    val haptic = LocalHapticFeedback.current
    val mSrc = remember { MutableInteractionSource() }
    val pSrc = remember { MutableInteractionSource() }
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        ButtonGroup(
            modifier = Modifier.fillMaxWidth(),
            spacing = 6.dp,
            contentPadding = PaddingValues(0.dp),
            transformation = transformation,
        ) {
            CenteredPillButton(
                text = "−",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onMinus()
                },
                modifier = Modifier.weight(1f).animateWidth(mSrc),
                height = 36.dp,
                interactionSource = mSrc,
                textStyle = MaterialTheme.typography.titleLarge,
            )
            CenteredPillButton(
                text = "+",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPlus()
                },
                modifier = Modifier.weight(1f).animateWidth(pSrc),
                height = 36.dp,
                interactionSource = pSrc,
                textStyle = MaterialTheme.typography.titleLarge,
            )
        }
    }
}
