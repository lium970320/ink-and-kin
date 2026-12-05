package com.inkandkin.lanchat.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

enum class ThemeCanvasPattern {
    SODA_BUBBLES,
    JOURNAL_GRID,
    COASTAL_WAVES,
    MEMPHIS_POP,
    SPRING_PETALS,
    SUNSET_CLOUDS,
    NONE
}

@Immutable
data class InkAndKinExtendedPalette(
    val pageBg: Color,
    val barBg: Color,
    val cardBg: Color,
    val cardBorder: Color,
    val userBubbleBg: Color,
    val userBubbleEnd: Color,
    val userBubbleText: Color,
    val assistantBubbleBg: Color,
    val assistantBubbleBorder: Color,
    val assistantBubbleText: Color,
    val scenePaperBg: Color,
    val sceneAccentLine: Color,
    val narrationText: Color,
    val subtleText: Color,
    val onlineDot: Color,
    val warningDot: Color,
    val chipBg: Color,
    val chipContent: Color,
    val canvasTopGlow: Color,
    val canvasBottomTint: Color,
    // 多色青春碰撞专属设计令牌
    val sendButtonStart: Color,
    val sendButtonEnd: Color,
    val sendButtonContent: Color,
    val speakerNameColor: Color,
    val accentSecondary: Color,
    val ribbonColors: List<Color>,
    val canvasPattern: ThemeCanvasPattern,
    val patternColorA: Color,
    val patternColorB: Color,
    val patternColorC: Color,
    val bubbleCornerDp: Int = 20,
    val bubbleTailDp: Int = 6,
    val assistantBorderWidthDp: Float = 0.85f
)

enum class ThemeAppearanceMode(
    val wireKey: String,
    val label: String
) {
    SYSTEM("system", "跟随系统"),
    LIGHT("light", "浅色"),
    DARK("dark", "深色");

    companion object {
        fun fromWireKey(raw: String?): ThemeAppearanceMode {
            return entries.firstOrNull { it.wireKey.equals(raw?.trim(), ignoreCase = true) } ?: SYSTEM
        }
    }
}

enum class AppThemePreset(
    val wireKey: String,
    val displayName: String,
    val tagline: String,
    val isVibrant: Boolean,
    val swatchColors: List<Color>
) {
    DOPAMINE_POP(
        wireKey = "dopamine_pop",
        displayName = "多巴胺汽水",
        tagline = "电光蓝 × 珊瑚橘 × 薄荷冒泡",
        isVibrant = true,
        swatchColors = listOf(Color(0xFF1E6CE8), Color(0xFFEC5346), Color(0xFF18A979), Color(0xFFF6C43D))
    ),
    CAMPUS_JOURNAL(
        wireKey = "campus_journal",
        displayName = "青春手账本",
        tagline = "抹茶贴纸 × 焦糖橘 × 网格纸",
        isVibrant = true,
        swatchColors = listOf(Color(0xFF148A5E), Color(0xFFDF6B16), Color(0xFF287EE0), Color(0xFFF3CA4C))
    ),
    COASTAL_LEMON(
        wireKey = "coastal_lemon",
        displayName = "海风柠檬茶",
        tagline = "松石海蓝 × 冰柠黄 × 珊瑚浪",
        isVibrant = true,
        swatchColors = listOf(Color(0xFF0E82B3), Color(0xFFDC820A), Color(0xFFEB6858), Color(0xFF149E9C))
    ),
    MEMPHIS_BERRY(
        wireKey = "memphis_berry",
        displayName = "莓果孟菲斯",
        tagline = "树莓紫 × 薄荷青 × 潮玩几何",
        isVibrant = true,
        swatchColors = listOf(Color(0xFFC93778), Color(0xFF0F9174), Color(0xFF774AD9), Color(0xFFF0B429))
    ),
    SPRING_PICNIC(
        wireKey = "spring_picnic",
        displayName = "春日野餐",
        tagline = "草莓红 × 青草绿 × 奶油花瓣",
        isVibrant = true,
        swatchColors = listOf(Color(0xFFD64052), Color(0xFF1C8E52), Color(0xFFE5A424), Color(0xFFF27C6B))
    ),
    SUNSET_CLOUDS(
        wireKey = "sunset_clouds",
        displayName = "晴日彩云",
        tagline = "晚霞橙粉 × 晴空蓝紫 × 流云",
        isVibrant = true,
        swatchColors = listOf(Color(0xFFD15B12), Color(0xFF4757DE), Color(0xFFD13C62), Color(0xFF4AA3F0))
    ),
    WARM_PAPER(
        wireKey = "warm_paper",
        displayName = "经典素纸",
        tagline = "原版温润宣纸 · 沉静典雅",
        isVibrant = false,
        swatchColors = listOf(Color(0xFF453B33), Color(0xFFB89272), Color(0xFFEDE4D9))
    );

    companion object {
        val DEFAULT = DOPAMINE_POP
        val VIBRANT_PRESETS: List<AppThemePreset> = entries.filter { it.isVibrant }

        fun fromWireKey(raw: String?): AppThemePreset {
            val key = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.wireKey == key } ?: when (key) {
                "peach_soda" -> DOPAMINE_POP
                "sky_sea_salt" -> COASTAL_LEMON
                "mint_matcha" -> CAMPUS_JOURNAL
                "berry_taro" -> MEMPHIS_BERRY
                "citrus_sun" -> SUNSET_CLOUDS
                "sakura_milk" -> SPRING_PICNIC
                else -> DEFAULT
            }
        }
    }
}

private data class ThemeSpec(
    val lightPalette: InkAndKinExtendedPalette,
    val darkPalette: InkAndKinExtendedPalette,
    val lightColors: ColorScheme,
    val darkColors: ColorScheme
)

