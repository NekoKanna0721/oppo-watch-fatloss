package com.watchdemo.sensor.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ButtonGroup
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
import com.watchdemo.sensor.data.BarcodeProduct
import com.watchdemo.sensor.data.FatLossCoach
import com.watchdemo.sensor.data.FatLossMath
import com.watchdemo.sensor.data.FitRepository
import com.watchdemo.sensor.data.TrafficLight
import kotlin.math.roundToInt

private val TUCKSHOP_SNACKS = listOf("薯片", "饼干", "无糖茶", "纯牛奶", "辣条", "坚果", "鸡胸肠", "面包")

@Composable
fun BarcodeScreen(
    repository: FitRepository,
    onBack: () -> Unit,
) {
    val profile by repository.profile.collectAsState()
    val threshold = profile.highSodiumThresholdMg
    val haptic = LocalHapticFeedback.current

    var digits by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<BarcodeProduct>>(emptyList()) }
    var selectedProduct by remember { mutableStateOf<BarcodeProduct?>(null) }
    var showCreator by remember { mutableStateOf(false) }

    LaunchedEffect(digits, showCreator) {
        repository.queryBarcodesAsync(digits) { list -> results = list }
    }

    if (showCreator) {
        BackHandler { showCreator = false }
        CustomBarcodeCreatorWearScreen(
            initialDigits = digits,
            onSave = { prod ->
                repository.saveCustomBarcode(prod) {
                    digits = prod.barcode
                    showCreator = false
                }
            },
            onBack = { showCreator = false },
        )
        return
    }

    if (selectedProduct != null) {
        BackHandler { selectedProduct = null }
        BarcodeDetailWearScreen(
            product = selectedProduct!!,
            highSodiumThreshold = threshold,
            onLog = { grams ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                repository.addDietFromBarcode(selectedProduct!!, grams)
                selectedProduct = null
            },
            onBack = { selectedProduct = null },
        )
        return
    }

    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 68.dp, start = 8.dp, end = 8.dp),
        edgeButton = {
            EdgeButton(
                onClick = { showCreator = true },
                buttonSize = EdgeButtonSize.Small,
            ) {
                Text("自建kJ换算", style = MaterialTheme.typography.labelMedium)
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "hdr") {
                WatchPageHeader(
                    title = "69码零食",
                    transformation = SurfaceTransformation(spec),
                    onBack = onBack,
                    trailingIcon = R.drawable.ic_m3_add,
                    onTrailingClick = { showCreator = true },
                )
            }

            // Digit Display Pill
            item(key = "display") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (digits.isEmpty()) "输69码后4~6位" else digits,
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                        color = if (digits.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (digits.isNotEmpty()) {
                        CompactButton(onClick = { digits = "" }) {
                            Text("清", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Expressive Wear M3 ButtonGroup Keypad (press expands pressed key!)
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("69", "0", "DEL"),
            )
            rows.forEachIndexed { rIdx, rowKeys ->
                item(key = "pad_$rIdx") {
                    ButtonGroup(
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, spec),
                        spacing = 4.dp,
                        contentPadding = PaddingValues(0.dp),
                        transformation = SurfaceTransformation(spec),
                    ) {
                        rowKeys.forEach { key ->
                            val isSpecial = key == "69" || key == "DEL"
                            val src = remember { MutableInteractionSource() }
                            FilledTonalButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    digits = when (key) {
                                        "DEL" -> if (digits.isNotEmpty()) digits.dropLast(1) else ""
                                        "69" -> if (digits.length <= 11) digits + "69" else digits
                                        else -> if (digits.length < 13) digits + key else digits
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .animateWidth(src),
                                interactionSource = src,
                                contentPadding = PaddingValues(0.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (isSpecial) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                    contentColor = if (isSpecial) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                ),
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (key == "DEL") {
                                        Icon(painterResource(R.drawable.ic_m3_backspace), contentDescription = "删", modifier = Modifier.size(16.dp))
                                    } else {
                                        Text(key, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "res_hdr") {
                ListHeader(transformation = SurfaceTransformation(spec)) {
                    Text(
                        text = if (digits.isEmpty()) "热门中国69码 (${results.size})" else "匹配 ${results.size} 条",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (results.isEmpty()) {
                item(key = "empty") {
                    TitleCard(
                        onClick = { showCreator = true },
                        title = { Text("未收录？点此自建", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    ) {
                        Text("输入零食包装背面 kJ 自动换算大卡并本地永久保存。", style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                items(results, key = { it.barcode }) { prod ->
                    val light = FatLossCoach.foodTrafficLight(prod.kcal, prod.sodiumMg, threshold)
                    val dotColor = when (light) {
                        TrafficLight.GREEN -> MaterialTheme.colorScheme.primary
                        TrafficLight.YELLOW -> MaterialTheme.colorScheme.tertiary
                        TrafficLight.RED -> MaterialTheme.colorScheme.error
                    }
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedProduct = prod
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
                        icon = { Box(Modifier.size(10.dp).clip(CircleShape).background(dotColor)) },
                        label = { Text(prod.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        secondaryLabel = {
                            Text(
                                text = "${prod.kcal.roundToInt()}卡 · ${prod.sodiumMg?.let { "钠${it.roundToInt()}mg" } ?: "钠未标"}",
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
private fun BarcodeDetailWearScreen(
    product: BarcodeProduct,
    highSodiumThreshold: Int,
    onLog: (Int) -> Unit,
    onBack: () -> Unit,
) {
    val light = FatLossCoach.foodTrafficLight(product.kcal, product.sodiumMg, highSodiumThreshold)
    val grade = FatLossMath.classifySodium(product.sodiumMg, highSodiumThreshold)
    val swap = FatLossCoach.swapRecommendation(product.name, product.kcal, product.sodiumMg, highSodiumThreshold)
    val gramsList = listOf(50, 100, 200)
    var gramIdx by remember { mutableIntStateOf(1) }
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
                Text("记${grams}g (${(product.kcal * grams / 100f).roundToInt()}卡)", style = MaterialTheme.typography.labelMedium)
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") { WatchPageHeader(title = product.name, transformation = SurfaceTransformation(spec), onBack = onBack) }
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
                    Text(swap, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            item(key = "info") {
                TitleCard(
                    onClick = {},
                    title = { Text("每 100g/ml：${product.kcal.roundToInt()} kcal", style = MaterialTheme.typography.titleSmall) },
                    subtitle = { Text("69码 ${product.barcode}", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                ) {
                    Text("蛋 ${product.protein}g · 脂 ${product.fat}g · 碳 ${product.carbs}g", style = MaterialTheme.typography.bodySmall)
                    Text("钠：${product.sodiumMg?.let { "${it.roundToInt()}mg" } ?: "未标"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            item(key = "grams") {
                WatchExpressiveToggleGroup(
                    options = listOf("50g", "100g", "200g"),
                    selectedIndex = gramIdx,
                    onSelect = { gramIdx = it },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }
        }
    }
}

@Composable
private fun CustomBarcodeCreatorWearScreen(
    initialDigits: String,
    onSave: (BarcodeProduct) -> Unit,
    onBack: () -> Unit,
) {
    var code by remember { mutableStateOf(if (initialDigits.isNotBlank()) initialDigits else "69") }
    var name by remember { mutableStateOf("") }
    var unitIdx by remember { mutableIntStateOf(0) } // 0 = kJ, 1 = kcal
    var energyStr by remember { mutableStateOf("") }
    var sodiumStr by remember { mutableStateOf("") }

    val energyVal = energyStr.toFloatOrNull() ?: 0f
    val computedKcal = if (unitIdx == 0) energyVal / 4.184f else energyVal
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberWatchTransformSpec()

    ScreenScaffold(
        scrollState = listState,
        contentPadding = PaddingValues(top = 30.dp, bottom = 68.dp, start = 8.dp, end = 8.dp),
        edgeButton = {
            EdgeButton(
                onClick = {
                    onSave(
                        BarcodeProduct(
                            barcode = code.ifBlank { "6900000000000" },
                            name = name.ifBlank { "自建零食" },
                            brand = "本地自建",
                            quantity = "100g",
                            kcal = computedKcal.coerceAtLeast(0f),
                            protein = 0f,
                            fat = 0f,
                            carbs = 0f,
                            sodiumMg = sodiumStr.toFloatOrNull(),
                            isCustom = true,
                        )
                    )
                },
                buttonSize = EdgeButtonSize.Small,
            ) { Text("保存至本地", style = MaterialTheme.typography.labelMedium) }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "hdr") { WatchPageHeader(title = "自建69码", transformation = SurfaceTransformation(spec), onBack = onBack) }
            item(key = "code") { WearField("69条码", code, { code = it.filter(Char::isDigit).take(13) }, numeric = true) }
            item(key = "name") { WearField("零食名称", name, { name = it }, numeric = false) }
            item(key = "chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TUCKSHOP_SNACKS.forEach { s ->
                        CompactButton(onClick = { name = s }) { Text(s, style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
            item(key = "unit") {
                WatchExpressiveToggleGroup(
                    options = listOf("输千焦kJ", "输大卡"),
                    selectedIndex = unitIdx,
                    onSelect = { unitIdx = it },
                    modifier = Modifier.transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                )
            }
            item(key = "energy") {
                WearField(if (unitIdx == 0) "每100g千焦(kJ)" else "每100g大卡(kcal)", energyStr, { energyStr = it.filter { c -> c.isDigit() || c == '.' } }, numeric = true)
            }
            if (energyVal > 0f) {
                item(key = "conv") {
                    Text(
                        text = "换算结果：${computedKcal.roundToInt()} kcal / 100g",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            item(key = "na") {
                WearField("每100g钠(mg, 可空)", sodiumStr, { sodiumStr = it.filter { c -> c.isDigit() || c == '.' } }, numeric = true)
            }
        }
    }
}

@Composable
private fun WearField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    numeric: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text),
            textStyle = MaterialTheme.typography.titleSmall.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
