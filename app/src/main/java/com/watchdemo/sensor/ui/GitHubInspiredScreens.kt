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
import androidx.compose.runtime.mutableFloatStateOf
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
import com.watchdemo.sensor.data.CanteenCatalog
import com.watchdemo.sensor.data.FatLossMath
import com.watchdemo.sensor.data.FitRepository
import com.watchdemo.sensor.data.MealSlot
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Inspired by GitHub open-source WeightTrack & Calog:
 * U.S. Navy Body Fat % + Waist-to-Height Ratio (WHtR) + Projected Goal Date + Waist History.
 */
@Composable
fun BodyFatScreen(
    repository: FitRepository,
    onBack: () -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val weights by repository.weights.collectAsState()
    val metrics by repository.bodyMetrics.collectAsState()
    val haptic = LocalHapticFeedback.current
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    val latestMetric = metrics.firstOrNull()
    var waistCm by remember { mutableFloatStateOf(latestMetric?.waistCm ?: if (profile.isMale) 84f else 72f) }
    var neckCm by remember { mutableFloatStateOf(latestMetric?.neckCm ?: if (profile.isMale) 37f else 32f) }
    var hipCm by remember { mutableFloatStateOf(latestMetric?.hipCm ?: 94f) }
    var savedBanner by remember { mutableStateOf(false) }

    LaunchedEffect(latestMetric?.id) {
        if (latestMetric != null) {
            waistCm = latestMetric.waistCm
            neckCm = latestMetric.neckCm
            hipCm = latestMetric.hipCm
        }
    }

    val liveBf = FatLossMath.estimateNavyBodyFatPct(profile.isMale, profile.heightCm, waistCm, neckCm, hipCm)
    val bfGrade = FatLossMath.bodyFatGrade(profile.isMale, liveBf)
    val (whtr, whtrStatus) = FatLossMath.waistHeightStatus(waistCm, profile.heightCm)
    val latestW = weights.firstOrNull()?.weightKg ?: profile.currentWeightKg
    val goalDate = FatLossMath.projectedGoalDateText(profile, latestW)
    val firstWaist = metrics.lastOrNull()?.waistCm
    val waistChange = if (firstWaist != null && metrics.size >= 2) latestMetric!!.waistCm - firstWaist else null

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 68.dp, start = 8.dp, end = 8.dp),
        edgeButton = {
            EdgeButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    repository.recordBodyMetric(waistCm, neckCm, hipCm)
                    savedBanner = true
                },
                buttonSize = EdgeButtonSize.Small,
            ) {
                Text("保存围度", style = MaterialTheme.typography.labelMedium)
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") { WatchPageHeader(title = "体脂与腰围", transformation = SurfaceTransformation(spec), onBack = onBack) }

            // Live U.S. Navy Body Fat & WHtR Result Card
            item(key = "result") {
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
                        Text("估算体脂率 (软尺海军法)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "${"%.1f".format(Locale.US, liveBf)}%",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "$bfGrade · 腰高比 ${"%.2f".format(Locale.US, whtr)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = whtrStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            item(key = "saved_toast") {
                AnimatedVisibility(visible = savedBanner, enter = fadeIn(), exit = fadeOut()) {
                    Card(
                        onClick = { savedBanner = false },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this@item, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    ) {
                        Text(
                            text = "✓ 已记录：腰围 ${"%.1f".format(Locale.US, waistCm)}cm · 体脂 ${"%.1f".format(Locale.US, liveBf)}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Goal Date Projection Card
            item(key = "goal_date") {
                TitleCard(
                    onClick = {},
                    title = { Text(goalDate, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    val deltaLine = when {
                        waistChange == null -> "平台期体重不动时，量腰围最能看出真瘦了！"
                        waistChange <= -0.3f -> "腰围已缩小 ${"%.1f".format(Locale.US, abs(waistChange))} cm，减脂效果很棒！"
                        else -> "已记录 ${metrics.size} 次围度，每 2 周量一次最准。"
                    }
                    Text(deltaLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Waist Stepper (脐上一圈)
            item(key = "waist") {
                MeasureStepperCard(
                    label = "腰围 (肚脐处一圈)",
                    valueText = "${"%.1f".format(Locale.US, waistCm)} cm",
                    onMinus = { waistCm = ((waistCm - 0.5f) * 10f).roundToInt() / 10f.coerceAtLeast(1f); waistCm = waistCm.coerceAtLeast(50f) },
                    onPlus = { waistCm = ((waistCm + 0.5f) * 10f).roundToInt() / 10f; waistCm = waistCm.coerceAtMost(150f) },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }

            // Neck Stepper (喉结下方一圈)
            item(key = "neck") {
                MeasureStepperCard(
                    label = "颈围 (脖子最细处)",
                    valueText = "${"%.1f".format(Locale.US, neckCm)} cm",
                    onMinus = { neckCm = ((neckCm - 0.5f) * 10f).roundToInt() / 10f; neckCm = neckCm.coerceAtLeast(24f) },
                    onPlus = { neckCm = ((neckCm + 0.5f) * 10f).roundToInt() / 10f; neckCm = neckCm.coerceAtMost(55f) },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }

            // Hip Stepper (Only for females in U.S. Navy formula)
            if (!profile.isMale) {
                item(key = "hip") {
                    MeasureStepperCard(
                        label = "臀围 (最宽处一圈)",
                        valueText = "${"%.1f".format(Locale.US, hipCm)} cm",
                        onMinus = { hipCm = ((hipCm - 0.5f) * 10f).roundToInt() / 10f; hipCm = hipCm.coerceAtLeast(65f) },
                        onPlus = { hipCm = ((hipCm + 0.5f) * 10f).roundToInt() / 10f; hipCm = hipCm.coerceAtMost(155f) },
                        modifier = Modifier.transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                    )
                }
            }

            if (metrics.isNotEmpty()) {
                item(key = "hist_hdr") {
                    ListHeader(transformation = SurfaceTransformation(spec)) {
                        Text("历史围度 (点按删除)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(metrics.take(6), key = { "bm_${it.id}" }) { m ->
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            repository.deleteBodyMetric(m.id)
                        },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        icon = { Icon(painterResource(R.drawable.ic_m3_delete), contentDescription = "删除", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp)) },
                        label = { Text("腰 ${"%.1f".format(Locale.US, m.waistCm)}cm · 体脂 ${"%.1f".format(Locale.US, m.bodyFatPct)}%", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                        secondaryLabel = { Text(m.dateKey, maxLines = 1) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MeasureStepperCard(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
) {
    val haptic = LocalHapticFeedback.current
    val s1 = remember { MutableInteractionSource() }
    val s2 = remember { MutableInteractionSource() }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        ButtonGroup(
            modifier = Modifier.fillMaxWidth(),
            spacing = 6.dp,
            contentPadding = PaddingValues(0.dp),
            transformation = transformation,
        ) {
            CenteredPillButton(
                text = "-0.5",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onMinus()
                },
                modifier = Modifier.weight(1f).animateWidth(s1),
                height = 34.dp,
                interactionSource = s1,
                textStyle = MaterialTheme.typography.labelMedium,
            )
            CenteredPillButton(
                text = "+0.5",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPlus()
                },
                modifier = Modifier.weight(1f).animateWidth(s2),
                height = 34.dp,
                interactionSource = s2,
                textStyle = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

/**
 * Inspired by GitHub open-source MacroTracker & Waistline:
 * 1-tap Favorites ("我常吃") + 1-tap Copy Yesterday's Meals ("一键复制昨天").
 */
@Composable
fun FavoritesScreen(
    repository: FitRepository,
    onBack: () -> Unit,
) {
    val favorites by repository.favorites.collectAsState()
    val recentMeals by repository.recentMeals.collectAsState()
    val today by repository.todaySummary.collectAsState()
    val yesterdayCount by repository.yesterdayDietCount.collectAsState()
    val haptic = LocalHapticFeedback.current
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    var activeSlot by remember { mutableStateOf(MealSlot.currentByClock()) }
    var bannerMsg by remember { mutableStateOf<String?>(null) }

    val quickStarterStaples = remember {
        CanteenCatalog.items.filter {
            it.title.contains("水煮蛋") ||
                it.title.contains("纯牛奶") ||
                it.title.contains("半碗") ||
                it.title.contains("卤鸡腿 (去皮") ||
                it.title.contains("清炒油麦菜") ||
                it.title.contains("番茄炒蛋")
        }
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
            item(key = "hdr") { WatchPageHeader(title = "常吃与复制", transformation = SurfaceTransformation(spec), onBack = onBack) }

            // 1-Tap Copy Yesterday Card
            item(key = "copy_yest") {
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        repository.copyYesterdayMealsToToday { n ->
                            bannerMsg = if (n > 0) "✓ 已复制昨天 $n 条饮食记录！" else "昨天还没有饮食记录可复制"
                        }
                    },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        secondaryContentColor = MaterialTheme.colorScheme.secondary,
                    ),
                    icon = {
                        Icon(painterResource(R.drawable.ic_m3_sparkle), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    },
                    label = { Text("一键复制昨天饮食", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                    secondaryLabel = {
                        Text(
                            text = if (yesterdayCount > 0) "昨天${yesterdayCount}项 · 吃一样直接复刻" else "昨天无记录，明天即可用",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    },
                )
            }

            item(key = "banner") {
                AnimatedVisibility(visible = bannerMsg != null, enter = fadeIn(), exit = fadeOut()) {
                    Card(
                        onClick = { bannerMsg = null },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this@item, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Text(
                            text = bannerMsg.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Target Meal Slot Picker
            item(key = "slot_row") {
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
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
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

            // Auto-Remembered Recent Meals (Zero manual starring needed!)
            if (recentMeals.isNotEmpty()) {
                item(key = "recent_hdr") {
                    ListHeader(transformation = SurfaceTransformation(spec)) {
                        Text("最近吃过 (点一下直接再记)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
                items(recentMeals.take(8), key = { "rec_${it.title}" }) { rec ->
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            repository.logFavoriteMeal(rec, activeSlot)
                            bannerMsg = "✓ 已记入${activeSlot.label}：${rec.title} +${rec.kcal}卡"
                        },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        icon = {
                            Icon(painterResource(R.drawable.ic_m3_add), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        },
                        label = { Text(rec.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        secondaryLabel = { Text("${rec.kcal}卡 · 吃过${rec.useCount}次", maxLines = 1) },
                    )
                }
            }

            // Saved Favorites List
            item(key = "fav_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text(
                        text = if (favorites.isNotEmpty()) "我常吃 (${favorites.size}款 · 点即记)" else "暂无收藏 · 点下方添加常吃",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            items(favorites, key = { "fav_${it.id}" }) { fav ->
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        repository.logFavoriteMeal(fav, activeSlot)
                        bannerMsg = "✓ 已记入${activeSlot.label}：${fav.title} +${fav.kcal}卡"
                    },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    icon = {
                        Icon(painterResource(R.drawable.ic_m3_add), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    },
                    label = { Text(fav.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = { Text("${fav.kcal}卡 · 蛋${fav.protein.toInt()}g · 常吃${fav.useCount}次", maxLines = 1) },
                )
            }

            // Quick-Pin from Today's Logged Meals
            if (today.dietLogs.isNotEmpty()) {
                item(key = "save_today_hdr") {
                    ListHeader(transformation = SurfaceTransformation(spec)) {
                        Text("把今天吃的存为常吃 ★", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
                items(today.dietLogs.distinctBy { it.name }.take(5), key = { "pin_${it.id}" }) { log ->
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            repository.saveDietLogAsFavorite(log)
                            bannerMsg = "★ 已收藏：${log.name}"
                        },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        icon = { Icon(painterResource(R.drawable.ic_m3_favorite), contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp)) },
                        label = { Text("收藏：${log.name}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        secondaryLabel = { Text("${log.kcal}卡", maxLines = 1) },
                    )
                }
            }

            // Starter canteen staples if favorites list is small
            if (favorites.size < 3) {
                item(key = "starter_hdr") {
                    ListHeader(transformation = SurfaceTransformation(spec)) {
                        Text("校园高频减脂菜 (点按收藏)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(quickStarterStaples, key = { "st_${it.title}" }) { meal ->
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            repository.toggleFavoritePreset(meal, activeSlot)
                            bannerMsg = "★ 已加入常吃：${meal.title}"
                        },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        icon = { Icon(painterResource(R.drawable.ic_m3_favorite), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp)) },
                        label = { Text(meal.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        secondaryLabel = { Text("${meal.kcal}卡 · 蛋${meal.protein.toInt()}g", maxLines = 1) },
                    )
                }
            }
        }
    }
}