// 1. 多巴胺汽水：电光晴蓝气泡 × 珊瑚橘红发送钮与姓名 × 鹅黄旁白便签 + 薄荷绿胶囊 × 冒泡画布
private val DopaminePopSpec = ThemeSpec(
    lightPalette = InkAndKinExtendedPalette(
        pageBg = Color(0xFFFFFCF6),
        barBg = Color(0xFFFFFFFF),
        cardBg = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFE6ECF7),
        userBubbleBg = Color(0xFF1E6EE8),
        userBubbleEnd = Color(0xFF2855D8),
        userBubbleText = Color(0xFFFFFFFF),
        assistantBubbleBg = Color(0xFFFFFFFF),
        assistantBubbleBorder = Color(0xFFFFC9B8),
        assistantBubbleText = Color(0xFF1B2336),
        scenePaperBg = Color(0xFFFFF6D6),
        sceneAccentLine = Color(0xFF18AD7D),
        narrationText = Color(0xFF5A4E33),
        subtleText = Color(0xFF707E96),
        onlineDot = Color(0xFF18AD7D),
        warningDot = Color(0xFFEC8D1C),
        chipBg = Color(0xFFDDF7EC),
        chipContent = Color(0xFF0E7051),
        canvasTopGlow = Color(0xFFEBF4FF),
        canvasBottomTint = Color(0xFFFFF4EE),
        sendButtonStart = Color(0xFFEC5346),
        sendButtonEnd = Color(0xFFDF3E5C),
        sendButtonContent = Color(0xFFFFFFFF),
        speakerNameColor = Color(0xFFD6443A),
        accentSecondary = Color(0xFF16A073),
        ribbonColors = listOf(Color(0xFFFF6A5B), Color(0xFFFFC845), Color(0xFF2F86FF), Color(0xFF26C48E)),
        canvasPattern = ThemeCanvasPattern.SODA_BUBBLES,
        patternColorA = Color(0xFF3E95FF),
        patternColorB = Color(0xFFFF7A6B),
        patternColorC = Color(0xFFFFC93C),
        bubbleCornerDp = 21,
        bubbleTailDp = 6,
        assistantBorderWidthDp = 1.1f
    ),
    darkPalette = InkAndKinExtendedPalette(
        pageBg = Color(0xFF101522),
        barBg = Color(0xFF161D2E),
        cardBg = Color(0xFF1B2438),
        cardBorder = Color(0xFF2B3957),
        userBubbleBg = Color(0xFF2263CC),
        userBubbleEnd = Color(0xFF354EC2),
        userBubbleText = Color(0xFFF6FAFF),
        assistantBubbleBg = Color(0xFF1A2234),
        assistantBubbleBorder = Color(0xFF663839),
        assistantBubbleText = Color(0xFFF0F4FC),
        scenePaperBg = Color(0xFF242219),
        sceneAccentLine = Color(0xFF3DD6A0),
        narrationText = Color(0xFFD4C7A5),
        subtleText = Color(0xFF8C9BB8),
        onlineDot = Color(0xFF3DD6A0),
        warningDot = Color(0xFFF5B24C),
        chipBg = Color(0xFF17362E),
        chipContent = Color(0xFF9DF0CF),
        canvasTopGlow = Color(0xFF15223D),
        canvasBottomTint = Color(0xFF221622),
        sendButtonStart = Color(0xFFD94A40),
        sendButtonEnd = Color(0xFFC43356),
        sendButtonContent = Color(0xFFFFFFFF),
        speakerNameColor = Color(0xFFFF8F82),
        accentSecondary = Color(0xFF47D9A6),
        ribbonColors = listOf(Color(0xFFFF7A6B), Color(0xFFFFCE54), Color(0xFF5EA6FF), Color(0xFF47D9A6)),
        canvasPattern = ThemeCanvasPattern.SODA_BUBBLES,
        patternColorA = Color(0xFF5FA6FF),
        patternColorB = Color(0xFFFF877A),
        patternColorC = Color(0xFFFFD15C),
        bubbleCornerDp = 21,
        bubbleTailDp = 6,
        assistantBorderWidthDp = 1.1f
    ),
    lightColors = lightColorScheme(
        primary = Color(0xFF1E6EE8),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDCEBFF),
        onPrimaryContainer = Color(0xFF0A2E66),
        secondary = Color(0xFFEC5346),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFE2DE),
        onSecondaryContainer = Color(0xFF5E1611),
        background = Color(0xFFFFFCF6),
        onBackground = Color(0xFF1B2336),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF1B2336),
        surfaceVariant = Color(0xFFF2F5FC),
        onSurfaceVariant = Color(0xFF5C6B85),
        outline = Color(0xFFC8D5EA),
        outlineVariant = Color(0xFFE6ECF7),
        error = Color(0xFFC8372D),
        onError = Color(0xFFFFFFFF)
    ),
    darkColors = darkColorScheme(
        primary = Color(0xFF69AEFF),
        onPrimary = Color(0xFF072854),
        primaryContainer = Color(0xFF194480),
        onPrimaryContainer = Color(0xFFDCEBFF),
        secondary = Color(0xFFFF8B7F),
        onSecondary = Color(0xFF4F130D),
        secondaryContainer = Color(0xFF662420),
        onSecondaryContainer = Color(0xFFFFE0DC),
        background = Color(0xFF101522),
        onBackground = Color(0xFFF0F4FC),
        surface = Color(0xFF1A2234),
        onSurface = Color(0xFFF0F4FC),
        surfaceVariant = Color(0xFF232E45),
        onSurfaceVariant = Color(0xFFA2B0CC),
        outline = Color(0xFF3A4B6E),
        outlineVariant = Color(0xFF283550),
        error = Color(0xFFFF7B70),
        onError = Color(0xFF3D0C08)
    )
)

