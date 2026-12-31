package com.xiaoxin.cike.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Renders card/panel surfaces according to the user's selected material style:
 * - TONAL: FlClash-style clean rounded solid cards with subtle border
 * - GLASS: Apple Liquid Glass translucent tint + diagonal specular hairline
 * - HAIRLINE: Linear-style razor-thin 1dp border on crisp flat canvas
 */
@Composable
fun Modifier.vocabSurface(
    shape: Shape = RoundedCornerShape(LocalVocabTokens.current.cardRadius),
    useTonalFill: Boolean = false,
    strokeWidth: Dp = 0.75.dp
): Modifier {
    val t = LocalVocabTokens.current
    return when (t.material) {
        AppMaterialStyle.TONAL -> {
            val fill = if (useTonalFill) t.surfaceTonal else t.surface
            this
                .clip(shape)
                .background(fill)
                .border(0.5.dp, t.border.copy(alpha = if (t.isDark) 0.55f else 0.75f), shape)
        }
        AppMaterialStyle.GLASS -> {
            val baseFill = if (useTonalFill) {
                t.accentTonal.copy(alpha = if (t.isDark) 0.62f else 0.72f)
            } else {
                t.surface.copy(alpha = if (t.isDark) 0.68f else 0.76f)
            }
            val glassBrush = Brush.linearGradient(
                colors = listOf(
                    t.specularHighlight,
                    t.border.copy(alpha = 0.35f),
                    t.specularHighlight.copy(alpha = if (t.isDark) 0.14f else 0.45f)
                )
            )
            this
                .clip(shape)
                .background(baseFill)
                .border(strokeWidth, glassBrush, shape)
        }
        AppMaterialStyle.HAIRLINE -> {
            val fill = if (useTonalFill) t.surfaceTonal.copy(alpha = 0.45f) else t.canvas
            this
                .clip(shape)
                .background(fill)
                .border(1.dp, t.border, shape)
        }
    }
}
