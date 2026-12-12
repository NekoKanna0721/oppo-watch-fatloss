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
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import androidx.wear.compose.material3.lazy.transformedHeight
import com.watchdemo.sensor.R
import com.watchdemo.sensor.data.FatLossCoach
import com.watchdemo.sensor.data.FatLossMath
import com.watchdemo.sensor.data.FitRepository
import com.watchdemo.sensor.data.MealSlot
import kotlin.math.abs
import kotlin.math.roundToInt

private data class TrayOption(
    val shortLabel: String,
    val titlePart: String,
    val kcal: Int,
    val protein: Float,
    val fat: Float,
    val carbs: Float,
    val sodiumMg: Int,
)

private data class BlindEstimatePreset(
    val title: String,
    val subtitle: String,
    val kcal: Int,
    val protein: Float,
    val fat: Float,
    val carbs: Float,
    val sodiumMg: Int,
)

/**
 * "不知道导入什么？3 秒食堂万能拼盘 & 1 秒盲估快记":
 * Even if a canteen dish has an unrecognizable name, 3 taps builds an accurate meal estimate.
 */
@Composable
fun TrayBuilderScreen(
    repository: FitRepository,
    initialSlot: MealSlot,
    onOpenQuickKcal: () -> Unit,
    onBack: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    var activeSlot by remember { mutableStateOf(initialSlot) }
    LaunchedEffect(initialSlot) { activeSlot = initialSlot }

    val stapleOptions = remember {
        listOf(
            TrayOption("无主食", "无饭", 0, 0f, 0f, 0f, 0),
            TrayOption("半碗饭", "半碗饭", 116, 2.6f, 0.3f, 25.6f, 5),
            TrayOption("一碗饭", "一碗饭", 232, 5.2f, 0.6f, 51.2f, 10),
            TrayOption("大碗面", "大碗面饭", 350, 9.0f, 2.5f, 72.0f, 280),
        )
    }
    val oilOptions = remember {
        listOf(
            TrayOption("清淡", "清淡菜", 105, 4.0f, 5.5f, 9.0f, 380),
            TrayOption("家常", "普通炒菜", 210, 6.0f, 14.5f, 12.0f, 680),
            TrayOption("重油炸", "重油菜", 355, 7.0f, 28.0f, 18.0f, 980),
        )
    }
    val proteinOptions = remember {
        listOf(
            TrayOption("全素", "全素", 0, 0f, 0f, 0f, 0),
            TrayOption("蛋/少肉", "少肉/蛋", 115, 11.0f, 7.0f, 2.0f, 240),
            TrayOption("正常荤", "1勺荤菜", 215, 19.0f, 13.0f, 5.0f, 520),
            TrayOption("大肉排", "大份荤", 330, 26.0f, 21.0f, 9.0f, 740),
        )
    }
    val blindPresets = remember {
        listOf(
            BlindEstimatePreset("垫肚子小份 · 180卡", "水果/酸奶/1个包子/轻加餐", 180, 7f, 5f, 26f, 220),
            BlindEstimatePreset("清淡减脂一顿 · 380卡", "半碗饭+青菜+瘦肉或去皮鸡", 380, 26f, 11f, 44f, 680),
            BlindEstimatePreset("普通食堂一顿 · 550卡", "1碗饭+1荤1素常规油盐", 550, 24f, 21f, 66f, 1050),
            BlindEstimatePreset("重油外卖/大餐 · 820卡", "盖饭/炸鸡汉堡/麻辣香锅/聚餐", 820, 30f, 38f, 90f, 1650),
        )
    }

    var stapleIdx by remember { mutableIntStateOf(1) }  // default 半碗饭
    var oilIdx by remember { mutableIntStateOf(1) }     // default 家常
    var proteinIdx by remember { mutableIntStateOf(2) } // default 正常荤

    val sOpt = stapleOptions[stapleIdx]
    val oOpt = oilOptions[oilIdx]
    val pOpt = proteinOptions[proteinIdx]

    val totalKcal = (sOpt.kcal + oOpt.kcal + pOpt.kcal).coerceAtLeast(60)
    val totalPro = sOpt.protein + oOpt.protein + pOpt.protein
    val totalFat = sOpt.fat + oOpt.fat + pOpt.fat
    val totalCarb = sOpt.carbs + oOpt.carbs + pOpt.carbs
    val totalNa = sOpt.sodiumMg + oOpt.sodiumMg + pOpt.sodiumMg
    val summaryTitle = "拼盘(${sOpt.titlePart}+${oOpt.titlePart}+${pOpt.titlePart})"

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 68.dp, start = 8.dp, end = 8.dp),
        edgeButton = {
            EdgeButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    repository.addCustomTrayMeal(
                        title = summaryTitle,
                        kcal = totalKcal,
                        protein = totalPro,
                        fat = totalFat,
                        carbs = totalCarb,
                        sodiumMg = totalNa,
                        slot = activeSlot,
                    )
                    onBack()
                },
                buttonSize = EdgeButtonSize.Small,
            ) {
                Text("记入 ${totalKcal}卡", style = MaterialTheme.typography.labelMedium)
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
                    title = "3秒拼盘盲估",
                    transformation = SurfaceTransformation(spec),
                    onBack = onBack,
                    trailingIcon = R.drawable.ic_m3_add,
                    onTrailingClick = onOpenQuickKcal,
                )
            }

            // Live Estimated Tray Result Card
            item(key = "preview") {
                Card(
                    onClick = {},
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "不认菜名也能记 · 记入${activeSlot.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "$totalKcal 大卡",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "蛋白 ${totalPro.roundToInt()}g · 脂 ${totalFat.roundToInt()}g · 钠 ${totalNa}mg",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                        )
                    }
                }
            }

            // 4-Slot Picker
            item(key = "slots") {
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
                                activeSlot = slot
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

            // Step 1: Staple
            item(key = "s1_hdr") {
                Text("① 主食吃了多少？", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
            item(key = "s1_r1") {
                TrayOptionPairRow(
                    opts = stapleOptions.subList(0, 2),
                    selectedOffset = stapleIdx,
                    baseOffset = 0,
                    onSelect = { stapleIdx = it },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }
            item(key = "s1_r2") {
                TrayOptionPairRow(
                    opts = stapleOptions.subList(2, 4),
                    selectedOffset = stapleIdx,
                    baseOffset = 2,
                    onSelect = { stapleIdx = it },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }

            // Step 2: Oiliness
            item(key = "s2_hdr") {
                Text("② 菜看着油不油？", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
            item(key = "s2_sel") {
                WatchExpressiveToggleGroup(
                    options = oilOptions.map { it.shortLabel },
                    selectedIndex = oilIdx,
                    onSelect = { oilIdx = it },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }

            // Step 3: Protein / Meat
            item(key = "s3_hdr") {
                Text("③ 肉或蛋吃了多少？", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
            item(key = "s3_r1") {
                TrayOptionPairRow(
                    opts = proteinOptions.subList(0, 2),
                    selectedOffset = proteinIdx,
                    baseOffset = 0,
                    onSelect = { proteinIdx = it },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }
            item(key = "s3_r2") {
                TrayOptionPairRow(
                    opts = proteinOptions.subList(2, 4),
                    selectedOffset = proteinIdx,
                    baseOffset = 2,
                    onSelect = { proteinIdx = it },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }

            // Mode 2: 1-Tap Blind Meal Estimates
            item(key = "blind_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("懒得拼？点 1 下直接盲估", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(blindPresets, key = { it.title }) { p ->
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        repository.addCustomTrayMeal(
                            title = p.title.substringBefore(" ·"),
                            kcal = p.kcal,
                            protein = p.protein,
                            fat = p.fat,
                            carbs = p.carbs,
                            sodiumMg = p.sodiumMg,
                            slot = activeSlot,
                        )
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    icon = { Icon(painterResource(R.drawable.ic_m3_sparkle), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp)) },
                    label = { Text(p.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = { Text(p.subtitle, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }
    }
}

@Composable
private fun TrayOptionPairRow(
    opts: List<TrayOption>,
    selectedOffset: Int,
    baseOffset: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
) {
    val haptic = LocalHapticFeedback.current
    ButtonGroup(
        modifier = modifier.fillMaxWidth(),
        spacing = 5.dp,
        contentPadding = PaddingValues(0.dp),
        transformation = transformation,
    ) {
        opts.forEachIndexed { i, opt ->
            val idx = baseOffset + i
            val src = remember { MutableInteractionSource() }
            val sel = idx == selectedOffset
            CenteredPillButton(
                text = opt.shortLabel,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(idx)
                },
                modifier = Modifier.weight(1f).animateWidth(src),
                height = 33.dp,
                interactionSource = src,
                colors = if (sel) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    )
                },
                textStyle = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

/**
 * Dedicated Today's Food Diary & Cheat-Meal Recovery Screen (今日已吃明细 & 撤销急救):
 * No more scrolling past 200 dishes to delete an accidental tap!
 */
@Composable
fun TodayDiaryScreen(
    repository: FitRepository,
    onOpenCanteen: () -> Unit,
    onBack: () -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val today by repository.todaySummary.collectAsState()
    val weights by repository.weights.collectAsState()
    val history by repository.history14d.collectAsState()
    val haptic = LocalHapticFeedback.current
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    val energy = remember(profile, today, weights, history) {
        FatLossMath.calculateAdaptiveEnergy(profile, today, weights, history)
    }

    var favMode by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    val remain = energy.todayRemainingKcal

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 68.dp, start = 8.dp, end = 8.dp),
        edgeButton = {
            EdgeButton(
                onClick = onOpenCanteen,
                buttonSize = EdgeButtonSize.Small,
            ) {
                Text("继续记一餐", style = MaterialTheme.typography.labelMedium)
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") { WatchPageHeader(title = "今日已吃明细", transformation = SurfaceTransformation(spec), onBack = onBack) }

            // Summary + 3 Macros Card
            item(key = "macros") {
                Card(
                    onClick = {},
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("已吃 ${today.intakeKcal}卡", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                text = if (remain >= 0) "剩 ${remain}卡" else "超 ${abs(remain)}卡",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (remain >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MacroMiniCell("蛋白", "${today.intakeProtein.roundToInt()}/${energy.proteinTargetG}g", MaterialTheme.colorScheme.primary)
                            MacroMiniCell("碳水", "${today.intakeCarbs.roundToInt()}/${energy.carbsTargetG}g", MaterialTheme.colorScheme.secondary)
                            MacroMiniCell("脂肪", "${today.intakeFat.roundToInt()}/${energy.fatTargetG}g", MaterialTheme.colorScheme.tertiary)
                        }
                        Text(
                            text = "今日钠：${today.intakeSodiumMg} mg (建议 <2000)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (today.intakeSodiumMg >= 2000) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Cheat-Meal / Over-Budget 3-Day Recovery Plan
            if (remain < -50) {
                item(key = "cheat_recovery") {
                    val over = abs(remain)
                    val perDay3 = (over / 3f).roundToInt().coerceAtLeast(30)
                    val walkMin = FatLossCoach.kcalToWalkMinutes(over, profile.currentWeightKg)
                    TitleCard(
                        onClick = {},
                        title = { Text("吃撑急救 · 别焦虑！", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error) },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    ) {
                        Text(
                            text = "多吃 $over 卡远长不了 1 斤肉！接下来 3 天每天少吃 $perDay3 卡（少半碗饭），或快走 $walkMin 分钟即可完全抵消。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            item(key = "fb") {
                AnimatedVisibility(visible = feedback != null, enter = fadeIn(), exit = fadeOut()) {
                    Card(
                        onClick = { feedback = null },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this@item, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Text(
                            text = feedback.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (today.dietLogs.isEmpty()) {
                item(key = "empty") {
                    TitleCard(
                        onClick = onOpenCanteen,
                        title = { Text("今天还没记饮食", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Text("点底栏「继续记一餐」，挑居家早饭、食堂菜、肯德基或用 3 秒拼盘。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                // Mode toggle: Tap to Delete vs Tap to Star Favorite + 1-Tap Undo
                item(key = "mode_bar") {
                    val s1 = remember { MutableInteractionSource() }
                    val s2 = remember { MutableInteractionSource() }
                    ButtonGroup(
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        spacing = 5.dp,
                        contentPadding = PaddingValues(0.dp),
                        transformation = SurfaceTransformation(spec),
                    ) {
                        CenteredPillButton(
                            text = "撤销最新1条",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                repository.undoLastDietLog { name ->
                                    feedback = if (name != null) "已撤销：$name" else null
                                }
                            },
                            modifier = Modifier.weight(1f).animateWidth(s1),
                            height = 33.dp,
                            interactionSource = s1,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                            textStyle = MaterialTheme.typography.labelSmall,
                        )
                        CenteredPillButton(
                            text = if (favMode) "点菜=★收藏" else "点菜=删除",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                favMode = !favMode
                            },
                            modifier = Modifier.weight(1f).animateWidth(s2),
                            height = 33.dp,
                            interactionSource = s2,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (favMode) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = if (favMode) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                            ),
                            textStyle = MaterialTheme.typography.labelSmall,
                        )
                    }
                }

                items(today.dietLogs, key = { "diary_${it.id}" }) { log ->
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (favMode) {
                                repository.saveDietLogAsFavorite(log)
                                feedback = "★ 已存常吃：${log.name}"
                            } else {
                                repository.deleteDietLog(log.id)
                                feedback = "已删除：${log.name}"
                            }
                        },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        icon = {
                            Icon(
                                painter = painterResource(if (favMode) R.drawable.ic_m3_favorite else R.drawable.ic_m3_delete),
                                contentDescription = null,
                                tint = if (favMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text("[${log.mealSlot.label}] ${log.name}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        secondaryLabel = { Text("${log.kcal}卡 · 蛋${log.protein.roundToInt()}g · 钠${log.sodiumMg}", maxLines = 1) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MacroMiniCell(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
        Text(value, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}
