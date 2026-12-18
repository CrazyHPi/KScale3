package xyz.crazyh.kscale3.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

// Android minSdk 33 已支持系统动态配色。
internal actual val supportsDynamicColor = true

@Composable
internal actual fun systemColorScheme(dark: Boolean): ColorScheme? {
    val context = LocalContext.current
    return remember(context, LocalConfiguration.current, dark) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
}
