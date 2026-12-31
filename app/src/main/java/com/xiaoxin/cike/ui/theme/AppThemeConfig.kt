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

/**
 * 6 curated accent palettes — each paired with a matching dynamic launcher icon.
 */
enum class AppThemePalette(
    val displayName: String,
    val primaryLight: Color,
    val primaryDark: Color,
    val tonalLight: Color,
    val tonalDark: Color
) {
    EMERALD("青柠翠 (FlClash)", Color(0xFF0F766E), Color(0xFF2DD4BF), Color(0xFFE6F4F1), Color(0xFF132A28)),
    COBALT("钴蓝 (Linear)", Color(0xFF1D4ED8), Color(0xFF60A5FA), Color(0xFFEBF2FE), Color(0xFF162138)),
    MONOCHROME("曜石极简 (Apple)", Color(0xFF18181B), Color(0xFFF4F4F5), Color(0xFFECEEF1), Color(0xFF22262E)),
    AMBER("暖珀", Color(0xFFD97706), Color(0xFFFBBF24), Color(0xFFFEF3E2), Color(0xFF2A2112)),
    VIOLET("暮光紫", Color(0xFF7C3AED), Color(0xFFA78BFA), Color(0xFFF1ECFE), Color(0xFF211A36)),
    ROSE("绯红", Color(0xFFE11D48), Color(0xFFFB7185), Color(0xFFFFECEF), Color(0xFF2D141C))
}

enum class AppMaterialStyle(val displayName: String, val subtitle: String) {
    TONAL("柔和色块 (FlClash)", "圆润 tonal 背景层，清晰轻量，低耗电"),
    GLASS("液态毛玻璃 (Apple)", "半透明磨砂 + 0.5dp 高光折射描边"),
    HAIRLINE("极简线框 (Linear)", "纯净画布 + 1px 锐利细线，零阴影")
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
    val PressScaleSpring = spring<Float>(dampingRatio = 0.92f, stiffness = Spring.StiffnessHigh)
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
    else if (isDark) Color(0xFF091114)
    else Color.White

    val tokens = VocabTokens(
        isDark = isDark,
        palette = palette,
        material = material,
        canvas = if (isDark) Color(0xFF0E1117) else Color(0xFFF4F6F8),
        surface = if (isDark) Color(0xFF161B22) else Color(0xFFFFFFFF),
        surfaceTonal = if (isDark) palette.tonalDark else palette.tonalLight,
        ink = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
        inkSecondary = if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155),
        muted = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B),
        border = if (isDark) Color(0xFF262D38) else Color(0xFFE2E8F0),
        specularHighlight = if (isDark) Color(0x33FFFFFF) else Color(0xCCFFFFFF),
        accent = accent,
        onAccent = onAccent,
        accentTonal = if (isDark) palette.tonalDark else palette.tonalLight,
        again = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706),
        hard = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
        good = if (isDark) Color(0xFF2DD4BF) else Color(0xFF0F766E),
        easy = if (isDark) Color(0xFF60A5FA) else Color(0xFF1D4ED8),
        cardRadius = 22.dp,
        pillRadius = 999.dp
    )

    CompositionLocalProvider(LocalVocabTokens provides tokens, content = content)
}
