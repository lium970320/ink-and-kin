package com.inkandkin.lanchat.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class ThemePresetTest {

    private fun relativeLuminance(color: Color): Double {
        fun channel(v: Float): Double {
            val d = v.toDouble()
            return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val l1 = relativeLuminance(a)
        val l2 = relativeLuminance(b)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    @Test
    fun allThemePresetsRoundTripWireKeysAndMigrateLegacyKeys() {
        assertEquals(6, AppThemePreset.VIBRANT_PRESETS.size)
        assertEquals(AppThemePreset.DEFAULT, AppThemePreset.fromWireKey(null))
        assertEquals(AppThemePreset.DEFAULT, AppThemePreset.fromWireKey("unknown_key"))
        AppThemePreset.entries.forEach { preset ->
            assertEquals(preset, AppThemePreset.fromWireKey(preset.wireKey))
            assertEquals(preset, AppThemePreset.fromWireKey(preset.wireKey.uppercase()))
        }
        // 旧版单色主题键自动迁移至对应新版多色主题，不丢失偏好
        assertEquals(AppThemePreset.DOPAMINE_POP, AppThemePreset.fromWireKey("peach_soda"))
        assertEquals(AppThemePreset.COASTAL_LEMON, AppThemePreset.fromWireKey("sky_sea_salt"))
        assertEquals(AppThemePreset.CAMPUS_JOURNAL, AppThemePreset.fromWireKey("mint_matcha"))
        assertEquals(AppThemePreset.MEMPHIS_BERRY, AppThemePreset.fromWireKey("berry_taro"))
        assertEquals(AppThemePreset.SUNSET_CLOUDS, AppThemePreset.fromWireKey("citrus_sun"))
        assertEquals(AppThemePreset.SPRING_PICNIC, AppThemePreset.fromWireKey("sakura_milk"))

        ThemeAppearanceMode.entries.forEach { mode ->
            assertEquals(mode, ThemeAppearanceMode.fromWireKey(mode.wireKey))
        }
        assertEquals(ThemeAppearanceMode.SYSTEM, ThemeAppearanceMode.fromWireKey("bad"))
    }

    @Test
    fun vibrantThemesHaveUniquePatternsMultiColorAccentsAndReadableContrast() {
        val vibrantPatterns = mutableSetOf<ThemeCanvasPattern>()
        val bubblePairs = mutableSetOf<Pair<Color, Color>>()

        AppThemePreset.entries.forEach { preset ->
            listOf(false, true).forEach { dark ->
                val p = resolveExtendedPalette(preset, dark)
                if (!dark) {
                    bubblePairs += p.userBubbleBg to p.userBubbleEnd
                    if (preset.isVibrant) {
                        vibrantPatterns += p.canvasPattern
                        // 多色青春主题拒绝单色换皮：发送按钮与用户气泡必须使用独立撞色，且带多色装饰丝带
                        assertNotEquals("${preset.name} send button must contrast with user bubble", p.userBubbleBg, p.sendButtonStart)
                        assertTrue("${preset.name} must define multi-color ribbon", p.ribbonColors.size >= 3)
                    }
                }
                val userStartRatio = contrastRatio(p.userBubbleText, p.userBubbleBg)
                val userEndRatio = contrastRatio(p.userBubbleText, p.userBubbleEnd)
                val sendStartRatio = contrastRatio(p.sendButtonContent, p.sendButtonStart)
                val assistantRatio = contrastRatio(p.assistantBubbleText, p.assistantBubbleBg)
                assertTrue("${preset.name} dark=$dark user start contrast too low: $userStartRatio", userStartRatio >= 3.8)
                assertTrue("${preset.name} dark=$dark user end contrast too low: $userEndRatio", userEndRatio >= 3.8)
                assertTrue("${preset.name} dark=$dark send button contrast too low: $sendStartRatio", sendStartRatio >= 3.5)
                assertTrue("${preset.name} dark=$dark assistant contrast too low: $assistantRatio", assistantRatio >= 8.0)
            }
        }
        // 6 套活泼主题必须各自拥有独立背景装饰图案，绝不重复
        assertEquals(AppThemePreset.VIBRANT_PRESETS.size, vibrantPatterns.size)
        assertEquals(AppThemePreset.entries.size, bubblePairs.size)
    }
}
