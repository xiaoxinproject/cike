package com.xiaoxin.cike.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class AppThemePalette(
    val displayName: String,
    val primaryLight: Color,
    val primaryDark: Color,
    val tonalLight: Color,
    val tonalDark: Color
) {
    EMERALD("青柠翠", Color(0xFF0F766E), Color(0xFF2DD4BF), Color(0xFFE0F2EF), Color(0xFF122B29)),
    COBALT("钴蓝", Color(0xFF1D4ED8), Color(0xFF60A5FA), Color(0xFFE6EEFE), Color(0xFF15223B)),
    MONOCHROME("曜石黑", Color(0xFF18181B), Color(0xFFF4F4F5), Color(0xFFE9ECEF), Color(0xFF232730)),
    AMBER("暖珀", Color(0xFFD97706), Color(0xFFFBBF24), Color(0xFFFCEFD9), Color(0xFF2C2111)),
    VIOLET("暮光紫", Color(0xFF7C3AED), Color(0xFFA78BFA), Color(0xFFEEE8FD), Color(0xFF231A39)),
    ROSE("绯红", Color(0xFFE11D48), Color(0xFFFB7185), Color(0xFFFDE6EC), Color(0xFF30141E))
}

enum class AppMaterialStyle(val displayName: String) {
    TONAL("柔和色块"),
    GLASS("液态毛玻璃"),
    HAIRLINE("极简线框")
}

enum class ThemeMode(val displayName: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色")
}

@Immutable
data class VocabTokens(
    val isDark: Boolean,
    val palette: AppThemePalette,
    val material: AppMaterialStyle,
    val canvas: Color,
    val surface: Color,
    val surfaceTonal: Color,
    val ink: Color,
    val inkSecondary: Color,
    val muted: Color,
    val border: Color,
    val specularHighlight: Color,
    val accent: Color,
    val onAccent: Color,
    val accentTonal: Color,
    val again: Color,
    val hard: Color,
    val good: Color,
    val easy: Color,
    val cardRadius: Dp,
    val pillRadius: Dp
)

object VocabMotion {
    val CrispSpring = spring<Float>(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
    val CardFlipSpring = spring<Float>(dampingRatio = 0.86f, stiffness = 360f)
    val BubbleSpring = spring<Dp>(dampingRatio = 0.82f, stiffness = 380f)
}

val LocalVocabTokens = staticCompositionLocalOf<VocabTokens> {
    error("LocalVocabTokens not provided")
}

@Composable
fun VocabTheme(
    palette: AppThemePalette = AppThemePalette.EMERALD,
    material: AppMaterialStyle = AppMaterialStyle.TONAL,
    mode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val accent = if (isDark) palette.primaryDark else palette.primaryLight
    val onAccent = if (isDark && palette == AppThemePalette.MONOCHROME) Color(0xFF0A0C10)
    else if (isDark) Color(0xFF081012)
    else Color.White

    val cardRadius = when (material) {
        AppMaterialStyle.TONAL -> 22.dp
        AppMaterialStyle.GLASS -> 24.dp
        AppMaterialStyle.HAIRLINE -> 14.dp
    }

    val tokens = VocabTokens(
        isDark = isDark,
        palette = palette,
        material = material,
        canvas = when (material) {
            AppMaterialStyle.HAIRLINE -> if (isDark) Color(0xFF090B0E) else Color(0xFFFFFFFF)
            AppMaterialStyle.GLASS -> if (isDark) Color(0xFF0C1018) else Color(0xFFEEF2F6)
            AppMaterialStyle.TONAL -> if (isDark) Color(0xFF0E1117) else Color(0xFFF3F5F8)
        },
        surface = if (isDark) Color(0xFF161C24) else Color(0xFFFFFFFF),
        surfaceTonal = if (isDark) palette.tonalDark else palette.tonalLight,
        ink = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
        inkSecondary = if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155),
        muted = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B),
        border = if (isDark) Color(0xFF28313E) else Color(0xFFDDE3EA),
        specularHighlight = if (isDark) Color(0x47FFFFFF) else Color(0xE6FFFFFF),
        accent = accent,
        onAccent = onAccent,
        accentTonal = if (isDark) palette.tonalDark else palette.tonalLight,
        again = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706),
        hard = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
        good = if (isDark) Color(0xFF2DD4BF) else Color(0xFF0F766E),
        easy = if (isDark) Color(0xFF60A5FA) else Color(0xFF1D4ED8),
        cardRadius = cardRadius,
        pillRadius = 999.dp
    )

    CompositionLocalProvider(LocalVocabTokens provides tokens, content = content)
}
