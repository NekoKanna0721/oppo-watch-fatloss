package com.watchdemo.sensor.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.wear.compose.material3.lazy.transformedHeight
import com.watchdemo.sensor.R
import com.watchdemo.sensor.data.CanteenCatalog
import com.watchdemo.sensor.data.CanteenOilMode
import com.watchdemo.sensor.data.FatLossCoach
import com.watchdemo.sensor.data.FatLossMath
import com.watchdemo.sensor.data.FitRepository
import com.watchdemo.sensor.data.TrafficLight
import kotlin.math.abs

@Composable
fun CanteenScreen(
    repository: FitRepository,
    onOpenFoodSearch: () -> Unit,
    onOpenQuickKcal: () -> Unit,
    onBack: () -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val today by repository.todaySummary.collectAsState()
    val weights by repository.weights.collectAsState()
    val history14d by repository.history14d.collectAsState()
    val haptic = LocalHapticFeedback.current
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    val energy = remember(profile, today, weights, history14d) {
        FatLossMath.calculateAdaptiveEnergy(profile, today, weights, history14d)
    }

    var selectedCategory by remember { mutableStateOf("全部") }
    var oilModeIdx by remember { mutableIntStateOf(0) }
    var lastAddedHint by remember { mutableStateOf<String?>(null) }
    val oilMode = CanteenOilMode.entries[oilModeIdx]

    val filteredItems = remember(selectedCategory) {
        if (selectedCategory == "全部") {
            CanteenCatalog.items
        } else {
            CanteenCatalog.items.filter { it.category == selectedCategory }
        }
    }

    val waterRatio = (today.waterMl / 1500f).coerceIn(0f, 1f)
    val animWater by animateFloatAsState(
        targetValue = waterRatio,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "canteenWater",
    )

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 68.dp, start = 8.dp, end = 8.dp),
        edgeButton = {
            EdgeButton(
                onClick = onOpenFoodSearch,
                buttonSize = EdgeButtonSize.Small,
            ) {
                Text("搜1662食材", style = MaterialTheme.typography.labelMedium)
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
                    title = "食堂热量大全",
                    transformation = SurfaceTransformation(spec),
                    onBack = onBack,
                    trailingIcon = R.drawable.ic_m3_add,
                    onTrailingClick = onOpenQuickKcal,
                )
            }

            // Live Remaining Budget Strip
            item(key = "budget") {
                val remain = energy.todayRemainingKcal
                val over = remain < 0
                Card(
                    onClick = onOpenQuickKcal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(
                        containerColor = if (over) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "已吃 ${today.intakeKcal}卡",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = if (over) "超${abs(remain)}卡" else "还能吃 ${remain}卡",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = "点菜即记 · 70款常见食堂热量",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Last logged feedback banner
            item(key = "toast") {
                AnimatedVisibility(visible = lastAddedHint != null, enter = fadeIn(), exit = fadeOut()) {
                    Card(
                        onClick = { lastAddedHint = null },
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this@item, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Text(
                            text = lastAddedHint.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Zero-clipping 3+3+2 Category Filter Matrix (All 7 canteen windows + Quick Kcal!)
            item(key = "cat_row1") {
                CanteenCategoryRow(
                    labels = listOf("全部", "早饭", "主食"),
                    selected = selectedCategory,
                    onSelect = { selectedCategory = it },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }
            item(key = "cat_row2") {
                CanteenCategoryRow(
                    labels = listOf("素菜", "荤菜", "盖饭面"),
                    selected = selectedCategory,
                    onSelect = { selectedCategory = it },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }
            item(key = "cat_row3") {
                val s1 = remember { MutableInteractionSource() }
                val s2 = remember { MutableInteractionSource() }
                val drinkSelected = selectedCategory == "饮品零食"
                ButtonGroup(
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    spacing = 5.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    CenteredPillButton(
                        text = "饮品零食",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedCategory = "饮品零食"
                        },
                        modifier = Modifier
                            .weight(1f)
                            .animateWidth(s1),
                        height = 32.dp,
                        interactionSource = s1,
                        colors = if (drinkSelected) {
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
                    CenteredPillButton(
                        text = "手输大卡",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenQuickKcal()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .animateWidth(s2),
                        height = 32.dp,
                        interactionSource = s2,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ),
                        textStyle = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            // Canteen Oil-Rinse / Half-Portion Toggle
            item(key = "oil_mode_hdr") {
                Text(
                    text = "$selectedCategory (${filteredItems.size}款) · ${oilMode.shortLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item(key = "oil_mode") {
                WatchExpressiveToggleGroup(
                    options = listOf("正常", "去油", "半份"),
                    selectedIndex = oilModeIdx,
                    onSelect = { oilModeIdx = it },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }

            // 70-item Categorized Canteen Calorie List
            items(filteredItems, key = { "${it.category}_${it.title}" }) { meal ->
                val preview = FatLossCoach.applyCanteenModifier(meal, oilMode)
                val accentColor = when (meal.light) {
                    TrafficLight.GREEN -> MaterialTheme.colorScheme.primary
                    TrafficLight.YELLOW -> MaterialTheme.colorScheme.tertiary
                    TrafficLight.RED -> MaterialTheme.colorScheme.error
                }
                val lightBadge = when (meal.light) {
                    TrafficLight.GREEN -> "推荐"
                    TrafficLight.YELLOW -> "控量"
                    TrafficLight.RED -> "偏高"
                }
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        repository.addCanteenMeal(meal, oilMode)
                        lastAddedHint = "✓ 已记：${preview.title} +${preview.kcal}卡"
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_m3_add),
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    label = {
                        Text(preview.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    secondaryLabel = {
                        Text(
                            text = "${preview.kcal}卡 · $lightBadge · 蛋${preview.protein.toInt()}g · 钠${preview.sodiumMg}",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }

            // Today's Logged Meals (1-tap undo/delete)
            if (today.dietLogs.isNotEmpty()) {
                item(key = "logs_hdr") {
                    ListHeader(transformation = SurfaceTransformation(spec)) {
                        Text(
                            text = "今日已记 ${today.intakeKcal}卡 (点按删)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(today.dietLogs, key = { "log_${it.id}" }) { log ->
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            repository.deleteDietLog(log.id)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_m3_delete),
                                contentDescription = "删除",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(log.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        secondaryLabel = { Text("${log.kcal}大卡 · 钠${log.sodiumMg}mg", maxLines = 1) },
                    )
                }
            }

            // Water Quick Card
            item(key = "water") {
                Card(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        repository.addWater(250)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("今日饮水", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                            Text("${today.waterMl} ml", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                        Spacer(Modifier.height(5.dp))
                        LinearProgressIndicator(
                            progress = { animWater.coerceAtLeast(0.02f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            colors = ProgressIndicatorDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.secondary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                        )
                        Spacer(Modifier.height(7.dp))
                        val s1 = remember { MutableInteractionSource() }
                        val s2 = remember { MutableInteractionSource() }
                        ButtonGroup(
                            modifier = Modifier.fillMaxWidth(),
                            spacing = 5.dp,
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            CenteredPillButton(
                                text = "-1杯",
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    repository.addWater(-250)
                                },
                                modifier = Modifier
                                    .weight(0.85f)
                                    .animateWidth(s1),
                                height = 34.dp,
                                interactionSource = s1,
                                textStyle = MaterialTheme.typography.labelMedium,
                            )
                            CenteredPillButton(
                                text = "+250ml",
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    repository.addWater(250)
                                },
                                modifier = Modifier
                                    .weight(1.15f)
                                    .animateWidth(s2),
                                height = 34.dp,
                                interactionSource = s2,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary,
                                ),
                                textStyle = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CanteenCategoryRow(
    labels: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
) {
    val haptic = LocalHapticFeedback.current
    ButtonGroup(
        modifier = modifier.fillMaxWidth(),
        spacing = 4.dp,
        contentPadding = PaddingValues(0.dp),
        transformation = transformation,
    ) {
        labels.forEach { label ->
            val src = remember { MutableInteractionSource() }
            val isSel = label == selected
            CenteredPillButton(
                text = label,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(label)
                },
                modifier = Modifier
                    .weight(1f)
                    .animateWidth(src),
                height = 32.dp,
                interactionSource = src,
                colors = if (isSel) {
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
