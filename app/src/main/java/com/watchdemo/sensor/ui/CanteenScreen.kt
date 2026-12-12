package com.watchdemo.sensor.ui

import androidx.activity.compose.BackHandler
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

/**
 * Redesigned 2-Level Zero-Friction Food Logger:
 * Level 1: Smart time-ordered Scene Picker (11 scenes: Home, Canteen, KFC/McDonald's, Milk Tea, Hotpot...)
 *          + 3-Sec Canteen Tray Builder + Recent/Favorites + Today Diary.
 * Level 2: Focused Dish List with optional Brand Filter + Normal/Oil-Rinse/Half toggle + 1-Tap Undo!
 */
@Composable
fun CanteenScreen(
    repository: FitRepository,
    initialSlot: MealSlot,
    initialSceneId: String? = null,
    onOpenTrayBuilder: (MealSlot) -> Unit,
    onOpenTodayDiary: () -> Unit,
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
    val spec = rememberWatchTransformSpec()

    val energy = remember(profile, today, weights, history14d) {
        FatLossMath.calculateAdaptiveEnergy(profile, today, weights, history14d)
    }

    var activeSlot by remember { mutableStateOf(initialSlot) }
    LaunchedEffect(initialSlot) { activeSlot = initialSlot }

    var activeSceneId by remember { mutableStateOf(initialSceneId) }
    LaunchedEffect(initialSceneId) { if (initialSceneId != null) activeSceneId = initialSceneId }

    var brandFilter by remember { mutableStateOf("全部") }
    var oilModeIdx by remember { mutableIntStateOf(0) }
    var onlyWithinBudget by remember { mutableStateOf(false) }
    var lastAddedMeal by remember { mutableStateOf<QuickMealPreset?>(null) }
    var lastAddedBanner by remember { mutableStateOf<String?>(null) }
    val oilMode = CanteenOilMode.entries[oilModeIdx.coerceIn(0, CanteenOilMode.entries.lastIndex)]

    // Swipe-back from Level 2 returns to Level 1 ONLY if entered via Level 1;
    // when opened directly into a scene from FoodLogDeck, back goes straight back to FoodLogDeck!
    BackHandler(enabled = activeSceneId != null && initialSceneId == null) {
        activeSceneId = null
        brandFilter = "全部"
        oilModeIdx = 0
        lastAddedBanner = null
        lastAddedMeal = null
    }

    val currentScene = remember(activeSceneId) {
        CanteenCatalog.scenes.firstOrNull { it.id == activeSceneId }
    }

    if (currentScene == null) {
        // ==================== LEVEL 1: SCENE PICKER ====================
        val listState = rememberTransformingLazyColumnState()
        val orderedScenes = remember(activeSlot) { CanteenCatalog.orderedScenesForSlot(activeSlot) }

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
                        title = "记${activeSlot.label} · 选场景",
                        transformation = SurfaceTransformation(spec),
                        onBack = onBack,
                        trailingIcon = R.drawable.ic_m3_add,
                        onTrailingClick = onOpenQuickKcal,
                    )
                }

                // Live Budget Strip
                item(key = "budget") {
                    val remain = energy.todayRemainingKcal
                    val over = remain < 0
                    val slotEaten = today.kcalForSlot(activeSlot)
                    val slotBudget = FatLossMath.mealSlotBudget(energy.todayTargetKcal, activeSlot)
                    Card(
                        onClick = onOpenTodayDiary,
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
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
                                text = "点此查明细 · 下方按场景选菜",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // 4-Slot Meal Picker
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

                // Hero Shortcut: "不知道导入什么？3秒拼盘"
                item(key = "tray_hero") {
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenTrayBuilder(activeSlot)
                        },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            secondaryContentColor = MaterialTheme.colorScheme.primary,
                        ),
                        icon = {
                            Icon(painterResource(R.drawable.ic_m3_sparkle), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        },
                        label = { Text("不知道导啥？3秒拼盘", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                        secondaryLabel = { Text("不认菜名点3下 · 1秒盲估", style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                    )
                }

                // Quick Row: Recent/Favorites + Today Diary
                item(key = "quick_links") {
                    val s1 = remember { MutableInteractionSource() }
                    val s2 = remember { MutableInteractionSource() }
                    ButtonGroup(
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        spacing = 5.dp,
                        contentPadding = PaddingValues(0.dp),
                        transformation = SurfaceTransformation(spec),
                    ) {
                        CenteredPillButton(
                            text = "最近/常吃",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenFavorites()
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
                            text = "已吃(${today.dietLogs.size})",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenTodayDiary()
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

                item(key = "scene_hdr") {
                    ListHeader(transformation = SurfaceTransformation(spec)) {
                        Text("按你在哪吃选 (${CanteenCatalog.items.size}款)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // 11 Smart-Ordered Eating Scenes
                items(orderedScenes, key = { it.id }) { scene ->
                    val count = remember(scene.id) { CanteenCatalog.itemsForScene(scene.id).size }
                    val iconTint = when (scene.id) {
                        "快餐连锁", "火锅烤肉" -> MaterialTheme.colorScheme.error
                        "奶茶咖啡", "水果零食" -> MaterialTheme.colorScheme.tertiary
                        "居家早饭", "食堂素菜" -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.primary
                    }
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            activeSceneId = scene.id
                            brandFilter = "全部"
                            oilModeIdx = 0
                            lastAddedBanner = null
                            lastAddedMeal = null
                        },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        icon = {
                            Icon(painterResource(R.drawable.ic_m3_restaurant), contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
                        },
                        label = { Text("${scene.title} ($count)", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        secondaryLabel = { Text(scene.subtitle, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        }
    } else {
        // ==================== LEVEL 2: FOCUSED DISH LIST ====================
        val listState = rememberTransformingLazyColumnState()
        val remainKcal = energy.todayRemainingKcal
        val rawDishes = remember(currentScene.id, brandFilter) {
            CanteenCatalog.itemsForScene(currentScene.id, brandFilter)
        }
        val dishes = remember(rawDishes, oilMode, onlyWithinBudget, remainKcal) {
            if (!onlyWithinBudget) {
                rawDishes
            } else {
                val cap = remainKcal.coerceAtLeast(100)
                rawDishes.filter { FatLossCoach.applyCanteenModifier(it, oilMode).kcal <= cap }
            }
        }
        val showOilRinse = currentScene.id in setOf("食堂荤菜", "食堂素菜", "盖饭面粉", "主食粗粮")

        ScreenScaffold(
            scrollState = listState,
            contentPadding = PaddingValues(top = 30.dp, bottom = 36.dp, start = 8.dp, end = 8.dp),
        ) { contentPadding ->
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                item(key = "l2_hdr") {
                    WatchPageHeader(
                        title = currentScene.title,
                        transformation = SurfaceTransformation(spec),
                        onBack = {
                            if (initialSceneId != null) {
                                onBack()
                            } else {
                                activeSceneId = null
                                brandFilter = "全部"
                                oilModeIdx = 0
                                lastAddedBanner = null
                                lastAddedMeal = null
                            }
                        },
                        trailingIcon = R.drawable.ic_m3_add,
                        onTrailingClick = onOpenQuickKcal,
                    )
                }

                // Instant Feedback + 1-Tap Undo + 1-Tap Star Favorite!
                item(key = "l2_toast") {
                    AnimatedVisibility(visible = lastAddedBanner != null, enter = fadeIn(), exit = fadeOut()) {
                        Card(
                            onClick = {},
                            modifier = Modifier.fillMaxWidth().transformedHeight(this@item, spec),
                            transformation = SurfaceTransformation(spec),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = lastAddedBanner.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                val uSrc = remember { MutableInteractionSource() }
                                val fSrc = remember { MutableInteractionSource() }
                                ButtonGroup(
                                    modifier = Modifier.fillMaxWidth(),
                                    spacing = 4.dp,
                                    contentPadding = PaddingValues(0.dp),
                                ) {
                                    CenteredPillButton(
                                        text = "撤销误点",
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            repository.undoLastDietLog {
                                                lastAddedBanner = "已撤销刚才那条记录"
                                                lastAddedMeal = null
                                            }
                                        },
                                        modifier = Modifier.weight(1f).animateWidth(uSrc),
                                        height = 28.dp,
                                        interactionSource = uSrc,
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                        ),
                                        textStyle = MaterialTheme.typography.labelSmall,
                                    )
                                    CenteredPillButton(
                                        text = "★存常吃",
                                        onClick = {
                                            lastAddedMeal?.let { m ->
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                repository.toggleFavoritePreset(m, activeSlot)
                                                lastAddedBanner = "★ 已收藏：${m.title}"
                                                lastAddedMeal = null
                                            }
                                        },
                                        modifier = Modifier.weight(1f).animateWidth(fSrc),
                                        height = 28.dp,
                                        interactionSource = fSrc,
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
                }

                // Single-Row Brand Quick-Filter Pills (saves vertical space so dishes show on Viewport 1!)
                if (currentScene.brands.isNotEmpty()) {
                    item(key = "brand_r1") {
                        BrandPillRow(
                            labels = currentScene.brands,
                            selected = brandFilter,
                            onSelect = { brandFilter = it },
                            modifier = Modifier.transformedHeight(this, spec),
                            transformation = SurfaceTransformation(spec),
                        )
                    }
                }

                // Portion / Oil-Rinse Toggle (supports 0.5x / 1x / 1.5x + Oil-Rinse!)
                item(key = "l2_mode") {
                    if (showOilRinse) {
                        val modeLabels = listOf("正常", "去油", "半份", "1.5份")
                        ButtonGroup(
                            modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                            spacing = 3.dp,
                            contentPadding = PaddingValues(0.dp),
                            transformation = SurfaceTransformation(spec),
                        ) {
                            modeLabels.forEachIndexed { idx, lbl ->
                                val src = remember { MutableInteractionSource() }
                                val sel = idx == oilModeIdx
                                CenteredPillButton(
                                    text = lbl,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        oilModeIdx = idx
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
                    } else {
                        val nonOilIndices = listOf(2, 0, 3) // 半份, 整份, 1.5份
                        val selIdx = nonOilIndices.indexOf(oilModeIdx).coerceAtLeast(1)
                        WatchExpressiveToggleGroup(
                            options = listOf("半份", "整份", "1.5份"),
                            selectedIndex = selIdx,
                            onSelect = { oilModeIdx = nonOilIndices[it] },
                            modifier = Modifier.transformedHeight(this, spec),
                            transformation = SurfaceTransformation(spec),
                        )
                    }
                }

                // Smart Remaining-Budget Filter Pill (like FoodYou / Waistline)
                item(key = "l2_budget_filter") {
                    val cap = remainKcal.coerceAtLeast(0)
                    CenteredPillButton(
                        text = if (onlyWithinBudget) "✓ 仅看预算内 (≤${cap}卡) · ${dishes.size}款" else "筛选：今日预算内 (剩${cap}卡)",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onlyWithinBudget = !onlyWithinBudget
                        },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        height = 29.dp,
                        colors = if (onlyWithinBudget) {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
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

                if (dishes.isEmpty() && onlyWithinBudget) {
                    item(key = "l2_empty_budget") {
                        Card(
                            onClick = { onlyWithinBudget = false },
                            modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                            transformation = SurfaceTransformation(spec),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        ) {
                            Text(
                                text = "当前分类暂无 ≤${remainKcal.coerceAtLeast(0)} 卡的菜，试试切「半份」或点此显示全部。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Dish List — IMMEDIATELY visible on Viewport 1!
                items(dishes, key = { "${it.category}_${it.title}" }) { meal ->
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
                            lastAddedBanner = "✓ ${activeSlot.label}已记 +${preview.kcal}卡"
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
                                text = "${preview.kcal}卡·$lightBadge·蛋${preview.protein.toInt()}g·钠${preview.sodiumMg}",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BrandPillRow(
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
                modifier = Modifier.weight(1f).animateWidth(src),
                height = 30.dp,
                interactionSource = src,
                colors = if (isSel) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    )
                },
                textStyle = MaterialTheme.typography.labelSmall,
            )
        }
    }
}
