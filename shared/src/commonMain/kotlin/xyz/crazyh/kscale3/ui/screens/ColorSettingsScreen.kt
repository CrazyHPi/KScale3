package xyz.crazyh.kscale3.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import xyz.crazyh.kscale3.domain.Appearance
import xyz.crazyh.kscale3.domain.ThemePreset
import xyz.crazyh.kscale3.domain.ThemeSettings
import xyz.crazyh.kscale3.ui.components.KCard
import xyz.crazyh.kscale3.ui.components.ScreenTitle
import xyz.crazyh.kscale3.ui.components.SectionLabel
import xyz.crazyh.kscale3.ui.components.SettingRow
import xyz.crazyh.kscale3.ui.components.screenRoot
import xyz.crazyh.kscale3.ui.i18n.LocalStrings
import xyz.crazyh.kscale3.ui.theme.KScaleTheme
import xyz.crazyh.kscale3.ui.theme.LocalKScaleExtraColors
import xyz.crazyh.kscale3.ui.theme.LocalThemeSettings
import xyz.crazyh.kscale3.ui.theme.supportsDynamicColor
import xyz.crazyh.kscale3.ui.theme.swatch

@Composable
fun ColorSettingsScreen(onSetTheme: (ThemeSettings) -> Unit, onBack: () -> Unit) {
    val strings = LocalStrings.current
    val settings = LocalThemeSettings.current
    val dark = LocalKScaleExtraColors.current.dark
    val dynamic = settings.dynamicColor && supportsDynamicColor

    Column(Modifier.screenRoot().padding(horizontal = 16.dp)) {
        ScreenTitle(strings.settingsColors, onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            SectionLabel(strings.themeAppearance)
            KCard(Modifier.fillMaxWidth().selectableGroup()) {
                Appearance.entries.forEach { mode ->
                    val (icon, label) = when (mode) {
                        Appearance.System -> Icons.Outlined.BrightnessAuto to strings.languageFollowSystem
                        Appearance.Light -> Icons.Outlined.LightMode to strings.themeLight
                        Appearance.Dark -> Icons.Outlined.DarkMode to strings.themeDark
                    }
                    val selected = settings.appearance == mode
                    SettingRow(
                        icon = icon,
                        title = label,
                        modifier = Modifier.selectable(selected, role = Role.RadioButton) {
                            onSetTheme(settings.copy(appearance = mode))
                        },
                        trailing = { RadioButton(selected, onClick = null) },
                    )
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                ThemeSwitch(
                    icon = Icons.Outlined.Contrast,
                    title = strings.themeBlack,
                    subtitle = strings.themeBlackHint,
                    enabled = dark,
                    checked = settings.blackBackground,
                    onChange = { onSetTheme(settings.copy(blackBackground = it)) },
                )
            }

            SectionLabel(strings.themePalette)
            KCard(Modifier.fillMaxWidth()) {
                ThemeSwitch(
                    icon = Icons.Outlined.ColorLens,
                    title = strings.themeDynamic,
                    subtitle = if (supportsDynamicColor) strings.themeUseSystem else strings.themeUnavailable,
                    enabled = supportsDynamicColor,
                    checked = dynamic,
                    onChange = { onSetTheme(settings.copy(dynamicColor = it)) },
                )
            }
            Spacer(Modifier.height(12.dp))
            KCard(Modifier.fillMaxWidth()) {
                BoxWithConstraints(Modifier.fillMaxWidth().padding(16.dp)) {
                    val gap = 12.dp
                    val tileSize = ((maxWidth - gap * 3) / 4).coerceIn(48.dp, 72.dp)
                    val columns = if (maxWidth < 48.dp * 4 + gap * 3) 3 else 4
                    Column(
                        Modifier.fillMaxWidth().selectableGroup(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        ThemePreset.entries.chunked(columns).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                                row.forEach { preset ->
                                    ColorOption(
                                        preset = preset,
                                        selected = !dynamic && settings.preset == preset,
                                        modifier = Modifier.size(tileSize),
                                        onClick = { onSetTheme(settings.selectPreset(preset)) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeSwitch(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    SettingRow(
        icon = icon,
        title = title,
        subtitle = subtitle,
        enabled = enabled,
        modifier = Modifier.toggleable(checked, enabled, Role.Switch, onValueChange = onChange),
        trailing = { Switch(checked, onCheckedChange = null, enabled = enabled) },
    )
}

@Composable
private fun ColorOption(
    preset: ThemePreset,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val dark = LocalKScaleExtraColors.current.dark
    val colors = remember(preset) { preset.swatch() }
    val label = LocalStrings.current.themeColorName(preset)
    val shape = RoundedCornerShape(25)
    val accent = if (dark) colors.tone80 else colors.tone40
    val fill = accent.copy(
        alpha = when {
            selected -> if (dark) 0.20f else 0.10f
            dark -> 0.11f
            else -> 0.065f
        }
    )
    Box(
        modifier.clip(shape)
            .background(fill)
            .then(if (selected) Modifier.border(2.dp, accent, shape) else Modifier)
            .semantics { contentDescription = label }
            .selectable(selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxWidth(2f / 3f).aspectRatio(1f).clip(CircleShape)) {
            val quarter = Size(size.width / 2, size.height / 2)
            drawRect(colors.tone90)
            drawRect(colors.tone80, Offset(center.x, 0f), quarter)
            drawRect(colors.tone60, Offset(0f, center.y), quarter)
            drawRect(colors.tone40, center, quarter)
        }
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                modifier = Modifier.size(26.dp)
                    .background(colors.tone40, CircleShape)
                    .border(1.75.dp, Color.White, CircleShape)
                    .padding(5.dp),
                tint = Color.White,
            )
        }
    }
}

@Preview
@Composable
private fun ColorSettingsPreview() {
    KScaleTheme { ColorSettingsScreen(onSetTheme = {}, onBack = {}) }
}
