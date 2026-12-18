package xyz.crazyh.kscale3.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.materialkolor.hct.Hct
import xyz.crazyh.kscale3.domain.Appearance
import xyz.crazyh.kscale3.domain.ThemePreset
import xyz.crazyh.kscale3.domain.ThemeSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThemeTest {
    @Test
    fun appearance_respectsExplicitModeAndSystemChanges() {
        for (dark in listOf(false, true)) {
            assertEquals(dark, Appearance.System.isDark(dark))
            assertTrue(Appearance.Dark.isDark(dark))
            assertFalse(Appearance.Light.isDark(dark))
        }
    }

    @Test
    fun defaultUsesMaterial3Colors() {
        val settings = ThemeSettings()
        assertEquals(ThemePreset.Default, settings.preset)
        assertEquals(Color(0xFF6750A4), settings.resolveColors(false, null).primary)
        assertEquals(darkColorScheme().primary, settings.resolveColors(true, null).primary)
    }

    @Test
    fun presetsMatchAnimekoOrder_andRemainDistinctInBothModes() {
        val expected = listOf(140, 175, 210, 245, 280, null, 315, 350, 35, 70, 105).map { hue ->
            hue?.let { Color(Hct.from(it.toDouble(), 40.0, 40.0).toInt()) }
        }
        assertEquals(expected, ThemePreset.entries.map { it.seedColor })
        assertEquals(ThemePreset.Default, ThemePreset.entries[5])
        for (dark in listOf(false, true)) {
            val colors = ThemePreset.entries.map { it.colorScheme(dark).primary }
            assertEquals(ThemePreset.entries.size, colors.distinct().size)
        }
    }

    @Test
    fun swatchesUseFourTonesAndMatchThePreset() {
        for (preset in ThemePreset.entries) {
            val colors = preset.swatch()
            val tones = listOf(colors.tone90, colors.tone80, colors.tone60, colors.tone40)
            assertTrue(tones.zipWithNext().all { (a, b) -> a.luminance() > b.luminance() })
            assertEquals(preset.seedColor ?: lightColorScheme().primary, colors.tone40)
        }
    }

    @Test
    fun blackOnlyAppliesInDarkMode_withSystemOrPresetColors() {
        val settings =
            ThemeSettings(dynamicColor = true, preset = ThemePreset.Teal, blackBackground = true)
        val system = darkColorScheme(primary = Color.Red)
        assertEquals(Color.Red, settings.resolveColors(true, system).primary)
        assertEquals(
            ThemePreset.Teal.colorScheme(true).primary,
            settings.resolveColors(true, null).primary
        )
        for (source in listOf(system, null)) {
            val colors = settings.resolveColors(true, source)
            assertEquals(Color.Black, colors.surface)
            assertEquals(Color.Black, colors.background)
        }
        assertEquals(
            lightColorScheme().surface,
            settings.resolveColors(false, lightColorScheme()).surface
        )
    }
}