// 2. 青春手账本：抹茶绿利落贴纸气泡 × 焦糖橘发送钮与姓名 × 鹅黄便利贴旁白 + 天蓝贴纸胶囊 × 手账网格纸
private val CampusJournalSpec = ThemeSpec(
    lightPalette = InkAndKinExtendedPalette(
        pageBg = Color(0xFFFCFBF3),
        barBg = Color(0xFFFFFEF9),
        cardBg = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFE4DEC8),
        userBubbleBg = Color(0xFF158A5F),
        userBubbleEnd = Color(0xFF208448),
        userBubbleText = Color(0xFFFFFFFF),
        assistantBubbleBg = Color(0xFFFFFFFF),
        assistantBubbleBorder = Color(0xFFE8C696),
        assistantBubbleText = Color(0xFF23291F),
        scenePaperBg = Color(0xFFFFF3C4),
        sceneAccentLine = Color(0xFF2B82E0),
        narrationText = Color(0xFF5D5333),
        subtleText = Color(0xFF6F7663),
        onlineDot = Color(0xFF1FA66D),
        warningDot = Color(0xFFE08319),
        chipBg = Color(0xFFDFEEFF),
        chipContent = Color(0xFF1755A6),
        canvasTopGlow = Color(0xFFF4FBF2),
        canvasBottomTint = Color(0xFFFFF8E8),
        sendButtonStart = Color(0xFFC95B0E),
        sendButtonEnd = Color(0xFFC94420),
        sendButtonContent = Color(0xFFFFFFFF),
        speakerNameColor = Color(0xFFC45B0E),
        accentSecondary = Color(0xFF2478D6),
        ribbonColors = listOf(Color(0xFF20A46E), Color(0xFFF4B63D), Color(0xFFEC7628), Color(0xFF3891F0)),
        canvasPattern = ThemeCanvasPattern.JOURNAL_GRID,
        patternColorA = Color(0xFF5BA4CF),
        patternColorB = Color(0xFFF2AE3D),
        patternColorC = Color(0xFF34B37A),
        bubbleCornerDp = 14,
        bubbleTailDp = 3,
        assistantBorderWidthDp = 1.25f
    ),
    darkPalette = InkAndKinExtendedPalette(
        pageBg = Color(0xFF121815),
        barBg = Color(0xFF18201C),
        cardBg = Color(0xFF1E2923),
        cardBorder = Color(0xFF304237),
        userBubbleBg = Color(0xFF197A54),
        userBubbleEnd = Color(0xFF267843),
        userBubbleText = Color(0xFFF4FCF7),
        assistantBubbleBg = Color(0xFF1D2621),
        assistantBubbleBorder = Color(0xFF5E4A2E),
        assistantBubbleText = Color(0xFFEDF3EC),
        scenePaperBg = Color(0xFF2A2618),
        sceneAccentLine = Color(0xFF63B3FF),
        narrationText = Color(0xFFD6C99E),
        subtleText = Color(0xFF8FA394),
        onlineDot = Color(0xFF4CD49A),
        warningDot = Color(0xFFF5AA42),
        chipBg = Color(0xFF1B324D),
        chipContent = Color(0xFFB3DAFF),
        canvasTopGlow = Color(0xFF15251E),
        canvasBottomTint = Color(0xFF201C14),
        sendButtonStart = Color(0xFFC75E14),
        sendButtonEnd = Color(0xFFBD4726),
        sendButtonContent = Color(0xFFFFFFFF),
        speakerNameColor = Color(0xFFFFB266),
        accentSecondary = Color(0xFF66B5FF),
        ribbonColors = listOf(Color(0xFF3EC98E), Color(0xFFF7C95C), Color(0xFFF28B44), Color(0xFF63B3FF)),
        canvasPattern = ThemeCanvasPattern.JOURNAL_GRID,
        patternColorA = Color(0xFF66B3DF),
        patternColorB = Color(0xFFF5BC53),
        patternColorC = Color(0xFF4CD49A),
        bubbleCornerDp = 14,
        bubbleTailDp = 3,
        assistantBorderWidthDp = 1.25f
    ),
    lightColors = lightColorScheme(
        primary = Color(0xFF158A5F),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD2F3E3),
        onPrimaryContainer = Color(0xFF093B28),
        secondary = Color(0xFFDE6A16),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFE6CE),
        onSecondaryContainer = Color(0xFF542505),
        background = Color(0xFFFCFBF3),
        onBackground = Color(0xFF23291F),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF23291F),
        surfaceVariant = Color(0xFFF3F1E4),
        onSurfaceVariant = Color(0xFF5B6350),
        outline = Color(0xFFD3CCB4),
        outlineVariant = Color(0xFFE7E2CE),
        error = Color(0xFFC8372D),
        onError = Color(0xFFFFFFFF)
    ),
    darkColors = darkColorScheme(
        primary = Color(0xFF56D6A2),
        onPrimary = Color(0xFF073623),
        primaryContainer = Color(0xFF16573D),
        onPrimaryContainer = Color(0xFFD2F7E6),
        secondary = Color(0xFFFFB36B),
        onSecondary = Color(0xFF472004),
        secondaryContainer = Color(0xFF633210),
        onSecondaryContainer = Color(0xFFFFE6CC),
        background = Color(0xFF121815),
        onBackground = Color(0xFFEDF3EC),
        surface = Color(0xFF1D2621),
        onSurface = Color(0xFFEDF3EC),
        surfaceVariant = Color(0xFF26332C),
        onSurfaceVariant = Color(0xFFA2B5A7),
        outline = Color(0xFF3E5447),
        outlineVariant = Color(0xFF2B3B31),
        error = Color(0xFFFF7B70),
        onError = Color(0xFF3D0C08)
    )
)

