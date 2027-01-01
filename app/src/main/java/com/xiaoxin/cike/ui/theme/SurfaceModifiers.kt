package com.xiaoxin.cike.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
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
            Brush.linearGradient(
                colors = listOf(
                    t.accent.copy(alpha = if (t.isDark) 0.36f else 0.25f),
                    t.canvas,
                    t.accentTonal.copy(alpha = if (t.isDark) 0.68f else 0.92f),
                    t.accent.copy(alpha = if (t.isDark) 0.24f else 0.16f)
                ),
                start = Offset.Zero,
                end = Offset(900f, 1900f)
            )
        )
    }
}

/**
 * Card & control surface renderer driven globally by AppMaterialStyle.
 * Pass isModal = true for dialogs/sheets so frosted glass remains crisp and legible over content behind it.
 */
@Composable
fun Modifier.vocabSurface(
    shape: Shape = RoundedCornerShape(LocalVocabTokens.current.cardRadius),
    useTonalFill: Boolean = false,
    strokeWidth: Dp = 1.dp,
    isModal: Boolean = false
): Modifier {
    val t = LocalVocabTokens.current
    return when (t.material) {
        AppMaterialStyle.TONAL -> {
            val fill = if (useTonalFill) t.surfaceTonal else t.surface
            this
                .shadow(
                    elevation = if (isModal) 14.dp else if (t.isDark) 0.dp else 2.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.06f),
                    spotColor = Color.Black.copy(alpha = 0.08f)
                )
                .clip(shape)
                .background(fill)
                .border(0.5.dp, t.border.copy(alpha = if (t.isDark) 0.55f else 0.45f), shape)
        }
        AppMaterialStyle.GLASS -> {
            val baseColor = if (useTonalFill) t.accentTonal else t.surface
            val topAlpha = if (isModal) (if (t.isDark) 0.78f else 0.82f) else (if (t.isDark) 0.48f else 0.56f)
            val midAlpha = if (isModal) (if (t.isDark) 0.72f else 0.76f) else (if (t.isDark) 0.34f else 0.40f)
            val botAlpha = if (isModal) (if (t.isDark) 0.68f else 0.72f) else (if (t.isDark) 0.26f else 0.32f)
            val frostedFill = Brush.verticalGradient(
                colors = listOf(
                    baseColor.copy(alpha = topAlpha),
                    baseColor.copy(alpha = midAlpha),
                    baseColor.copy(alpha = botAlpha)
                )
            )
            val sheenOverlay = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (t.isDark) 0.14f else 0.50f),
                    Color.Transparent,
                    t.accent.copy(alpha = if (t.isDark) 0.08f else 0.05f)
                ),
                start = Offset.Zero,
                end = Offset(600f, 600f)
            )
            val effectiveStroke = if (isModal) 1.35.dp else if (strokeWidth < 1.15.dp) 1.15.dp else strokeWidth
            val rimBrush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (t.isDark) 0.48f else 0.96f),
                    t.accent.copy(alpha = if (t.isDark) 0.36f else 0.24f),
                    Color.White.copy(alpha = if (t.isDark) 0.24f else 0.68f)
                ),
                start = Offset.Zero,
                end = Offset(500f, 700f)
            )
            this
                .shadow(
                    elevation = if (isModal) 18.dp else if (t.isDark) 4.dp else 10.dp,
                    shape = shape,
                    ambientColor = t.accent.copy(alpha = if (t.isDark) 0.24f else 0.16f),
                    spotColor = Color.Black.copy(alpha = if (t.isDark) 0.38f else 0.12f)
                )
                .clip(shape)
                .background(frostedFill)
                .background(sheenOverlay)
                .border(effectiveStroke, rimBrush, shape)
        }
        AppMaterialStyle.HAIRLINE -> {
            val fill = if (isModal) t.surface else if (useTonalFill) t.surfaceTonal.copy(alpha = 0.35f) else t.canvas
            this
                .clip(shape)
                .background(fill)
                .border(1.dp, t.border, shape)
        }
    }
}

/**
 * Smooth horizontal alpha edge fade mask for carousels and chip rows.
 * Apply BEFORE horizontalScroll() or on a wrapper Box around HorizontalPager/LazyRow.
 */
fun Modifier.edgeFadeHorizontal(
    leftFraction: Float = 0.08f,
    rightFraction: Float = 0.08f
): Modifier {
    val l = leftFraction.coerceIn(0f, 0.45f)
    val r = (1f - rightFraction).coerceIn(0.55f, 1f)
    return this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            drawRect(
                brush = Brush.horizontalGradient(
                    0.0f to if (l > 0f) Color.Transparent else Color.Black,
                    l to Color.Black,
                    r to Color.Black,
                    1.0f to if (rightFraction > 0f) Color.Transparent else Color.Black
                ),
                blendMode = BlendMode.DstIn
            )
        }
}

/**
 * Smooth vertical alpha edge fade mask for scrolling pages and bounded word cards.
 * Apply BEFORE verticalScroll() or on a wrapper Box around LazyColumn.
 */
fun Modifier.edgeFadeVertical(
    topFraction: Float = 0.03f,
    bottomFraction: Float = 0.08f
): Modifier {
    val top = topFraction.coerceIn(0f, 0.45f)
    val bot = (1f - bottomFraction).coerceIn(0.55f, 1f)
    return this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to if (top > 0f) Color.Transparent else Color.Black,
                    top to Color.Black,
                    bot to Color.Black,
                    1.0f to if (bottomFraction > 0f) Color.Transparent else Color.Black
                ),
                blendMode = BlendMode.DstIn
            )
        }
}
