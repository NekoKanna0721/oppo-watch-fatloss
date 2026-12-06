package com.watchdemo.sensor.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.CompactButton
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
import com.watchdemo.sensor.data.FoodItem
import com.watchdemo.sensor.data.TrafficLight
import kotlin.math.roundToInt

private val CAMPUS_FOOD_KEYWORDS = listOf("土豆", "鸡胸", "鸡蛋", "米饭", "火腿", "泡面", "酱油", "榨菜", "红薯", "牛奶", "玉米", "苹果")

@Composable
fun FoodScreen(
    repository: FitRepository,
    onBack: () -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val threshold = profile.highSodiumThresholdMg
    val haptic = LocalHapticFeedback.current

    var query by remember { mutableStateOf("") }
    var modeIdx by remember { mutableIntStateOf(0) } // 0=ALL, 1=HIGH_SODIUM, 2=LOW_SODIUM
    var results by remember { mutableStateOf<List<FoodItem>>(emptyList()) }
    var selectedFood by remember { mutableStateOf<FoodItem?>(null) }

    val filterMode = when (modeIdx) {
        1 -> "HIGH_SODIUM"
        2 -> "LOW_SODIUM"
        else -> "ALL"
    }

    LaunchedEffect(query, filterMode, threshold) {
        repository.queryFoodsAsync(query, null, filterMode) { list -> results = list }
    }

    if (selectedFood != null) {
        BackHandler { selectedFood = null }
        FoodDetailWearScreen(
            food = selectedFood!!,
            highSodiumThreshold = threshold,
            onLog = { grams ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                repository.addDietFromFood(selectedFood!!, grams)
                selectedFood = null
            },
            onBack = { selectedFood = null },
        )
        return
    }

    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 32.dp, start = 8.dp, end = 8.dp),
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") { WatchPageHeader(title = "高钠红绿灯", transformation = SurfaceTransformation(spec), onBack = onBack) }

            // Clean Watch Search Input Pill
            item(key = "search") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_m3_search), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text("搜土豆/火腿/泡面", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        CompactButton(onClick = { query = "" }) {
                            Text("清", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Expressive 3-Way Toggle Group
            item(key = "modes") {
                WatchExpressiveToggleGroup(
                    options = listOf("全部", "高钠", "低钠"),
                    selectedIndex = modeIdx,
                    onSelect = { modeIdx = it },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }

            // Horizontal Hot Student Keywords (generous pill width)
            item(key = "hot") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    CAMPUS_FOOD_KEYWORDS.forEach { kw ->
                        val active = query == kw
                        CompactButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                query = if (active) "" else kw
                            },
                            colors = if (active) {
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
                        ) {
                            Text(kw, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 4.dp))
                        }
                    }
                }
            }

            item(key = "count") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text("匹配 ${results.size} 项 (高钠≥${threshold}mg)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            items(results, key = { it.id }) { food ->
                val light = FatLossCoach.foodTrafficLight(food.kcal, food.sodiumMg, threshold)
                val dotColor = when (light) {
                    TrafficLight.GREEN -> MaterialTheme.colorScheme.primary
                    TrafficLight.YELLOW -> MaterialTheme.colorScheme.tertiary
                    TrafficLight.RED -> MaterialTheme.colorScheme.error
                }
                val naStr = food.sodiumMg?.let { "钠${it.roundToInt()}mg" } ?: "钠未测"
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedFood = food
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
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                    },
                    label = { Text(food.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = {
                        Text(
                            text = "${food.kcal.roundToInt()}卡 · $naStr · 蛋${food.protein}g",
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

@Composable
private fun FoodDetailWearScreen(
    food: FoodItem,
    highSodiumThreshold: Int,
    onLog: (Int) -> Unit,
    onBack: () -> Unit,
) {
    val light = FatLossCoach.foodTrafficLight(food.kcal, food.sodiumMg, highSodiumThreshold)
    val grade = FatLossMath.classifySodium(food.sodiumMg, highSodiumThreshold)
    val verdict = FatLossMath.sodiumVerdictText(food.name, food.sodiumMg, highSodiumThreshold)
    val swap = FatLossCoach.swapRecommendation(food.name, food.kcal, food.sodiumMg, highSodiumThreshold)

    val gramsList = listOf(100, 150, 200)
    var gramIdx by remember { mutableIntStateOf(0) }
    val grams = gramsList[gramIdx]

    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    val (cardBg, accentFg) = when (light) {
        TrafficLight.GREEN -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        TrafficLight.YELLOW -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
        TrafficLight.RED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
    }

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 68.dp, start = 8.dp, end = 8.dp),
        edgeButton = {
            EdgeButton(
                onClick = { onLog(grams) },
                buttonSize = EdgeButtonSize.Small,
            ) {
                Text("记${grams}g (${(food.kcal * grams / 100f).roundToInt()}卡)", style = MaterialTheme.typography.labelMedium)
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") { WatchPageHeader(title = food.name, transformation = SurfaceTransformation(spec), onBack = onBack) }

            item(key = "verdict") {
                TitleCard(
                    onClick = {},
                    title = { Text("${light.label} · ${grade.label}", style = MaterialTheme.typography.titleSmall, color = accentFg) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                ) {
                    Text(verdict, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }

            item(key = "macros") {
                TitleCard(
                    onClick = {},
                    title = { Text("每 100g：${food.kcal.roundToInt()} kcal", style = MaterialTheme.typography.titleSmall) },
                    subtitle = { Text("${food.category} · ${food.kj.roundToInt()} kJ", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                ) {
                    val naStr = food.sodiumMg?.let { "${it.roundToInt()}mg" } ?: "未测"
                    val kStr = food.potassiumMg?.let { "${it.roundToInt()}mg" } ?: "未测"
                    Text("蛋白 ${food.protein}g · 脂肪 ${food.fat}g · 碳水 ${food.carbs}g", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(2.dp))
                    Text("钠 $naStr · 钾 $kStr${food.gi?.let { " · GI $it" } ?: ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }

            item(key = "swap") {
                TitleCard(
                    onClick = {},
                    title = { Text("校园替代建议", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Text(swap, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }

            item(key = "grams") {
                WatchExpressiveToggleGroup(
                    options = listOf("100g", "150g", "200g"),
                    selectedIndex = gramIdx,
                    onSelect = { gramIdx = it },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }
        }
    }
}