// 3. 海风柠檬茶：松石海蓝气泡 × 向日葵金黄橙发送钮与姓名 × 冰柠浅黄旁白 + 蜜桃珊瑚胶囊 × 海浪星芒
private val CoastalLemonSpec = ThemeSpec(
    lightPalette = InkAndKinExtendedPalette(
        pageBg = Color(0xFFF3FAFF),
        barBg = Color(0xFFFBFEFF),
        cardBg = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFD4EAF7),
        userBubbleBg = Color(0xFF0E7DB0),
        userBubbleEnd = Color(0xFF0B8A8C),
        userBubbleText = Color(0xFFFFFFFF),
        assistantBubbleBg = Color(0xFFFFFFFF),
        assistantBubbleBorder = Color(0xFFF4DC8C),
        assistantBubbleText = Color(0xFF142736),
        scenePaperBg = Color(0xFFFFF8D9),
        sceneAccentLine = Color(0xFF1294B8),
        narrationText = Color(0xFF5E532E),
        subtleText = Color(0xFF5E7E94),
        onlineDot = Color(0xFF17A57E),
        warningDot = Color(0xFFE08B14),
        chipBg = Color(0xFFFFE5DC),
        chipContent = Color(0xFFB33E2D),
        canvasTopGlow = Color(0xFFDCF2FF),
        canvasBottomTint = Color(0xFFFFFAEA),
        sendButtonStart = Color(0xFFBA6604),
        sendButtonEnd = Color(0xFFCA4B20),
        sendButtonContent = Color(0xFFFFFFFF),
        speakerNameColor = Color(0xFFB86A06),
        accentSecondary = Color(0xFFE35D4B),
        ribbonColors = listOf(Color(0xFF1294C9), Color(0xFF24B8B0), Color(0xFFF5C138), Color(0xFFFF7A66)),
        canvasPattern = ThemeCanvasPattern.COASTAL_WAVES,
        patternColorA = Color(0xFF2DA7DE),
        patternColorB = Color(0xFFF5BC2E),
        patternColorC = Color(0xFFFF826E),
        bubbleCornerDp = 22,
        bubbleTailDp = 7,
        assistantBorderWidthDp = 1.1f
    ),
    darkPalette = InkAndKinExtendedPalette(
        pageBg = Color(0xFF0C1622),
        barBg = Color(0xFF122030),
        cardBg = Color(0xFF18293D),
        cardBorder = Color(0xFF27405C),
        userBubbleBg = Color(0xFF126E9C),
        userBubbleEnd = Color(0xFF117B7D),
        userBubbleText = Color(0xFFF4FBFF),
        assistantBubbleBg = Color(0xFF162638),
        assistantBubbleBorder = Color(0xFF594D28),
        assistantBubbleText = Color(0xFFEAF4FC),
        scenePaperBg = Color(0xFF242317),
        sceneAccentLine = Color(0xFF4CC9EB),
        narrationText = Color(0xFFD6CCA2),
        subtleText = Color(0xFF83A1B8),
        onlineDot = Color(0xFF45D4A8),
        warningDot = Color(0xFFF5B442),
        chipBg = Color(0xFF3E2322),
        chipContent = Color(0xFFFFBEB5),
        canvasTopGlow = Color(0xFF102A42),
        canvasBottomTint = Color(0xFF1F1D14),
        sendButtonStart = Color(0xFFC46F0C),
        sendButtonEnd = Color(0xFFC74A24),
        sendButtonContent = Color(0xFFFFFFFF),
        speakerNameColor = Color(0xFFFFCA62),
        accentSecondary = Color(0xFFFF8F7D),
        ribbonColors = listOf(Color(0xFF3BB5EB), Color(0xFF3CD4CA), Color(0xFFF7CA54), Color(0xFFFF8B78)),
        canvasPattern = ThemeCanvasPattern.COASTAL_WAVES,
        patternColorA = Color(0xFF4AC0F0),
        patternColorB = Color(0xFFF7CB54),
        patternColorC = Color(0xFFFF9382),
        bubbleCornerDp = 22,
        bubbleTailDp = 7,
        assistantBorderWidthDp = 1.1f
    ),
    lightColors = lightColorScheme(
        primary = Color(0xFF0E7DB0),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD2EEFC),
        onPrimaryContainer = Color(0xFF06324A),
        secondary = Color(0xFFD67B0A),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFECC4),
        onSecondaryContainer = Color(0xFF4A2A02),
        background = Color(0xFFF3FAFF),
        onBackground = Color(0xFF142736),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF142736),
        surfaceVariant = Color(0xFFE4F2FA),
        onSurfaceVariant = Color(0xFF4B6B80),
        outline = Color(0xFFB5D6E8),
        outlineVariant = Color(0xFFD6EAF5),
        error = Color(0xFFC8372D),
        onError = Color(0xFFFFFFFF)
    ),
    darkColors = darkColorScheme(
        primary = Color(0xFF56C4F5),
        onPrimary = Color(0xFF042D42),
        primaryContainer = Color(0xFF124F6E),
        onPrimaryContainer = Color(0xFFD4F1FF),
        secondary = Color(0xFFFFCA62),
        onSecondary = Color(0xFF422702),
        secondaryContainer = Color(0xFF5E3B0C),
        onSecondaryContainer = Color(0xFFFFEFC9),
        background = Color(0xFF0C1622),
        onBackground = Color(0xFFEAF4FC),
        surface = Color(0xFF162638),
        onSurface = Color(0xFFEAF4FC),
        surfaceVariant = Color(0xFF1F344C),
        onSurfaceVariant = Color(0xFF9BB6CB),
        outline = Color(0xFF355270),
        outlineVariant = Color(0xFF243A52),
        error = Color(0xFFFF7B70),
        onError = Color(0xFF3D0C08)
    )
)

