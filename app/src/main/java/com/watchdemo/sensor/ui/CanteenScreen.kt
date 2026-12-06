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
import androidx.wear.compose.material3.lazy.transformedHeight
import com.watchdemo.sensor.R
import com.watchdemo.sensor.data.CanteenCatalog
import com.watchdemo.sensor.data.CanteenOilMode
import com.watchdemo.sensor.data.FatLossCoach
import com.watchdemo.sensor.data.FatLossMath
import com.watchdemo.sensor.data.FitRepository
import com.watchdemo.sensor.data.MealSlot
import com.watchdemo.sensor.data.QuickMealPreset
import com.watchdemo.sensor.data.TrafficLight
import kotlin.math.abs

@Composable
fun CanteenScreen(
    repository: FitRepository,
    initialSlot: MealSlot,
    onOpenFoodSearch: () -> Unit,
    onOpenQuickKcal: () -> Unit,
    onOpenFavorites: () -> Unit,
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

    var activeSlot by remember { mutableStateOf(initialSlot) }
    LaunchedEffect(initialSlot) { activeSlot = initialSlot }

    var selectedCategory by remember {
        mutableStateOf(
            when (initialSlot) {
                MealSlot.BREAKFAST -> "居家早饭"
                MealSlot.SNACK -> "饮品零食"
                else -> "全部"
            }
        )
    }
    var oilModeIdx by remember { mutableIntStateOf(0) }
    var lastAddedMeal by remember { mutableStateOf<QuickMealPreset?>(null) }
    var lastAddedText by remember { mutableStateOf<String?>(null) }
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
                val placeLabel = if (activeSlot == MealSlot.BREAKFAST) "居家/食堂" else "食堂"
                WatchPageHeader(
                    title = "记${activeSlot.label} · $placeLabel",
                    transformation = SurfaceTransformation(spec),
                    onBack = onBack,
                    trailingIcon = R.drawable.ic_m3_add,
                    onTrailingClick = onOpenQuickKcal,
                )
            }

            // Live Meal-Slot + Daily Budget Strip
            item(key = "budget") {
                val remain = energy.todayRemainingKcal
                val over = remain < 0
                val slotEaten = today.kcalForSlot(activeSlot)
                val slotBudget = FatLossMath.mealSlotBudget(energy.todayTargetKcal, activeSlot)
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
                                text = "${activeSlot.label} ${slotEaten}/${slotBudget}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (over) "超${abs(remain)}卡" else "全天剩 ${remain}卡",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = "选餐次，点食堂菜 1 秒记入",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }

            // 4-Slot Meal Picker (早饭 / 午饭 / 晚饭 / 加餐)
            item(key = "slot_picker") {
                ButtonGroup(
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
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
                            modifier = Modifier
                                .weight(1f)
                                .animateWidth(src),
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

            // Last logged feedback banner WITH 1-tap "存为常吃" button!
            item(key = "toast") {
                AnimatedVisibility(visible = lastAddedText != null, enter = fadeIn(), exit = fadeOut()) {
                    Card(
                        onClick = {
                            lastAddedMeal?.let { meal ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                repository.toggleFavoritePreset(meal, activeSlot)
                                lastAddedText = "★ 已收藏到「我常吃」！"
                                lastAddedMeal = null
                            } ?: run { lastAddedText = null }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this@item, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = lastAddedText.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (lastAddedMeal != null) {
                                Text(
                                    text = "点此收藏为「我常吃」★",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            // Category Filter Matrix (Home Breakfast + 6 Canteen Windows + Favorites!)
            item(key = "cat_row1") {
                CanteenCategoryRow(
                    labels = listOf("全部", "居家早饭", "食堂早饭"),
                    selected = selectedCategory,
                    onSelect = { selectedCategory = it },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }
            item(key = "cat_row2") {
                CanteenCategoryRow(
                    labels = listOf("主食", "素菜", "荤菜"),
                    selected = selectedCategory,
                    onSelect = { selectedCategory = it },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }
            item(key = "cat_row3") {
                val s1 = remember { MutableInteractionSource() }
                val s2 = remember { MutableInteractionSource() }
                val s3 = remember { MutableInteractionSource() }
                val noodleSel = selectedCategory == "盖饭面"
                val drinkSel = selectedCategory == "饮品零食"
                ButtonGroup(
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    spacing = 4.dp,
                    contentPadding = PaddingValues(0.dp),
                    transformation = SurfaceTransformation(spec),
                ) {
                    CenteredPillButton(
                        text = "盖饭面",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedCategory = "盖饭面"
                        },
                        modifier = Modifier.weight(1f).animateWidth(s1),
                        height = 32.dp,
                        interactionSource = s1,
                        colors = if (noodleSel) {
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
                        textStyle = MaterialTheme.typography.labelSmall,
                    )
                    CenteredPillButton(
                        text = "饮品零食",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedCategory = "饮品零食"
                        },
                        modifier = Modifier.weight(1.1f).animateWidth(s2),
                        height = 32.dp,
                        interactionSource = s2,
                        colors = if (drinkSel) {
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
                        textStyle = MaterialTheme.typography.labelSmall,
                    )
                    CenteredPillButton(
                        text = "常吃★",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenFavorites()
                        },
                        modifier = Modifier.weight(0.9f).animateWidth(s3),
                        height = 32.dp,
                        interactionSource = s3,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                        textStyle = MaterialTheme.typography.labelSmall,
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
                        repository.addCanteenMeal(meal, oilMode, activeSlot)
                        lastAddedMeal = preview
                        lastAddedText = "✓ 已记入${activeSlot.label}：+${preview.kcal}卡"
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

            // Today's Logged Meals (shows MealSlot badge + 1-tap delete)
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
                        label = { Text("[${log.mealSlot.label}] ${log.name}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                                modifier = Modifier.weight(0.85f).animateWidth(s1),
                                height = 34.dp,
                                interactionSource = s1,
                                textStyle = MaterialTheme.typography.labelSmall,
                            )
                            CenteredPillButton(
                                text = "+250ml",
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    repository.addWater(250)
                                },
                                modifier = Modifier.weight(1.15f).animateWidth(s2),
                                height = 34.dp,
                                interactionSource = s2,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary,
                                ),
                                textStyle = MaterialTheme.typography.labelSmall,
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
                textStyle = MaterialTheme.typography.labelSmall,
            )
        }
    }
}
