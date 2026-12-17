package xyz.crazyh.kscale3.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class KScaleExtraColors(
    val dark: Boolean,
    val success: Color,
    val successContainer: Color,

    /** 最新测量 / 结果页 hero 卡的平色底 */
    val heroSurface: Color,
    val onHeroSurface: Color,
    /** hero 卡上的次级文字/水印 */
    val onHeroSurfaceVariant: Color,
)

internal fun ColorScheme.scaleColors(dark: Boolean) = KScaleExtraColors(
    dark = dark,
    success = primary, successContainer = primaryContainer,
    heroSurface = primaryContainer, onHeroSurface = onPrimaryContainer,
    onHeroSurfaceVariant = if (dark) onPrimaryContainer else Color(0xFF4F378B),
)

val LocalKScaleExtraColors = staticCompositionLocalOf {
    androidx.compose.material3.lightColorScheme().scaleColors(false)
}
