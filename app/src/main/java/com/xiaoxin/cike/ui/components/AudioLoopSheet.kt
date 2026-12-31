package com.xiaoxin.cike.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.vocabSurface
import kotlinx.coroutines.delay

/**
 * Pure offline TTS commuter playlist ("通勤磨耳朵"):
 * Plays word (x2) -> 2s recall pause -> meaning -> example sentence -> next word,
 * with configurable sleep timer (10 / 20 / 30 min / off).
 */
@Composable
fun AudioLoopDialog(
    title: String,
    cards: List<WordCard>,
    onSpeakEn: (String) -> Unit,
    onSpeakZh: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val t = LocalVocabTokens.current
    var playing by remember { mutableStateOf(cards.isNotEmpty()) }
    var index by remember { mutableIntStateOf(0) }
    var timerMinutes by remember { mutableIntStateOf(0) } // 0 = off, 10/20/30
    val currentCard = cards.getOrNull(index)

    // Sleep timer countdown
    LaunchedEffect(timerMinutes, playing) {
        if (playing && timerMinutes > 0) {
            delay(timerMinutes * 60_000L)
            playing = false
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
                Spacer(Modifier.height(4.dp))
                BasicText(currentCard.word, style = TextStyle(color = t.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold))
                if (currentCard.phonetic.isNotBlank()) {
                    BasicText(currentCard.phonetic, style = TextStyle(color = t.muted, fontSize = 13.sp))
                }
                BasicText(
                    text = currentCard.coreMeanings.joinToString("；").ifBlank { currentCard.explanation },
                    style = TextStyle(color = t.inkSecondary, fontSize = 14.sp)
                )
                Spacer(Modifier.height(4.dp))
            }

            // Playback controls
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(t.surfaceTonal)
                        .clickable(enabled = cards.isNotEmpty(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            index = if (index - 1 < 0) cards.lastIndex else index - 1
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("上一词", style = TextStyle(color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium))
                }
                Box(
                    modifier = Modifier.weight(1.3f).clip(RoundedCornerShape(14.dp)).background(t.accent)
                        .clickable(enabled = cards.isNotEmpty(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            playing = !playing
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(if (playing) "暂停" else "播放", style = TextStyle(color = t.onAccent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold))
                }
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(t.surfaceTonal)
                        .clickable(enabled = cards.isNotEmpty(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            index = (index + 1) % cards.size
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("下一词", style = TextStyle(color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium))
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
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            BasicText(label, style = TextStyle(color = if (sel) t.accent else t.muted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold))
                        }
                    }
                }
            }

            Box(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        playing = false; onDismiss()
                    }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicText("关闭", style = TextStyle(color = t.muted, fontSize = 13.sp))
            }
        }
    }
}
