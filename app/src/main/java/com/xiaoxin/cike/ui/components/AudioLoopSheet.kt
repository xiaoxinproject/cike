package com.xiaoxin.cike.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.vocabSurface
import kotlinx.coroutines.delay

/**
 * Ambient radial glow + staggered concentric ripple rings (Calm / Apple / Spotify style).
 * Replaces flat hard-edged circles with smooth feathering and layered depth.
 */
@Composable
private fun AmbientBreathingAura(
    color: Color,
    playing: Boolean,
    isDarkSurface: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "ambient-aura")
    val ease = remember { CubicBezierEasing(0.32f, 0.0f, 0.24f, 1.0f) }

    val breath by transition.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura-breath"
    )
    val ripple1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = ease),
            repeatMode = RepeatMode.Restart
        ),
        label = "aura-ripple-1"
    )
    val ripple2 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, delayMillis = 1400, easing = ease),
            repeatMode = RepeatMode.Restart
        ),
        label = "aura-ripple-2"
    )

    Canvas(modifier = modifier) {
        val maxR = size.minDimension / 2f
        val coreAlpha = if (playing) (if (isDarkSurface) 0.24f else 0.17f) else 0.06f
        val midAlpha = if (playing) (if (isDarkSurface) 0.09f else 0.06f) else 0.02f

        // 1) Multi-stop soft radial gradient core (feathers completely to transparent)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    color.copy(alpha = coreAlpha),
                    color.copy(alpha = midAlpha),
                    Color.Transparent
                ),
                center = center,
                radius = maxR * 0.88f * if (playing) breath else 0.9f
            ),
            radius = maxR * 0.88f * if (playing) breath else 0.9f,
            center = center
        )

        // 2) Secondary offset soft ring glow
        if (playing) {
            listOf(ripple1, ripple2).forEach { p ->
                val radius = maxR * (0.38f + p * 0.58f)
                val alpha = (1f - p) * (1f - p) * (if (isDarkSurface) 0.34f else 0.24f)
                if (alpha > 0.005f) {
                    drawCircle(
                        color = color.copy(alpha = alpha),
                        radius = radius,
                        center = center,
                        style = Stroke(width = (2.2f - p * 1.2f).coerceAtLeast(0.8f).dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniWaveBars(color: Color, playing: Boolean) {
    val tr = rememberInfiniteTransition(label = "mini-wave")
    val b1 by tr.animateFloat(0.28f, 0.95f, infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "w1")
    val b2 by tr.animateFloat(0.90f, 0.25f, infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "w2")
    val b3 by tr.animateFloat(0.40f, 1.00f, infiniteRepeatable(tween(380, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "w3")
    val heights = if (playing) listOf(b1, b2, b3) else listOf(0.26f, 0.26f, 0.26f)
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(12.dp)
    ) {
        heights.forEach { f ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((12f * f).dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(color.copy(alpha = if (playing) 0.9f else 0.35f))
            )
        }
    }
}

/**
 * Pure offline TTS commuter playlist ("通勤磨耳朵") with AMOLED "黑屏盲背" pocket mode:
 * - Plays word (x2) -> 2s recall pause -> meaning -> example sentence -> next word
 * - Supports configurable sleep timer (10 / 20 / 30 min / off)
 * - Pocket mode: pure-black OLED screen, oversized touch zones, Volume Up = Next, Volume Down = Fuzzy
 */
private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
fun AudioLoopDialog(
    title: String,
    cards: List<WordCard>,
    onSpeakEn: (String) -> Unit,
    onSpeakZh: (String) -> Unit,
    onMarkFuzzy: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val t = LocalVocabTokens.current
    var playing by remember { mutableStateOf(cards.isNotEmpty()) }
    var index by remember { mutableIntStateOf(0) }
    var timerMinutes by remember { mutableIntStateOf(0) } // 0 = off, 10/20/30
    var pocketMode by remember { mutableStateOf(false) }
    var pocketHint by remember { mutableStateOf<String?>(null) }
    val safeIndex = if (cards.isEmpty()) 0 else index.coerceIn(0, cards.lastIndex)
    val currentCard = cards.getOrNull(safeIndex)

    // Sleep timer countdown
    LaunchedEffect(timerMinutes, playing) {
        if (playing && timerMinutes > 0) {
            delay(timerMinutes * 60_000L)
            playing = false
        }
    }

    // Auto-clear pocket toast hint
    LaunchedEffect(pocketHint) {
        if (pocketHint != null) {
            delay(1500L)
            pocketHint = null
        }
    }

    // Main offline TTS playback loop
    LaunchedEffect(playing, index, cards.size) {
        if (!playing || cards.isEmpty()) return@LaunchedEffect
        val c = cards[index % cards.size]
        onSpeakEn(c.word)
        delay(1700L)
        if (!playing) return@LaunchedEffect
        onSpeakEn(c.word)
        delay(2200L) // Silent recall window
        if (!playing) return@LaunchedEffect
        val meaning = c.coreMeanings.joinToString("，").ifBlank { c.explanation.take(28) }
        onSpeakZh(meaning)
        delay(2600L)
        if (!playing) return@LaunchedEffect
        if (c.exampleEn.isNotBlank()) {
            onSpeakEn(c.exampleEn)
            delay(3600L)
        }
        if (playing) {
            index = (index + 1) % cards.size
        }
    }

    if (pocketMode) {
        val context = LocalContext.current
        val focusRequester = remember { FocusRequester() }
        var uiAwake by remember { mutableStateOf(true) }
        var lastTouchTick by remember { mutableIntStateOf(0) }
        val idleAlpha by animateFloatAsState(
            targetValue = if (uiAwake) 1f else 0.04f,
            animationSpec = tween(durationMillis = if (uiAwake) 180 else 900),
            label = "pocket-idle-fade"
        )

        // Dim window brightness to near-off while in pocket mode; restore automatically on exit
        DisposableEffect(Unit) {
            val window = context.findActivity()?.window
            val prevBrightness = window?.attributes?.screenBrightness ?: -1f
            window?.let {
                val lp = it.attributes
                lp.screenBrightness = 0.01f
                it.attributes = lp
            }
            onDispose {
                window?.let {
                    val lp = it.attributes
                    lp.screenBrightness = prevBrightness
                    it.attributes = lp
                }
            }
        }

        // Auto-fade UI to near-total black after 4s of no interaction (AMOLED true sleep feel)
        LaunchedEffect(lastTouchTick) {
            uiAwake = true
            delay(4000L)
            uiAwake = false
        }

        LaunchedEffect(Unit) {
            runCatching { focusRequester.requestFocus() }
        }
        Dialog(
            onDismissRequest = { pocketMode = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF000000))) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .focusRequester(focusRequester)
                    .focusable()
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && cards.isNotEmpty()) {
                            lastTouchTick += 1
                            when (ev.key) {
                                Key.VolumeUp -> {
                                    index = (index + 1) % cards.size
                                    pocketHint = "已切换下一词"
                                    true
                                }
                                Key.VolumeDown -> {
                                    val c = cards[index % cards.size]
                                    onMarkFuzzy(c.keyHash)
                                    pocketHint = "已标记模糊：${c.word}"
                                    true
                                }
                                else -> false
                            }
                        } else {
                            false
                        }
                    }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { lastTouchTick += 1 }
                    .padding(horizontal = 24.dp, vertical = 20.dp)
                    .graphicsLayer { alpha = idleAlpha },
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        MiniWaveBars(color = Color(0xFF38C9B8), playing = playing)
                        BasicText(
                            text = if (cards.isEmpty()) "0 / 0" else "${safeIndex + 1} / ${cards.size}",
                            style = TextStyle(color = Color(0xFF6B7778), fontSize = 13.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .border(1.dp, Color(0xFF283233), RoundedCornerShape(999.dp))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                pocketMode = false
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        BasicText("退出黑屏", maxLines = 1, softWrap = false, style = TextStyle(color = Color(0xFF9AA5A6), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold))
                    }
                }

                // Upper oversized touch zone: Replay with radial ambient aura + dual ripples
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(enabled = currentCard != null, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            currentCard?.let {
                                onSpeakEn(it.word)
                                lastTouchTick += 1
                                pocketHint = "重播读音"
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AmbientBreathingAura(
                        color = Color(0xFF2CC5B4),
                        playing = playing,
                        isDarkSurface = true,
                        modifier = Modifier.size(250.dp)
                    )
                    AnimatedContent(
                        targetState = currentCard?.word ?: "暂无单词",
                        transitionSpec = {
                            (slideInVertically { it / 5 } + fadeIn(tween(260)))
                                .togetherWith(slideOutVertically { -it / 6 } + fadeOut(tween(180)))
                        },
                        label = "pocket-word-switch"
                    ) { wordText ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            BasicText(
                                text = wordText,
                                style = TextStyle(color = Color(0xFFAAB6B7), fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            )
                            BasicText("点击上方重播读音", style = TextStyle(color = Color(0xFF566364), fontSize = 12.sp))
                        }
                    }
                }

                // Fixed-height hint slot above bottom buttons (never clipped, never shifts layout!)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column {
                    AnimatedVisibility(
                        visible = pocketHint != null,
                        enter = fadeIn(tween(180)) + slideInVertically { it / 2 },
                        exit = fadeOut(tween(220))
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xFF102422))
                                .border(0.8.dp, Color(0xFF254D48), RoundedCornerShape(999.dp))
                                .padding(horizontal = 14.dp, vertical = 5.dp)
                        ) {
                            BasicText(
                                text = pocketHint.orEmpty(),
                                maxLines = 1,
                                softWrap = false,
                                style = TextStyle(color = Color(0xFF4FD4C5), fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            )
                        }
                    }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Middle oversized touch zone: Next word (also Volume Up)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 90.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, Color(0xFF1F2A2B), RoundedCornerShape(22.dp))
                        .clickable(enabled = cards.isNotEmpty(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            index = (index + 1) % cards.size
                            lastTouchTick += 1
                            pocketHint = "已切换下一词"
                        }
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("下一词  （音量 +）", maxLines = 1, softWrap = false, style = TextStyle(color = Color(0xFF7B898A), fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                }

                Spacer(Modifier.height(12.dp))

                // Bottom oversized touch zone: Mark fuzzy (also Volume Down)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 90.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, Color(0xFF34271D), RoundedCornerShape(22.dp))
                        .clickable(enabled = currentCard != null, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            currentCard?.let {
                                onMarkFuzzy(it.keyHash)
                                lastTouchTick += 1
                                pocketHint = "已标记模糊：${it.word}"
                            }
                        }
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("标记模糊  （音量 −）", maxLines = 1, softWrap = false, style = TextStyle(color = Color(0xFFB08A60), fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                }
            }
            }
        }
        return
    }

    Dialog(onDismissRequest = { playing = false; onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(shape = RoundedCornerShape(26.dp), isModal = true)
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                    MiniWaveBars(color = t.accent, playing = playing)
                    BasicText("磨耳朵 · $title", maxLines = 1, softWrap = false, style = TextStyle(color = t.muted, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold))
                }
                BasicText(
                    text = if (cards.isEmpty()) "0 / 0" else "${safeIndex + 1} / ${cards.size}",
                    style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
                )
            }

            if (currentCard == null) {
                BasicText("当前播单暂无单词", style = TextStyle(color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                ) {
                    AmbientBreathingAura(
                        color = t.accent,
                        playing = playing,
                        isDarkSurface = t.isDark,
                        modifier = Modifier.size(210.dp)
                    )
                    AnimatedContent(
                        targetState = safeIndex,
                        transitionSpec = {
                            (slideInVertically { it / 5 } + fadeIn(tween(240)))
                                .togetherWith(slideOutVertically { -it / 6 } + fadeOut(tween(160)))
                        },
                        label = "audio-card-switch"
                    ) { idx ->
                        val c = cards.getOrNull(idx) ?: currentCard
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            BasicText(c.word, style = TextStyle(color = t.ink, fontSize = 29.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
                            if (c.phonetic.isNotBlank()) {
                                BasicText(c.phonetic, style = TextStyle(color = t.muted, fontSize = 13.sp))
                            }
                            BasicText(
                                text = c.coreMeanings.joinToString("；").ifBlank { c.explanation },
                                maxLines = 2,
                                style = TextStyle(color = t.inkSecondary, fontSize = 14.sp, textAlign = TextAlign.Center)
                            )
                        }
                    }
                }
            }

            // Playback controls
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(14.dp)).background(t.surfaceTonal)
                        .clickable(enabled = cards.isNotEmpty(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            index = if (index - 1 < 0) cards.lastIndex else index - 1
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("上一词", maxLines = 1, softWrap = false, style = TextStyle(color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium))
                }
                Box(
                    modifier = Modifier.weight(1.3f).heightIn(min = 44.dp).clip(RoundedCornerShape(14.dp)).background(t.accent)
                        .clickable(enabled = cards.isNotEmpty(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            playing = !playing
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(if (playing) "暂停" else "播放", maxLines = 1, softWrap = false, style = TextStyle(color = t.onAccent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold))
                }
                Box(
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(14.dp)).background(t.surfaceTonal)
                        .clickable(enabled = cards.isNotEmpty(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            index = (index + 1) % cards.size
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("下一词", maxLines = 1, softWrap = false, style = TextStyle(color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium))
                }
            }

            // Sleep timer pills
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                BasicText("定时关闭", style = TextStyle(color = t.muted, fontSize = 12.sp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "关", 10 to "10分", 20 to "20分", 30 to "30分").forEach { (m, label) ->
                        val sel = timerMinutes == m
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(999.dp))
                                .background(if (sel) t.accentTonal else t.surfaceTonal)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { timerMinutes = m }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            BasicText(label, maxLines = 1, softWrap = false, style = TextStyle(color = if (sel) t.accent else t.muted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold))
                        }
                    }
                }
            }

            // Commuter AMOLED pocket mode trigger + Close
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.weight(1.3f).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp))
                        .background(t.accentTonal)
                        .border(0.8.dp, t.accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .clickable(enabled = cards.isNotEmpty(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            playing = true
                            pocketMode = true
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("黑屏盲背模式", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
                }
                Box(
                    modifier = Modifier.weight(0.7f).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp))
                        .background(t.surfaceTonal)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            playing = false; onDismiss()
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("关闭", maxLines = 1, softWrap = false, style = TextStyle(color = t.muted, fontSize = 13.sp))
                }
            }
        }
    }
}