// 4. 莓果孟菲斯：树莓紫罗兰气泡 × 活力薄荷青发送钮/姓名/彩边 × 香芋旁白 + 柠檬黄胶囊 × 孟菲斯潮玩几何
private val MemphisBerrySpec = ThemeSpec(
    lightPalette = InkAndKinExtendedPalette(
        pageBg = Color(0xFFFFF8FC),
        barBg = Color(0xFFFFFFFF),
        cardBg = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFEBD9F2),
        userBubbleBg = Color(0xFFC93778),
        userBubbleEnd = Color(0xFF7248D6),
        userBubbleText = Color(0xFFFFFFFF),
        assistantBubbleBg = Color(0xFFFFFFFF),
        assistantBubbleBorder = Color(0xFF6DD4BA),
        assistantBubbleText = Color(0xFF231933),
        scenePaperBg = Color(0xFFF0E7FF),
        sceneAccentLine = Color(0xFFE59A12),
        narrationText = Color(0xFF5A497A),
        subtleText = Color(0xFF7E6D96),
        onlineDot = Color(0xFF10A382),
        warningDot = Color(0xFFE59A12),
        chipBg = Color(0xFFFFF0C2),
        chipContent = Color(0xFF8C5306),
        canvasTopGlow = Color(0xFFFFE8F4),
        canvasBottomTint = Color(0xFFE8FBF5),
        sendButtonStart = Color(0xFF0E8E72),
        sendButtonEnd = Color(0xFF10859E),
        sendButtonContent = Color(0xFFFFFFFF),
        speakerNameColor = Color(0xFF0C7D65),
        accentSecondary = Color(0xFF0E8E72),
        ribbonColors = listOf(Color(0xFFE0488D), Color(0xFF8358EA), Color(0xFF1CC29B), Color(0xFFF7C33B)),
        canvasPattern = ThemeCanvasPattern.MEMPHIS_POP,
        patternColorA = Color(0xFFE35A9C),
        patternColorB = Color(0xFF1DC49C),
        patternColorC = Color(0xFFF5BD2E),
        bubbleCornerDp = 18,
        bubbleTailDp = 5,
        assistantBorderWidthDp = 1.3f
    ),
    darkPalette = InkAndKinExtendedPalette(
        pageBg = Color(0xFF151021),
        barBg = Color(0xFF1D162D),
        cardBg = Color(0xFF251D38),
        cardBorder = Color(0xFF392D54),
        userBubbleBg = Color(0xFFB5326C),
        userBubbleEnd = Color(0xFF653EC2),
        userBubbleText = Color(0xFFFFF6FA),
        assistantBubbleBg = Color(0xFF221B33),
        assistantBubbleBorder = Color(0xFF256B5B),
        assistantBubbleText = Color(0xFFF3ECFA),
        scenePaperBg = Color(0xFF261E3B),
        sceneAccentLine = Color(0xFFF7C248),
        narrationText = Color(0xFFC2B2DF),
        subtleText = Color(0xFF998AB5),
        onlineDot = Color(0xFF42DBA8),
        warningDot = Color(0xFFF7C248),
        chipBg = Color(0xFF3B3019),
        chipContent = Color(0xFFFFDF91),
        canvasTopGlow = Color(0xFF2B1530),
        canvasBottomTint = Color(0xFF112624),
        sendButtonStart = Color(0xFF128068),
        sendButtonEnd = Color(0xFF12758C),
        sendButtonContent = Color(0xFFFFFFFF),
        speakerNameColor = Color(0xFF5EE3BE),
        accentSecondary = Color(0xFF47DBB2),
        ribbonColors = listOf(Color(0xFFFF6EB0), Color(0xFFA682FF), Color(0xFF42DBA8), Color(0xFFFAD05A)),
        canvasPattern = ThemeCanvasPattern.MEMPHIS_POP,
        patternColorA = Color(0xFFFF75B5),
        patternColorB = Color(0xFF47DBB2),
        patternColorC = Color(0xFFFAD05A),
        bubbleCornerDp = 18,
        bubbleTailDp = 5,
        assistantBorderWidthDp = 1.3f
    ),
    lightColors = lightColorScheme(
        primary = Color(0xFFC93778),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDCEE),
        onPrimaryContainer = Color(0xFF570D30),
        secondary = Color(0xFF0E8E72),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD0F5EB),
        onSecondaryContainer = Color(0xFF063B2F),
        background = Color(0xFFFFF8FC),
        onBackground = Color(0xFF231933),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF231933),
        surfaceVariant = Color(0xFFF3EBF8),
        onSurfaceVariant = Color(0xFF695880),
        outline = Color(0xFFD6C2E6),
        outlineVariant = Color(0xFFEADCF2),
        error = Color(0xFFC8372D),
        onError = Color(0xFFFFFFFF)
    ),
    darkColors = darkColorScheme(
        primary = Color(0xFFFF7BB5),
        onPrimary = Color(0xFF4A0A28),
        primaryContainer = Color(0xFF6E1C44),
        onPrimaryContainer = Color(0xFFFFDCEE),
        secondary = Color(0xFF5EE3BE),
        onSecondary = Color(0xFF05382B),
        secondaryContainer = Color(0xFF135444),
        onSecondaryContainer = Color(0xFFD2FAF0),
        background = Color(0xFF151021),
        onBackground = Color(0xFFF3ECFA),
        surface = Color(0xFF221B33),
        onSurface = Color(0xFFF3ECFA),
        surfaceVariant = Color(0xFF2D2442),
        onSurfaceVariant = Color(0xFFBBAAD4),
        outline = Color(0xFF4E3F6B),
        outlineVariant = Color(0xFF362B4C),
        error = Color(0xFFFF7B70),
        onError = Color(0xFF3D0C08)
    )
)

