package com.xiaoxin.cike.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Global root backdrop matching the selected material style so material changes are unmistakable app-wide.
 */
@Composable
fun Modifier.vocabBackdrop(): Modifier {
    val t = LocalVocabTokens.current
    return when (t.material) {
        AppMaterialStyle.TONAL -> this.background(t.canvas)
        AppMaterialStyle.HAIRLINE -> this.background(t.canvas)
        AppMaterialStyle.GLASS -> this.background(
            Brush.verticalGradient(
                colors = listOf(
                    t.accent.copy(alpha = if (t.isDark) 0.22f else 0.14f),
                    t.canvas,
                    t.accentTonal.copy(alpha = if (t.isDark) 0.45f else 0.65f)
                )
            )
        )
    }
}

/**
 * Card & control surface renderer driven globally by AppMaterialStyle.
 */
@Composable
fun Modifier.vocabSurface(
    shape: Shape = RoundedCornerShape(LocalVocabTokens.current.cardRadius),
    useTonalFill: Boolean = false,
    strokeWidth: Dp = 1.dp
): Modifier {
    val t = LocalVocabTokens.current
    return when (t.material) {
        AppMaterialStyle.TONAL -> {
            val fill = if (useTonalFill) t.surfaceTonal else t.surface
            this
                .shadow(
                    elevation = if (t.isDark) 0.dp else 2.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.05f),
                    spotColor = Color.Black.copy(alpha = 0.06f)
                )
                .clip(shape)
                .background(fill)
                .border(0.5.dp, t.border.copy(alpha = if (t.isDark) 0.55f else 0.45f), shape)
        }
        AppMaterialStyle.GLASS -> {
            val baseFill = if (useTonalFill) {
                t.accentTonal.copy(alpha = if (t.isDark) 0.46f else 0.52f)
            } else {
                t.surface.copy(alpha = if (t.isDark) 0.48f else 0.58f)
            }
            val rimBrush = Brush.linearGradient(
                colors = listOf(
                    t.specularHighlight,
                    t.accent.copy(alpha = if (t.isDark) 0.26f else 0.16f),
                    t.specularHighlight.copy(alpha = if (t.isDark) 0.18f else 0.55f)
                )
            )
            this
                .shadow(
                    elevation = if (t.isDark) 0.dp else 6.dp,
                    shape = shape,
                    ambientColor = t.accent.copy(alpha = 0.10f),
                    spotColor = t.accent.copy(alpha = 0.10f)
                )
                .clip(shape)
                .background(baseFill)
                .border(strokeWidth, rimBrush, shape)
        }
        AppMaterialStyle.HAIRLINE -> {
            val fill = if (useTonalFill) t.surfaceTonal.copy(alpha = 0.35f) else t.canvas
            this
                .clip(shape)
                .background(fill)
                .border(1.dp, t.border, shape)
        }
    }
}
