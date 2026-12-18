package xyz.crazyh.kscale3.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.hct.Hct
import xyz.crazyh.kscale3.domain.ThemePreset
import xyz.crazyh.kscale3.domain.ThemeSettings

internal val LocalThemeSettings = compositionLocalOf { ThemeSettings() }

internal expect val supportsDynamicColor: Boolean

@Composable
internal expect fun systemColorScheme(dark: Boolean): ColorScheme?

// 默认项直接使用 Material 3 配色，其余预设沿用 Animeko 的 HCT 种子色。
private val ThemePreset.hueStep: Int?
    get() = when (this) {
        ThemePreset.Green -> 4
        ThemePreset.Teal -> 5
        ThemePreset.Cyan -> 6
        ThemePreset.Blue -> 7
        ThemePreset.Indigo -> 8
        ThemePreset.Default -> null
        ThemePreset.Orchid -> 9
        ThemePreset.Rose -> 10
        ThemePreset.Red -> 1
        ThemePreset.Orange -> 2
        ThemePreset.Amber -> 3
    }

private fun hctColor(step: Int, tone: Int) =
    Color(Hct.from(step * 35.0, 40.0, tone.toDouble()).toInt())

internal val ThemePreset.seedColor: Color?
    get() = hueStep?.let { hctColor(it, 40) }

internal data class ColorSwatch(
    val tone90: Color,
    val tone80: Color,
    val tone60: Color,
    val tone40: Color
)

internal fun ThemePreset.swatch(): ColorSwatch {
    val step = hueStep ?: return ColorSwatch(
        Color(0xFFEADDFF), Color(0xFFD0BCFF), Color(0xFF9A82DB), Color(0xFF6750A4),
    )
    return ColorSwatch(
        hctColor(step, 90),
        hctColor(step, 80),
        hctColor(step, 60),
        hctColor(step, 40)
    )
}

internal fun ThemePreset.colorScheme(dark: Boolean): ColorScheme {
    val seed = seedColor ?: return if (dark) darkColorScheme() else lightColorScheme()
    return dynamicColorScheme(primary = seed, isDark = dark, style = PaletteStyle.TonalSpot)
}

internal fun ThemeSettings.resolveColors(dark: Boolean, system: ColorScheme?): ColorScheme {
    val colors = if (dynamicColor && system != null) system else preset.colorScheme(dark)
    return if (dark && blackBackground) {
        // screenRoot 和 Scaffold 都使用 surface，卡片保留原有层次。
        colors.copy(background = Color.Black, surface = Color.Black)
    } else colors
}

/** 设计稿 §2.3：大卡 24，hero 28。 */
private val KScaleShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun KScaleTheme(
    settings: ThemeSettings = ThemeSettings(),
    content: @Composable () -> Unit,
) {
    val darkTheme = settings.appearance.isDark(isSystemInDarkTheme())
    val system = if (settings.dynamicColor) systemColorScheme(darkTheme) else null
    val colors = remember(settings, darkTheme, system) { settings.resolveColors(darkTheme, system) }
    val extra = colors.scaleColors(darkTheme)
    CompositionLocalProvider(
        LocalThemeSettings provides settings,
        LocalKScaleExtraColors provides extra,
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = KScaleTypography,
            shapes = KScaleShapes,
            content = content,
        )
    }
}