// 5. 春日野餐：草莓红→甜橙气泡 × 青草绿发送钮/姓名/嫩绿边 × 青草乳绿旁白 + 奶油黄胶囊 × 飘落花瓣
private val SpringPicnicSpec = ThemeSpec(
    lightPalette = InkAndKinExtendedPalette(
        pageBg = Color(0xFFFFFBF3),
        barBg = Color(0xFFFFFEF9),
        cardBg = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFEAE2CE),
        userBubbleBg = Color(0xFFD64052),
        userBubbleEnd = Color(0xFFC95524),
        userBubbleText = Color(0xFFFFFFFF),
        assistantBubbleBg = Color(0xFFFFFFFF),
        assistantBubbleBorder = Color(0xFFB4E3BE),
        assistantBubbleText = Color(0xFF23261B),
        scenePaperBg = Color(0xFFE8F8EC),
        sceneAccentLine = Color(0xFFDF4D5E),
        narrationText = Color(0xFF45664E),
        subtleText = Color(0xFF7B7662),
        onlineDot = Color(0xFF1C9E5B),
        warningDot = Color(0xFFE08C1B),
        chipBg = Color(0xFFFFEFC2),
        chipContent = Color(0xFF8F540A),
        canvasTopGlow = Color(0xFFFFECEE),
        canvasBottomTint = Color(0xFFEBF9ED),
        sendButtonStart = Color(0xFF1A8C50),
        sendButtonEnd = Color(0xFF2F9640),
        sendButtonContent = Color(0xFFFFFFFF),
        speakerNameColor = Color(0xFF177D47),
        accentSecondary = Color(0xFF1A8C50),
        ribbonColors = listOf(Color(0xFFEB5768), Color(0xFFFF9654), Color(0xFFF5C947), Color(0xFF32B26B)),
        canvasPattern = ThemeCanvasPattern.SPRING_PETALS,
        patternColorA = Color(0xFFFF7A8F),
        patternColorB = Color(0xFF4CC77A),
        patternColorC = Color(0xFFF7C644),
        bubbleCornerDp = 21,
        bubbleTailDp = 6,
        assistantBorderWidthDp = 1.1f
    ),
    darkPalette = InkAndKinExtendedPalette(
        pageBg = Color(0xFF141A15),
        barBg = Color(0xFF1A221C),
        cardBg = Color(0xFF212B23),
        cardBorder = Color(0xFF324235),
        userBubbleBg = Color(0xFFC23A4B),
        userBubbleEnd = Color(0xFFB54920),
        userBubbleText = Color(0xFFFFF7F6),
        assistantBubbleBg = Color(0xFF1E2921),
        assistantBubbleBorder = Color(0xFF355C40),
        assistantBubbleText = Color(0xFFF2F5ED),
        scenePaperBg = Color(0xFF19291E),
        sceneAccentLine = Color(0xFFFF7D8D),
        narrationText = Color(0xFFA8C7B0),
        subtleText = Color(0xFF94A392),
        onlineDot = Color(0xFF4CD68A),
        warningDot = Color(0xFFF5B64C),
        chipBg = Color(0xFF382F19),
        chipContent = Color(0xFFFFDE94),
        canvasTopGlow = Color(0xFF29191E),
        canvasBottomTint = Color(0xFF14261B),
        sendButtonStart = Color(0xFF1C7E49),
        sendButtonEnd = Color(0xFF2E853B),
        sendButtonContent = Color(0xFFFFFFFF),
        speakerNameColor = Color(0xFF68DF9A),
        accentSecondary = Color(0xFF56D68B),
        ribbonColors = listOf(Color(0xFFFF7A8C), Color(0xFFFFAA6B), Color(0xFFF7D060), Color(0xFF56D68B)),
        canvasPattern = ThemeCanvasPattern.SPRING_PETALS,
        patternColorA = Color(0xFFFF8C9F),
        patternColorB = Color(0xFF5FD68E),
        patternColorC = Color(0xFFFAD366),
        bubbleCornerDp = 21,
        bubbleTailDp = 6,
        assistantBorderWidthDp = 1.1f
    ),
    lightColors = lightColorScheme(
        primary = Color(0xFFD64052),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDDE1),
        onPrimaryContainer = Color(0xFF5C0F1A),
        secondary = Color(0xFF1A8C50),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD4F5E0),
        onSecondaryContainer = Color(0xFF083B20),
        background = Color(0xFFFFFBF3),
        onBackground = Color(0xFF23261B),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF23261B),
        surfaceVariant = Color(0xFFF5F0E3),
        onSurfaceVariant = Color(0xFF696452),
        outline = Color(0xFFD8D0BA),
        outlineVariant = Color(0xFFEBE4D2),
        error = Color(0xFFC8372D),
        onError = Color(0xFFFFFFFF)
    ),
    darkColors = darkColorScheme(
        primary = Color(0xFFFF8090),
        onPrimary = Color(0xFF4F0B15),
        primaryContainer = Color(0xFF731E2A),
        onPrimaryContainer = Color(0xFFFFDDE2),
        secondary = Color(0xFF68DF9A),
        onSecondary = Color(0xFF07381D),
        secondaryContainer = Color(0xFF185432),
        onSecondaryContainer = Color(0xFFD6FAE3),
        background = Color(0xFF141A15),
        onBackground = Color(0xFFF2F5ED),
        surface = Color(0xFF1E2921),
        onSurface = Color(0xFFF2F5ED),
        surfaceVariant = Color(0xFF28362C),
        onSurfaceVariant = Color(0xFFAEBAAA),
        outline = Color(0xFF425747),
        outlineVariant = Color(0xFF2D3D31),
        error = Color(0xFFFF7B70),
        onError = Color(0xFF3D0C08)
    )
)

