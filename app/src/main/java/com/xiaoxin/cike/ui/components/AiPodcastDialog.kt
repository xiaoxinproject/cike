package com.xiaoxin.cike.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.data.remote.AiClient
import com.xiaoxin.cike.data.remote.AiProviderConfig
import com.xiaoxin.cike.data.remote.AiTextResult
import com.xiaoxin.cike.data.remote.AiUsageStore
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.edgeFadeVertical
import com.xiaoxin.cike.ui.theme.vocabSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class PodcastLine(val speaker: String, val text: String)

/**
 * Memory Palace AI Bilingual Dialogue Micro-Podcast:
 * Generates a short A/B English conversation incorporating 8-12 target words
 * and plays it back line-by-line via TTS with speaker alternation and animated equalizer.
 */
@Composable
fun AiPodcastDialog(
    title: String,
    cards: List<WordCard>,
    aiConfig: AiProviderConfig,
    usageStore: AiUsageStore,
    onSpeakLine: (text: String, isSpeakerB: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val t = LocalVocabTokens.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var rawScript by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var playing by remember { mutableStateOf(false) }
    var playIndex by remember { mutableIntStateOf(-1) }

    val eqTransition = rememberInfiniteTransition(label = "podcast-eq")
    val bar1 by eqTransition.animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq-bar-1"
    )
    val bar2 by eqTransition.animateFloat(
        initialValue = 0.95f, targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq-bar-2"
    )
    val bar3 by eqTransition.animateFloat(
        initialValue = 0.45f, targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(380, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq-bar-3"
    )

    val dialogueLines = remember(rawScript) {
        rawScript.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                when {
                    line.startsWith("A:") || line.startsWith("A：") -> PodcastLine("A", line.drop(2).trim())
                    line.startsWith("B:") || line.startsWith("B：") -> PodcastLine("B", line.drop(2).trim())
                    else -> null
                }
            }
    }

    fun generate() {
        loading = true
        playing = false
        playIndex = -1
        errorMsg = null
        scope.launch {
            val words = cards.take(10).joinToString("、") { "${it.word}(${it.coreMeanings.firstOrNull().orEmpty()})" }
            val prompt = "请用以下单词写一段约 1 分钟、自然口语化的双人英文微播客对话（6-8 轮，用 A: 和 B: 开头），尽量覆盖所有词；对话结束后空一行再给出中文译文：\n$words"
            when (val res = AiClient.chat(aiConfig, usageStore, prompt, maxTokensOverride = 2500)) {
                is AiTextResult.Success -> rawScript = res.text.replace("**", "")
                is AiTextResult.Error -> errorMsg = res.message
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { generate() }

    LaunchedEffect(playing, dialogueLines.size) {
        if (!playing || dialogueLines.isEmpty()) return@LaunchedEffect
        var idx = if (playIndex in dialogueLines.indices) playIndex else 0
        while (playing && idx < dialogueLines.size) {
            playIndex = idx
            val ln = dialogueLines[idx]
            onSpeakLine(ln.text, ln.speaker == "B")
            val waitMs = (ln.text.length * 80L).coerceIn(2200L, 6500L)
            delay(waitMs)
            idx += 1
        }
        playing = false
        playIndex = -1
    }

    Dialog(onDismissRequest = { playing = false; onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(shape = RoundedCornerShape(24.dp), isModal = true)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                BasicText("记忆宫殿 · 双语播客", style = TextStyle(color = t.ink, fontSize = 15.5.sp, fontWeight = FontWeight.Bold))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (playing) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.height(14.dp)) {
                            listOf(bar1, bar2, bar3).forEach { frac ->
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height((14f * frac).dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(t.accent)
                                )
                            }
                        }
                    }
                    BasicText(title, maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 330.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(t.surfaceTonal)
                    .edgeFadeVertical(topFraction = 0.04f, bottomFraction = 0.08f)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                val uiStateKey = when {
                    loading -> "loading"
                    !errorMsg.isNullOrBlank() -> "error"
                    dialogueLines.isNotEmpty() -> "dialogue"
                    else -> "raw"
                }
                AnimatedContent(
                    targetState = uiStateKey,
                    transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                    label = "podcast-content-state"
                ) { stateKey ->
                    when (stateKey) {
                        "loading" -> BasicText("正在生成双人微播客脚本…", style = TextStyle(color = t.muted, fontSize = 13.5.sp))
                        "error" -> BasicText(errorMsg.orEmpty(), style = TextStyle(color = t.again, fontSize = 13.sp))
                        "dialogue" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                dialogueLines.forEachIndexed { i, ln ->
                                    val active = i == playIndex
                                    val rowBg by animateColorAsState(
                                        targetValue = if (active) t.accentTonal else Color.Transparent,
                                        animationSpec = tween(220),
                                        label = "line-bg"
                                    )
                                    val borderCol by animateColorAsState(
                                        targetValue = if (active) t.accent.copy(alpha = 0.45f) else Color.Transparent,
                                        animationSpec = tween(220),
                                        label = "line-border"
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(rowBg)
                                            .border(0.8.dp, borderCol, RoundedCornerShape(10.dp))
                                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                                playIndex = i
                                                onSpeakLine(ln.text, ln.speaker == "B")
                                            }
                                            .padding(horizontal = 9.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        BasicText(
                                            text = "${ln.speaker}:",
                                            style = TextStyle(
                                                color = if (active) t.accent else if (ln.speaker == "B") t.good else t.inkSecondary,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        BasicText(
                                            text = ln.text,
                                            style = TextStyle(
                                                color = if (active) t.ink else t.inkSecondary,
                                                fontSize = 13.sp,
                                                lineHeight = 19.sp,
                                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                val zhPart = rawScript.substringAfter("\n\n", "")
                                if (zhPart.isNotBlank()) {
                                    BasicText(zhPart, style = TextStyle(color = t.muted, fontSize = 12.sp, lineHeight = 18.sp), modifier = Modifier.padding(top = 6.dp))
                                }
                            }
                        }
                        else -> BasicText(rawScript, style = TextStyle(color = t.ink, fontSize = 13.sp, lineHeight = 19.sp))
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(t.surfaceTonal)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { playing = false; onDismiss() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) { BasicText("关闭", maxLines = 1, softWrap = false, style = TextStyle(color = t.ink, fontSize = 13.sp)) }
                if (dialogueLines.isNotEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(t.accentTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                playing = !playing
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { BasicText(if (playing) "暂停" else "连播", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)) }
                }
                Box(
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(t.accent)
                        .clickable(enabled = !loading, interactionSource = remember { MutableInteractionSource() }, indication = null) { generate() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) { BasicText("重新生成", maxLines = 1, softWrap = false, style = TextStyle(color = t.onAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)) }
            }
        }
    }
}
