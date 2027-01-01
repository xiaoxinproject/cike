package com.xiaoxin.cike.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.vocabSurface
import kotlinx.coroutines.delay

/**
 * Pure offline TTS commuter playlist ("通勤磨耳朵") with AMOLED "黑屏盲背" pocket mode:
 * - Plays word (x2) -> 2s recall pause -> meaning -> example sentence -> next word
 * - Supports configurable sleep timer (10 / 20 / 30 min / off)
 * - Pocket mode: pure-black OLED screen, oversized touch zones, Volume Up = Next, Volume Down = Fuzzy
 */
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

    val pulseTransition = rememberInfiniteTransition(label = "audio-loop-pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse-scale"
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse-alpha"
    )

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
            delay(1300L)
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
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            runCatching { focusRequester.requestFocus() }
        }
        Dialog(
            onDismissRequest = { pocketMode = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF000000))
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .focusRequester(focusRequester)
                    .focusable()
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && cards.isNotEmpty()) {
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
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText(
                        text = if (cards.isEmpty()) "0 / 0" else "${index + 1} / ${cards.size}",
                        style = TextStyle(color = Color(0xFF5A6566), fontSize = 13.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")
                    )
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

                // Upper oversized touch zone: Replay
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(enabled = currentCard != null, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            currentCard?.let {
                                onSpeakEn(it.word)
                                pocketHint = "重播读音"
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .graphicsLayer {
                                val s = if (playing) pulseScale else 1f
                                scaleX = s
                                scaleY = s
                                alpha = if (playing) pulseAlpha else 0.12f
                            }
                            .background(Color(0xFF2CC5B4), CircleShape)
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        BasicText(
                            text = currentCard?.word ?: "暂无单词",
                            style = TextStyle(color = Color(0xFF7B8889), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        )
                        BasicText("点击上方重播读音", style = TextStyle(color = Color(0xFF3E494A), fontSize = 12.sp))
                    }
                }

                // Middle oversized touch zone: Next word (also Volume Up)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, Color(0xFF1A2223), RoundedCornerShape(22.dp))
                        .clickable(enabled = cards.isNotEmpty(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            index = (index + 1) % cards.size
                            pocketHint = "已切换下一词"
                        }
                        .padding(vertical = 22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("下一词  （音量 +）", maxLines = 1, softWrap = false, style = TextStyle(color = Color(0xFF6A7778), fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                }

                Spacer(Modifier.height(12.dp))

                // Bottom oversized touch zone: Mark fuzzy (also Volume Down)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, Color(0xFF2A2018), RoundedCornerShape(22.dp))
                        .clickable(enabled = currentCard != null, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            currentCard?.let {
                                onMarkFuzzy(it.keyHash)
                                pocketHint = "已标记模糊：${it.word}"
                            }
                        }
                        .padding(vertical = 22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("标记模糊  （音量 −）", maxLines = 1, softWrap = false, style = TextStyle(color = Color(0xFF9A7A58), fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                }

                Spacer(Modifier.height(12.dp))

                AnimatedVisibility(visible = pocketHint != null, enter = fadeIn(), exit = fadeOut()) {
                    BasicText(
                        text = pocketHint.orEmpty(),
                        style = TextStyle(color = Color(0xFF42B8AA), fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    )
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                BasicText("磨耳朵 · $title", style = TextStyle(color = t.muted, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold))
                BasicText(
                    text = if (cards.isEmpty()) "0 / 0" else "${index + 1} / ${cards.size}",
                    style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
                )
            }

            if (currentCard == null) {
                BasicText("当前播单暂无单词", style = TextStyle(color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
            } else {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .graphicsLayer {
                                val s = if (playing) pulseScale else 0.9f
                                scaleX = s
                                scaleY = s
                                alpha = if (playing) pulseAlpha else 0f
                            }
                            .background(t.accent, CircleShape)
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        BasicText(currentCard.word, style = TextStyle(color = t.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold))
                        if (currentCard.phonetic.isNotBlank()) {
                            BasicText(currentCard.phonetic, style = TextStyle(color = t.muted, fontSize = 13.sp))
                        }
                        BasicText(
                            text = currentCard.coreMeanings.joinToString("；").ifBlank { currentCard.explanation },
                            style = TextStyle(color = t.inkSecondary, fontSize = 14.sp)
                        )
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