// 6. 晴日彩云：晚霞金橘→绯红气泡 × 晴空紫蓝发送钮与姓名 × 晴空云蓝旁白 + 粉霞胶囊 × 双色晚霞流云
private val SunsetCloudsSpec = ThemeSpec(
    lightPalette = InkAndKinExtendedPalette(
        pageBg = Color(0xFFFFF8F3),
        barBg = Color(0xFFFFFDFB),
        cardBg = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFE4E6F5),
        userBubbleBg = Color(0xFFCC5A0E),
        userBubbleEnd = Color(0xFFC93758),
        userBubbleText = Color(0xFFFFFFFF),
        assistantBubbleBg = Color(0xFFFFFFFF),
        assistantBubbleBorder = Color(0xFFC7D8FA),
        assistantBubbleText = Color(0xFF1E2136),
        scenePaperBg = Color(0xFFEBF2FF),
        sceneAccentLine = Color(0xFFE56E1E),
        narrationText = Color(0xFF4B587D),
        subtleText = Color(0xFF727A96),
        onlineDot = Color(0xFF20A56E),
        warningDot = Color(0xFFE3851E),
        chipBg = Color(0xFFFFE3EC),
        chipContent = Color(0xFFA82B4F),
        canvasTopGlow = Color(0xFFFFE7D9),
        canvasBottomTint = Color(0xFFE6F0FF),
        sendButtonStart = Color(0xFF4757DE),
        sendButtonEnd = Color(0xFF2B7CE6),
        sendButtonContent = Color(0xFFFFFFFF),
        speakerNameColor = Color(0xFF3D4CCB),
        accentSecondary = Color(0xFF4757DE),
        ribbonColors = listOf(Color(0xFFF28230), Color(0xFFEB577B), Color(0xFF6B6EF0), Color(0xFF3CA3F5)),
        canvasPattern = ThemeCanvasPattern.SUNSET_CLOUDS,
        patternColorA = Color(0xFFFF9B5E),
        patternColorB = Color(0xFF6E8BFF),
        patternColorC = Color(0xFFFF7DA8),
        bubbleCornerDp = 22,
        bubbleTailDp = 6,
        assistantBorderWidthDp = 1.1f
    ),
    darkPalette = InkAndKinExtendedPalette(
        pageBg = Color(0xFF121524),
        barBg = Color(0xFF181C30),
        cardBg = Color(0xFF1F253D),
        cardBorder = Color(0xFF313A5E),
        userBubbleBg = Color(0xFFBF5410),
        userBubbleEnd = Color(0xFFB53252),
        userBubbleText = Color(0xFFFFF8F4),
        assistantBubbleBg = Color(0xFF1C2238),
        assistantBubbleBorder = Color(0xFF3C4D82),
        assistantBubbleText = Color(0xFFF0F2FC),
        scenePaperBg = Color(0xFF1A223B),
        sceneAccentLine = Color(0xFFFF9E54),
        narrationText = Color(0xFFB2BDDB),
        subtleText = Color(0xFF8C96B8),
        onlineDot = Color(0xFF4CD094),
        warningDot = Color(0xFFF5AC4C),
        chipBg = Color(0xFF3D1F2D),
        chipContent = Color(0xFFFFB8CE),
        canvasTopGlow = Color(0xFF2B1B24),
        canvasBottomTint = Color(0xFF13213D),
        sendButtonStart = Color(0xFF4B5BE0),
        sendButtonEnd = Color(0xFF2A74D9),
        sendButtonContent = Color(0xFFFFFFFF),
        speakerNameColor = Color(0xFF91A3FF),
        accentSecondary = Color(0xFF8599FF),
        ribbonColors = listOf(Color(0xFFFF9A4D), Color(0xFFFF759B), Color(0xFF8C92FF), Color(0xFF63BAFF)),
        canvasPattern = ThemeCanvasPattern.SUNSET_CLOUDS,
        patternColorA = Color(0xFFFFA86B),
        patternColorB = Color(0xFF809BFF),
        patternColorC = Color(0xFFFF91B8),
        bubbleCornerDp = 22,
        bubbleTailDp = 6,
        assistantBorderWidthDp = 1.1f
    ),
    lightColors = lightColorScheme(
        primary = Color(0xFFCC5A0E),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFE3CC),
        onPrimaryContainer = Color(0xFF522002),
        secondary = Color(0xFF4757DE),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE0E4FF),
        onSecondaryContainer = Color(0xFF141D6B),
        background = Color(0xFFFFF8F3),
        onBackground = Color(0xFF1E2136),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF1E2136),
        surfaceVariant = Color(0xFFF2EFF7),
        onSurfaceVariant = Color(0xFF5F6580),
        outline = Color(0xFFCBCDE3),
        outlineVariant = Color(0xFFE4E6F5),
        error = Color(0xFFC8372D),
        onError = Color(0xFFFFFFFF)
    ),
    darkColors = darkColorScheme(
        primary = Color(0xFFFFA661),
        onPrimary = Color(0xFF4A1D02),
        primaryContainer = Color(0xFF70320A),
        onPrimaryContainer = Color(0xFFFFE6D1),
        secondary = Color(0xFF9AA8FF),
        onSecondary = Color(0xFF121B66),
        secondaryContainer = Color(0xFF28348A),
        onSecondaryContainer = Color(0xFFE3E7FF),
        background = Color(0xFF121524),
        onBackground = Color(0xFFF0F2FC),
        surface = Color(0xFF1C2238),
        onSurface = Color(0xFFF0F2FC),
        surfaceVariant = Color(0xFF262D4A),
        onSurfaceVariant = Color(0xFFA8B1CF),
        outline = Color(0xFF424D78),
        outlineVariant = Color(0xFF2C3454),
        error = Color(0xFFFF7B70),
        onError = Color(0xFF3D0C08)
    )
)

