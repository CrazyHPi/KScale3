package xyz.crazyh.kscale3.domain

import kotlinx.serialization.Serializable

@Serializable
enum class Appearance {
    System, Light, Dark;

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        System -> systemDark
        Light -> false
        Dark -> true
    }
}

@Serializable
enum class ThemePreset {
    Green, Teal, Cyan, Blue, Indigo, Default, Orchid, Rose, Red, Orange, Amber
}

@Serializable
data class ThemeSettings(
    val appearance: Appearance = Appearance.System,
    val dynamicColor: Boolean = false,
    val preset: ThemePreset = ThemePreset.Default,
    val blackBackground: Boolean = false,
) {
    fun selectPreset(color: ThemePreset) = copy(preset = color, dynamicColor = false)
}
