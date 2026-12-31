package com.xiaoxin.cike.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SmoothEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val SpringEaseOut = CubicBezierEasing(0.22f, 1.32f, 0.36f, 1f)

/**
 * 4-stage 3.2s launch animation matching the Cike launcher logo:
 * 1. Concentric aura pulse + expanding rounded-square ring + card fan-out (0-1020ms)
 * 2. Calligraphic "✓A" single-stroke PathMeasure draw + crossbar flick (770-1850ms)
 * 3. Diagonal Liquid Glass shimmer + staggered "词""刻" + 112dp hairline + tagline (1380-2260ms)
 * 4. Seamless forward cross-dissolve overlapping with Home screen entrance (2050-3200ms)
 *
 * Tap anywhere to skip immediately.
 */
@Composable
fun CikeSplashOverlay(
    onHomeRevealStart: () -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    val density = LocalDensity.current.density

    val overlayAlpha = remember { Animatable(1f) }
    val overlayScale = remember { Animatable(1f) }

    val auraScale = remember { Animatable(0.45f) }
    val auraAlpha = remember { Animatable(0f) }
    val ringScale = remember { Animatable(0.84f) }
    val ringAlpha = remember { Animatable(0f) }

    val logoScale = remember { Animatable(0.72f) }
    val logoRotation = remember { Animatable(-6f) }
    val logoAlpha = remember { Animatable(0f) }
    val logoShiftY = remember { Animatable(0f) }

    val backCardAngle = remember { Animatable(0f) }
    val frontCardAngle = remember { Animatable(0f) }
    val cardsAlpha = remember { Animatable(0f) }

    val strokeMainProgress = remember { Animatable(0f) }
    val strokeCrossProgress = remember { Animatable(0f) }
    val shimmerProgress = remember { Animatable(0f) }

    val char1Alpha = remember { Animatable(0f) }
    val char1OffsetY = remember { Animatable(16f) }
    val char2Alpha = remember { Animatable(0f) }
    val char2OffsetY = remember { Animatable(16f) }

    val lineWidthDp = remember { Animatable(0f) }
    val lineAlpha = remember { Animatable(0f) }

    val taglineAlpha = remember { Animatable(0f) }
    val taglineOffsetY = remember { Animatable(8f) }

    val finishImmediately = {
        onHomeRevealStart()
        onFinished()
    }

    LaunchedEffect(Unit) {
        // Stage 1 (0 - 1020ms): Concentric aura, ring, icon land, cards fan out
        launch { auraAlpha.animateTo(0.9f, tween(800, easing = SmoothEaseOut)) }
        launch { auraScale.animateTo(1.55f, tween(1800, easing = SmoothEaseOut)) }

        launch {
            ringAlpha.animateTo(0.55f, tween(450, easing = SmoothEaseOut))
            ringAlpha.animateTo(0f, tween(900, easing = SmoothEaseOut))
        }
        launch { ringScale.animateTo(1.42f, tween(1350, easing = SmoothEaseOut)) }

        launch { logoAlpha.animateTo(1f, tween(600, easing = SmoothEaseOut)) }
        launch { logoRotation.animateTo(0f, tween(760, easing = SpringEaseOut)) }
        launch { logoScale.animateTo(1f, tween(760, easing = SpringEaseOut)) }

        launch {
            delay(320L)
            launch { cardsAlpha.animateTo(1f, tween(340, easing = SmoothEaseOut)) }
            launch { backCardAngle.animateTo(-14f, tween(640, easing = SpringEaseOut)) }
            launch { frontCardAngle.animateTo(11f, tween(700, easing = SpringEaseOut)) }
        }

        // Stage 2 (770 - 1850ms): Calligraphic "✓A" draw
        launch {
            delay(770L)
            strokeMainProgress.animateTo(1f, tween(860, easing = CubicBezierEasing(0.45f, 0f, 0.25f, 1f)))
        }
        launch {
            delay(1400L)
            strokeCrossProgress.animateTo(1f, tween(450, easing = SmoothEaseOut))
        }

        // Stage 3 (1220 - 2260ms): Shimmer sweep + staggered "词""刻" + 112dp line + tagline
        launch {
            delay(1460L)
            shimmerProgress.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        }
        launch {
            delay(1220L)
            launch { char1Alpha.animateTo(1f, tween(540, easing = SmoothEaseOut)) }
            launch { char1OffsetY.animateTo(0f, tween(560, easing = SmoothEaseOut)) }
        }
        launch {
            delay(1380L)
            launch { char2Alpha.animateTo(1f, tween(520, easing = SmoothEaseOut)) }
            launch { char2OffsetY.animateTo(0f, tween(540, easing = SmoothEaseOut)) }
        }
        launch {
            delay(1470L)
            launch { lineAlpha.animateTo(0.95f, tween(480, easing = SmoothEaseOut)) }
            launch { lineWidthDp.animateTo(112f, tween(520, easing = SmoothEaseOut)) }
        }
        launch {
            delay(1660L)
            launch { taglineAlpha.animateTo(0.9f, tween(460, easing = SmoothEaseOut)) }
            launch { taglineOffsetY.animateTo(0f, tween(460, easing = SmoothEaseOut)) }
        }

        // Stage 4 (2050 - 3200ms): Seamless forward cross-dissolve overlapping with Home entrance
        delay(2050L)
        onHomeRevealStart()

        launch { logoScale.animateTo(1.08f, tween(860, easing = SmoothEaseOut)) }
        launch { logoShiftY.animateTo(-10f * density, tween(860, easing = SmoothEaseOut)) }
        launch { logoAlpha.animateTo(0f, tween(760, easing = SmoothEaseOut)) }

        launch {
            delay(200L)
            launch { char1Alpha.animateTo(0f, tween(520, easing = SmoothEaseOut)) }
            launch { char2Alpha.animateTo(0f, tween(520, easing = SmoothEaseOut)) }
            launch { lineAlpha.animateTo(0f, tween(520, easing = SmoothEaseOut)) }
            launch { lineWidthDp.animateTo(136f, tween(520, easing = SmoothEaseOut)) }
            launch { taglineAlpha.animateTo(0f, tween(500, easing = SmoothEaseOut)) }
            launch { auraAlpha.animateTo(0f, tween(700, easing = SmoothEaseOut)) }
        }

        launch { overlayScale.animateTo(1.04f, tween(1120, easing = SmoothEaseOut)) }
        overlayAlpha.animateTo(0f, tween(1120, easing = SmoothEaseOut))
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = overlayAlpha.value
                scaleX = overlayScale.value
                scaleY = overlayScale.value
            }
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        t.accentTonal.copy(alpha = if (t.isDark) 0.55f else 0.72f),
                        t.canvas
                    )
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { finishImmediately() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Shared exact center anchor for aura, ring, and logo icon
            Box(
                modifier = Modifier.size(98.dp),
                contentAlignment = Alignment.Center
            ) {
                // Soft ambient radial glow
                Box(
                    modifier = Modifier
                        .size(170.dp)
                        .graphicsLayer {
                            scaleX = auraScale.value
                            scaleY = auraScale.value
                            alpha = auraAlpha.value
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    t.accent.copy(alpha = if (t.isDark) 0.28f else 0.18f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Expanding rounded-square ring strictly concentric with logo
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .graphicsLayer {
                            scaleX = ringScale.value
                            scaleY = ringScale.value
                            alpha = ringAlpha.value
                        }
                        .border(1.5.dp, t.accent, RoundedCornerShape(34.dp))
                )

                // Icon rounded container + vector cards + PathMeasure "✓A" + glass shimmer
                Box(
                    modifier = Modifier
                        .size(98.dp)
                        .graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            rotationZ = logoRotation.value
                            translationY = logoShiftY.value
                            alpha = logoAlpha.value
                        }
                        .clip(RoundedCornerShape(27.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(t.accent, t.accent.copy(alpha = 0.74f))
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.38f),
                            shape = RoundedCornerShape(27.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(80.dp)) {
                        val s = size.width / 108f
                        val pivot = Offset(size.width / 2f, size.height / 2f)

                        // Back tilted frosted card
                        rotate(degrees = backCardAngle.value, pivot = pivot) {
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.18f * cardsAlpha.value),
                                topLeft = Offset(30f * s, 30f * s),
                                size = Size(40f * s, 46f * s),
                                cornerRadius = CornerRadius(6f * s, 6f * s)
                            )
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.44f * cardsAlpha.value),
                                topLeft = Offset(30f * s, 30f * s),
                                size = Size(40f * s, 46f * s),
                                cornerRadius = CornerRadius(6f * s, 6f * s),
                                style = Stroke(width = 1.4f * s)
                            )
                        }

                        // Front tilted frosted card + PathMeasure calligraphic "✓A"
                        rotate(degrees = frontCardAngle.value, pivot = pivot) {
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.25f * cardsAlpha.value),
                                topLeft = Offset(36f * s, 30f * s),
                                size = Size(40f * s, 48f * s),
                                cornerRadius = CornerRadius(6f * s, 6f * s)
                            )
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.72f * cardsAlpha.value),
                                topLeft = Offset(36f * s, 30f * s),
                                size = Size(40f * s, 48f * s),
                                cornerRadius = CornerRadius(6f * s, 6f * s),
                                style = Stroke(width = 1.5f * s)
                            )

                            val mainProg = strokeMainProgress.value
                            if (mainProg > 0f) {
                                val fullMain = Path().apply {
                                    moveTo(45f * s, 56f * s)
                                    lineTo(50f * s, 62f * s)
                                    cubicTo(52f * s, 64f * s, 55f * s, 61f * s, 57f * s, 54f * s)
                                    lineTo(60f * s, 44f * s)
                                    cubicTo(61f * s, 40f * s, 64f * s, 41f * s, 65f * s, 45f * s)
                                    lineTo(69f * s, 62f * s)
                                }
                                val measure = PathMeasure().apply { setPath(fullMain, false) }
                                val segment = Path()
                                measure.getSegment(0f, measure.length * mainProg, segment, true)
                                drawPath(
                                    path = segment,
                                    color = Color.White,
                                    style = Stroke(width = 4.4f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }

                            val crossProg = strokeCrossProgress.value
                            if (crossProg > 0f) {
                                val start = Offset(51f * s, 58f * s)
                                val end = Offset(
                                    x = start.x + (67f - 51f) * s * crossProg,
                                    y = start.y + (50f - 58f) * s * crossProg
                                )
                                drawLine(
                                    color = Color.White,
                                    start = start,
                                    end = end,
                                    strokeWidth = 4.1f * s,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }

                    // Diagonal Liquid Glass shimmer sweep
                    val sp = shimmerProgress.value
                    if (sp > 0f && sp < 1f) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val startX = -size.width * 0.6f + size.width * 2.2f * sp
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.45f),
                                        Color.Transparent
                                    ),
                                    start = Offset(startX - 28f, 0f),
                                    end = Offset(startX + 28f, size.height)
                                )
                            )
                        }
                    }
                }
            }

            // Staggered "词" "刻" wordmark
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicText(
                    text = "词",
                    style = TextStyle(color = t.ink, fontSize = 25.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.graphicsLayer {
                        alpha = char1Alpha.value
                        translationY = char1OffsetY.value
                    }
                )
                BasicText(
                    text = "刻",
                    style = TextStyle(color = t.ink, fontSize = 25.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.graphicsLayer {
                        alpha = char2Alpha.value
                        translationY = char2OffsetY.value
                    }
                )
            }

            // 112dp gradient hairline expanding from center
            Box(
                modifier = Modifier
                    .width(lineWidthDp.value.dp)
                    .height(2.5.dp)
                    .graphicsLayer { alpha = lineAlpha.value }
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, t.accent, Color.Transparent)
                        )
                    )
            )

            // Concise tagline highlighting core app strengths
            BasicText(
                text = "纯粹 · 离线 · 长久记忆",
                style = TextStyle(
                    color = t.muted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 3.sp
                ),
                modifier = Modifier.graphicsLayer {
                    alpha = taglineAlpha.value
                    translationY = taglineOffsetY.value
                }
            )
        }
    }
}