// 7. 经典素纸（原版温润宣纸，留作怀旧回退）
private val WarmPaperSpec = ThemeSpec(
    lightPalette = InkAndKinExtendedPalette(
        pageBg = Color(0xFFF6F2EC),
        barBg = Color(0xFFFCFBF8),
        cardBg = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFE6DDD1),
        userBubbleBg = Color(0xFF453B33),
        userBubbleEnd = Color(0xFF362E27),
        userBubbleText = Color(0xFFFCF9F5),
        assistantBubbleBg = Color(0xFFFFFFFF),
        assistantBubbleBorder = Color(0xFFECE4D9),
        assistantBubbleText = Color(0xFF25211D),
        scenePaperBg = Color(0xFFF0E9DF),
        sceneAccentLine = Color(0xFFB89272),
        narrationText = Color(0xFF6E6155),
        subtleText = Color(0xFF8C8074),
        onlineDot = Color(0xFF3B8760),
        warningDot = Color(0xFFC5843A),
        chipBg = Color(0xFFECE4DA),
        chipContent = Color(0xFF56473B),
        canvasTopGlow = Color(0xFFF2EAE0),
        canvasBottomTint = Color(0xFFF6F2EC),
        sendButtonStart = Color(0xFF8C6A52),
        sendButtonEnd = Color(0xFF745642),
        sendButtonContent = Color(0xFFFFFFFF),
        speakerNameColor = Color(0xFF7D6B5D),
        accentSecondary = Color(0xFF8C6A52),
        ribbonColors = emptyList(),
        canvasPattern = ThemeCanvasPattern.NONE,
        patternColorA = Color.Transparent,
        patternColorB = Color.Transparent,
        patternColorC = Color.Transparent,
        bubbleCornerDp = 20,
        bubbleTailDp = 6,
        assistantBorderWidthDp = 0.7f
    ),
    darkPalette = InkAndKinExtendedPalette(
        pageBg = Color(0xFF101216),
        barBg = Color(0xFF161920),
        cardBg = Color(0xFF1B1F27),
        cardBorder = Color(0xFF2B303C),
        userBubbleBg = Color(0xFF614B3A),
        userBubbleEnd = Color(0xFF513E30),
        userBubbleText = Color(0xFFF9F5F0),
        assistantBubbleBg = Color(0xFF1B1F27),
        assistantBubbleBorder = Color(0xFF2E3442),
        assistantBubbleText = Color(0xFFEEEAE4),
        scenePaperBg = Color(0xFF161921),
        sceneAccentLine = Color(0xFFCFA98A),
        narrationText = Color(0xFFA99E93),
        subtleText = Color(0xFF8C857D),
        onlineDot = Color(0xFF57B281),
        warningDot = Color(0xFFDC9C54),
        chipBg = Color(0xFF232731),
        chipContent = Color(0xFFE0CBB9),
        canvasTopGlow = Color(0xFF171A22),
        canvasBottomTint = Color(0xFF101216),
        sendButtonStart = Color(0xFFC9A68B),
        sendButtonEnd = Color(0xFFB38F74),
        sendButtonContent = Color(0xFF2D1E13),
        speakerNameColor = Color(0xFFC7B29F),
        accentSecondary = Color(0xFFC9A68B),
        ribbonColors = emptyList(),
        canvasPattern = ThemeCanvasPattern.NONE,
        patternColorA = Color.Transparent,
        patternColorB = Color.Transparent,
        patternColorC = Color.Transparent,
        bubbleCornerDp = 20,
        bubbleTailDp = 6,
        assistantBorderWidthDp = 0.7f
    ),
    lightColors = lightColorScheme(
        primary = Color(0xFF8C6A52),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFEDE2D7),
        onPrimaryContainer = Color(0xFF3A281C),
        secondary = Color(0xFF6F5E50),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFEBE2D8),
        onSecondaryContainer = Color(0xFF2B2119),
        background = Color(0xFFFAF8F5),
        onBackground = Color(0xFF25211D),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF25211D),
        surfaceVariant = Color(0xFFF1ECE4),
        onSurfaceVariant = Color(0xFF6B6055),
        outline = Color(0xFFD8CFC3),
        outlineVariant = Color(0xFFE9E2D8),
        error = Color(0xFFB84A39),
        onError = Color(0xFFFFFFFF)
    ),
    darkColors = darkColorScheme(
        primary = Color(0xFFC9A68B),
        onPrimary = Color(0xFF2D1E13),
        primaryContainer = Color(0xFF4C382A),
        onPrimaryContainer = Color(0xFFF3E3D5),
        secondary = Color(0xFFBDB0A4),
        onSecondary = Color(0xFF28211B),
        secondaryContainer = Color(0xFF352F2A),
        onSecondaryContainer = Color(0xFFEAE0D6),
        background = Color(0xFF121316),
        onBackground = Color(0xFFECE8E2),
        surface = Color(0xFF1B1D22),
        onSurface = Color(0xFFECE8E2),
        surfaceVariant = Color(0xFF24272E),
        onSurfaceVariant = Color(0xFFA9A198),
        outline = Color(0xFF3B3F4A),
        outlineVariant = Color(0xFF2A2D36),
        error = Color(0xFFE57365),
        onError = Color(0xFF2E100C)
    )
)

private fun specFor(preset: AppThemePreset): ThemeSpec = when (preset) {
    AppThemePreset.DOPAMINE_POP -> DopaminePopSpec
    AppThemePreset.CAMPUS_JOURNAL -> CampusJournalSpec
    AppThemePreset.COASTAL_LEMON -> CoastalLemonSpec
    AppThemePreset.MEMPHIS_BERRY -> MemphisBerrySpec
    AppThemePreset.SPRING_PICNIC -> SpringPicnicSpec
    AppThemePreset.SUNSET_CLOUDS -> SunsetCloudsSpec
    AppThemePreset.WARM_PAPER -> WarmPaperSpec
}

internal fun resolveExtendedPalette(preset: AppThemePreset, darkTheme: Boolean): InkAndKinExtendedPalette {
    val spec = specFor(preset)
    return if (darkTheme) spec.darkPalette else spec.lightPalette
}

val LocalInkAndKinPalette = staticCompositionLocalOf { DopaminePopSpec.lightPalette }

private val InkAndKinTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 23.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium
    ),
    bodyLarge = TextStyle(
        fontSize = 15.5.sp,
        lineHeight = 23.5.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal
    )
)

@Composable
fun resolveDarkTheme(appearanceMode: ThemeAppearanceMode): Boolean {
    return when (appearanceMode) {
        ThemeAppearanceMode.SYSTEM -> isSystemInDarkTheme()
        ThemeAppearanceMode.LIGHT -> false
        ThemeAppearanceMode.DARK -> true
    }
}

@Composable
fun InkAndKinTheme(
    preset: AppThemePreset = AppThemePreset.DEFAULT,
    appearanceMode: ThemeAppearanceMode = ThemeAppearanceMode.SYSTEM,
    darkTheme: Boolean = resolveDarkTheme(appearanceMode),
    content: @Composable () -> Unit
) {
    val spec = specFor(preset)
    val colorScheme = if (darkTheme) spec.darkColors else spec.lightColors
    val extended = if (darkTheme) spec.darkPalette else spec.lightPalette

    CompositionLocalProvider(
        LocalInkAndKinPalette provides extended,
        LocalContentColor provides colorScheme.onBackground
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = InkAndKinTypography,
            content = content
        )
    }
}
