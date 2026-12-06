package com.watchdemo.sensor.ui

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Authentic Google Material You Monet (HCT Tonal Spot) dark watch palettes:
 * Every surface tier carries a subtle, harmonious low-chroma tint matching its seed hue
 * while staying OLED battery-friendly (~95% black luminance).
 */
enum class MonetPalette(
    val id: String,
    val title: String,
    val subtitle: String,
    val seedPreview: Color,
    val accentPreview: Color,
    val scheme: ColorScheme,
) {
    SKY_BLUE(
        id = "sky_blue",
        title = "莫奈 · 晴空蓝",
        subtitle = "Pixel 招牌雾感晴空蓝",
        seedPreview = Color(0xFFA8C7FA),
        accentPreview = Color(0xFF9AD1C7),
        scheme = ColorScheme(
            primary = Color(0xFFA8C7FA),
            primaryDim = Color(0xFF7FA6E8),
            primaryContainer = Color(0xFF1B3354),
            onPrimary = Color(0xFF062E6F),
            onPrimaryContainer = Color(0xFFD6E3FF),

            secondary = Color(0xFF9AD1C7),
            secondaryDim = Color(0xFF72B0A6),
            secondaryContainer = Color(0xFF173834),
            onSecondary = Color(0xFF003731),
            onSecondaryContainer = Color(0xFFC2EFE7),

            tertiary = Color(0xFFDABDE2),
            tertiaryDim = Color(0xFFB899C2),
            tertiaryContainer = Color(0xFF3E2947),
            onTertiary = Color(0xFF3D2846),
            onTertiaryContainer = Color(0xFFF6D9FF),

            surfaceContainerLow = Color(0xFF11151C),
            surfaceContainer = Color(0xFF181E27),
            surfaceContainerHigh = Color(0xFF232B36),
            onSurface = Color(0xFFE5EAF3),
            onSurfaceVariant = Color(0xFFAAB4C4),
            outline = Color(0xFF747F91),
            outlineVariant = Color(0xFF37404E),

            background = Color(0xFF070A0F),
            onBackground = Color(0xFFE5EAF3),

            error = Color(0xFFFFB4AB),
            errorDim = Color(0xFFE58A80),
            errorContainer = Color(0xFF4A1E1B),
            onError = Color(0xFF690005),
            onErrorContainer = Color(0xFFFFDAD6),
        ),
    ),
    IRIS_LAVENDER(
        id = "iris_lavender",
        title = "莫奈 · 鸢尾紫",
        subtitle = "柔和薰衣草与暖玫雾紫",
        seedPreview = Color(0xFFD0BCFF),
        accentPreview = Color(0xFFEFB8C8),
        scheme = ColorScheme(
            primary = Color(0xFFD0BCFF),
            primaryDim = Color(0xFFB39AE8),
            primaryContainer = Color(0xFF332652),
            onPrimary = Color(0xFF381E72),
            onPrimaryContainer = Color(0xFFEADDFF),

            secondary = Color(0xFFEFB8C8),
            secondaryDim = Color(0xFFCFA0AF),
            secondaryContainer = Color(0xFF472531),
            onSecondary = Color(0xFF492532),
            onSecondaryContainer = Color(0xFFFFD8E4),

            tertiary = Color(0xFFAED1C6),
            tertiaryDim = Color(0xFF8AB0A4),
            tertiaryContainer = Color(0xFF1B3A33),
            onTertiary = Color(0xFF173831),
            onTertiaryContainer = Color(0xFFCDEEE3),

            surfaceContainerLow = Color(0xFF14111B),
            surfaceContainer = Color(0xFF1D1926),
            surfaceContainerHigh = Color(0xFF292335),
            onSurface = Color(0xFFECE6F5),
            onSurfaceVariant = Color(0xFFB9B0C7),
            outline = Color(0xFF827891),
            outlineVariant = Color(0xFF423B4F),

            background = Color(0xFF0A080F),
            onBackground = Color(0xFFECE6F5),

            error = Color(0xFFFFB4AB),
            errorDim = Color(0xFFE58A80),
            errorContainer = Color(0xFF4D1E1E),
            onError = Color(0xFF690005),
            onErrorContainer = Color(0xFFFFDAD6),
        ),
    ),
    WATER_LILY(
        id = "water_lily",
        title = "莫奈 · 睡莲青",
        subtitle = "《睡莲》清雅玉青与湖雾",
        seedPreview = Color(0xFF9CD4C4),
        accentPreview = Color(0xFFB2CADB),
        scheme = ColorScheme(
            primary = Color(0xFF9CD4C4),
            primaryDim = Color(0xFF79B3A3),
            primaryContainer = Color(0xFF153B33),
            onPrimary = Color(0xFF00382E),
            onPrimaryContainer = Color(0xFFC0F0E2),

            secondary = Color(0xFFB2CADB),
            secondaryDim = Color(0xFF8FA9BC),
            secondaryContainer = Color(0xFF1E3342),
            onSecondary = Color(0xFF1B3343),
            onSecondaryContainer = Color(0xFFD2E6F7),

            tertiary = Color(0xFFE0C495),
            tertiaryDim = Color(0xFFBCA174),
            tertiaryContainer = Color(0xFF3E3016),
            onTertiary = Color(0xFF3E2F14),
            onTertiaryContainer = Color(0xFFFCE1B3),

            surfaceContainerLow = Color(0xFF101716),
            surfaceContainer = Color(0xFF17211F),
            surfaceContainerHigh = Color(0xFF212E2B),
            onSurface = Color(0xFFE4EFEA),
            onSurfaceVariant = Color(0xFFA7B9B3),
            outline = Color(0xFF72837E),
            outlineVariant = Color(0xFF364541),

            background = Color(0xFF070C0B),
            onBackground = Color(0xFFE4EFEA),

            error = Color(0xFFFFB4AB),
            errorDim = Color(0xFFE58A80),
            errorContainer = Color(0xFF4A1F1C),
            onError = Color(0xFF690005),
            onErrorContainer = Color(0xFFFFDAD6),
        ),
    ),
    SUNSET_PEACH(
        id = "sunset_peach",
        title = "莫奈 · 落日桃",
        subtitle = "温暖珊瑚杏桃与奶油金",
        seedPreview = Color(0xFFFFB59E),
        accentPreview = Color(0xFFE6C38E),
        scheme = ColorScheme(
            primary = Color(0xFFFFB59E),
            primaryDim = Color(0xFFE0957D),
            primaryContainer = Color(0xFF4F2418),
            onPrimary = Color(0xFF561F0F),
            onPrimaryContainer = Color(0xFFFFDBD0),

            secondary = Color(0xFFE6C38E),
            secondaryDim = Color(0xFFC4A370),
            secondaryContainer = Color(0xFF423217),
            onSecondary = Color(0xFF402F13),
            onSecondaryContainer = Color(0xFFFFE0B2),

            tertiary = Color(0xFFAECBB5),
            tertiaryDim = Color(0xFF8CA994),
            tertiaryContainer = Color(0xFF1F3827),
            onTertiary = Color(0xFF1B3624),
            onTertiaryContainer = Color(0xFFCBE8D2),

            surfaceContainerLow = Color(0xFF1A1210),
            surfaceContainer = Color(0xFF241A17),
            surfaceContainerHigh = Color(0xFF312420),
            onSurface = Color(0xFFF5E7E3),
            onSurfaceVariant = Color(0xFFC7B2AC),
            outline = Color(0xFF8F7B75),
            outlineVariant = Color(0xFF4D3D38),

            background = Color(0xFF0F0908),
            onBackground = Color(0xFFF5E7E3),

            error = Color(0xFFFFB4AB),
            errorDim = Color(0xFFE58A80),
            errorContainer = Color(0xFF541B19),
            onError = Color(0xFF690005),
            onErrorContainer = Color(0xFFFFDAD6),
        ),
    ),
    HAYSTACK_GOLD(
        id = "haystack_gold",
        title = "莫奈 · 麦田金",
        subtitle = "《干草堆》暖麦金与橄榄青",
        seedPreview = Color(0xFFE2C672),
        accentPreview = Color(0xFFB3CE9E),
        scheme = ColorScheme(
            primary = Color(0xFFE2C672),
            primaryDim = Color(0xFFC0A554),
            primaryContainer = Color(0xFF423610),
            onPrimary = Color(0xFF3D3000),
            onPrimaryContainer = Color(0xFFFFE28D),

            secondary = Color(0xFFB3CE9E),
            secondaryDim = Color(0xFF91AC7D),
            secondaryContainer = Color(0xFF233819),
            onSecondary = Color(0xFF203615),
            onSecondaryContainer = Color(0xFFCFEBBA),

            tertiary = Color(0xFFA9C8D9),
            tertiaryDim = Color(0xFF87A7B8),
            tertiaryContainer = Color(0xFF1B3442),
            onTertiary = Color(0xFF163341),
            onTertiaryContainer = Color(0xFFC9E5F7),

            surfaceContainerLow = Color(0xFF17160F),
            surfaceContainer = Color(0xFF211F16),
            surfaceContainerHigh = Color(0xFF2E2B1F),
            onSurface = Color(0xFFF0EDE0),
            onSurfaceVariant = Color(0xFFC0BBA7),
            outline = Color(0xFF888370),
            outlineVariant = Color(0xFF494536),

            background = Color(0xFF0D0C08),
            onBackground = Color(0xFFF0EDE0),

            error = Color(0xFFFFB4AB),
            errorDim = Color(0xFFE58A80),
            errorContainer = Color(0xFF4D1F1B),
            onError = Color(0xFF690005),
            onErrorContainer = Color(0xFFFFDAD6),
        ),
    ),
    SAKURA_ROSE(
        id = "sakura_rose",
        title = "莫奈 · 晨雾粉",
        subtitle = "淡雅樱雾粉与丁香灰",
        seedPreview = Color(0xFFF5B7CE),
        accentPreview = Color(0xFFD0C0EC),
        scheme = ColorScheme(
            primary = Color(0xFFF5B7CE),
            primaryDim = Color(0xFFD496AD),
            primaryContainer = Color(0xFF4D2335),
            onPrimary = Color(0xFF521D34),
            onPrimaryContainer = Color(0xFFFFD9E6),

            secondary = Color(0xFFD0C0EC),
            secondaryDim = Color(0xFFAEA0CC),
            secondaryContainer = Color(0xFF33294A),
            onSecondary = Color(0xFF33274B),
            onSecondaryContainer = Color(0xFFEBDDFF),

            tertiary = Color(0xFFA4D1C8),
            tertiaryDim = Color(0xFF82AFA6),
            tertiaryContainer = Color(0xFF183A34),
            onTertiary = Color(0xFF103731),
            onTertiaryContainer = Color(0xFFC3EFE6),

            surfaceContainerLow = Color(0xFF1A1216),
            surfaceContainer = Color(0xFF24191F),
            surfaceContainerHigh = Color(0xFF31232B),
            onSurface = Color(0xFFF5E7ED),
            onSurfaceVariant = Color(0xFFC7B2BC),
            outline = Color(0xFF8F7B85),
            outlineVariant = Color(0xFF4D3C45),

            background = Color(0xFF0F090C),
            onBackground = Color(0xFFF5E7ED),

            error = Color(0xFFFFB4AB),
            errorDim = Color(0xFFE58A80),
            errorContainer = Color(0xFF541C1E),
            onError = Color(0xFF690005),
            onErrorContainer = Color(0xFFFFDAD6),
        ),
    ),
}

object MonetThemeStore {
    private const val PREFS_NAME = "monet_theme_prefs"
    private const val KEY_PALETTE = "palette_id"

    private val _palette = MutableStateFlow(MonetPalette.SKY_BLUE)
    val palette: StateFlow<MonetPalette> = _palette.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedId = prefs.getString(KEY_PALETTE, MonetPalette.SKY_BLUE.id)
        _palette.value = MonetPalette.entries.firstOrNull { it.id == savedId } ?: MonetPalette.SKY_BLUE
    }

    fun select(context: Context, next: MonetPalette) {
        _palette.value = next
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PALETTE, next.id)
            .apply()
    }
}

/**
 * Smoothly animates Monet palette transitions across all core tonal tokens.
 */
@Composable
fun animatedMonetColorScheme(target: ColorScheme): ColorScheme {
    val spec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val primary by animateColorAsState(target.primary, spec, label = "mPrimary")
    val primaryContainer by animateColorAsState(target.primaryContainer, spec, label = "mPrimaryC")
    val secondary by animateColorAsState(target.secondary, spec, label = "mSec")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, spec, label = "mSecC")
    val tertiary by animateColorAsState(target.tertiary, spec, label = "mTer")
    val tertiaryContainer by animateColorAsState(target.tertiaryContainer, spec, label = "mTerC")
    val surfaceLow by animateColorAsState(target.surfaceContainerLow, spec, label = "mSurfL")
    val surface by animateColorAsState(target.surfaceContainer, spec, label = "mSurf")
    val surfaceHigh by animateColorAsState(target.surfaceContainerHigh, spec, label = "mSurfH")
    val bg by animateColorAsState(target.background, spec, label = "mBg")

    return target.copy(
        primary = primary,
        primaryContainer = primaryContainer,
        secondary = secondary,
        secondaryContainer = secondaryContainer,
        tertiary = tertiary,
        tertiaryContainer = tertiaryContainer,
        surfaceContainerLow = surfaceLow,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceHigh,
        background = bg,
    )
}
