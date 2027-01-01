package com.xiaoxin.cike.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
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
import kotlinx.coroutines.launch

/**
 * AI Story Reading Dialog: stitches up to 10 target words into a cohesive mini-story
 * with Chinese translation and TTS playback.
 */
@Composable
fun AiStoryDialog(
    title: String,
    cards: List<WordCard>,
    aiConfig: AiProviderConfig,
    usageStore: AiUsageStore,
    onSpeak: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val t = LocalVocabTokens.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var storyText by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun generate() {
        loading = true
        errorMsg = null
        scope.launch {
            when (val res = AiClient.generateStoryFromWords(aiConfig, usageStore, cards.take(10))) {
                is AiTextResult.Success -> storyText = res.text.replace("**", "")
                is AiTextResult.Error -> errorMsg = res.message
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { generate() }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(shape = RoundedCornerShape(24.dp), isModal = true)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                BasicText("AI 短文串烧 · $title", style = TextStyle(color = t.ink, fontSize = 15.5.sp, fontWeight = FontWeight.Bold))
                BasicText("${cards.take(10).size} 词", style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 340.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(t.surfaceTonal)
                    .edgeFadeVertical(topFraction = 0.04f, bottomFraction = 0.08f)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                when {
                    loading -> BasicText("正在串烧生成英文短文…", style = TextStyle(color = t.muted, fontSize = 13.5.sp))
                    !errorMsg.isNullOrBlank() -> BasicText(errorMsg!!, style = TextStyle(color = t.again, fontSize = 13.sp, lineHeight = 19.sp))
                    !storyText.isNullOrBlank() -> BasicText(storyText!!, style = TextStyle(color = t.ink, fontSize = 13.5.sp, lineHeight = 21.sp))
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.surfaceTonal)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) { BasicText("关闭", style = TextStyle(color = t.ink, fontSize = 13.sp)) }
                if (!storyText.isNullOrBlank()) {
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.accentTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                val enPart = storyText!!.substringBefore("\n\n").trim()
                                onSpeak(enPart.ifBlank { storyText!! })
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { BasicText("朗读 🔊", style = TextStyle(color = t.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)) }
                }
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.accent)
                        .clickable(enabled = !loading, interactionSource = remember { MutableInteractionSource() }, indication = null) { generate() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) { BasicText("换一篇", style = TextStyle(color = t.onAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)) }
            }
        }
    }
}

/**
 * AI Sentence Critique Dialog: lets the user compose a sentence with the target word
 * and receive concise accuracy + natural rewrite feedback.
 */
@Composable
fun AiCritiqueDialog(
    card: WordCard,
    aiConfig: AiProviderConfig,
    usageStore: AiUsageStore,
    onDismiss: () -> Unit
) {
    val t = LocalVocabTokens.current
    val scope = rememberCoroutineScope()
    var sentence by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var resultText by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(shape = RoundedCornerShape(24.dp), isModal = true)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BasicText("AI 造句批改 · ${card.word}", style = TextStyle(color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
            BasicText(
                text = card.coreMeanings.joinToString("；").ifBlank { card.explanation.take(40) },
                style = TextStyle(color = t.muted, fontSize = 12.sp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(t.surfaceTonal)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                BasicTextField(
                    value = sentence,
                    onValueChange = { sentence = it },
                    textStyle = TextStyle(color = t.ink, fontSize = 13.5.sp, lineHeight = 19.sp),
                    cursorBrush = SolidColor(t.accent),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                    decorationBox = { inner ->
                        if (sentence.isEmpty()) BasicText("用「${card.word}」写一句英文…", style = TextStyle(color = t.muted, fontSize = 13.sp))
                        inner()
                    }
                )
            }
            if (!resultText.isNullOrBlank() || !errorMsg.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(t.accentTonal.copy(alpha = 0.7f))
                        .padding(12.dp)
                ) {
                    BasicText(
                        text = resultText ?: errorMsg.orEmpty(),
                        style = TextStyle(color = if (resultText != null) t.ink else t.again, fontSize = 12.5.sp, lineHeight = 19.sp)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.surfaceTonal)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) { BasicText("关闭", style = TextStyle(color = t.ink, fontSize = 13.sp)) }
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.accent)
                        .clickable(enabled = !loading && sentence.isNotBlank(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            loading = true
                            errorMsg = null
                            resultText = null
                            scope.launch {
                                val meaning = card.coreMeanings.joinToString("；").ifBlank { card.explanation.take(40) }
                                when (val res = AiClient.critiqueSentence(aiConfig, usageStore, card.word, meaning, sentence.trim())) {
                                    is AiTextResult.Success -> resultText = res.text
                                    is AiTextResult.Error -> errorMsg = res.message
                                }
                                loading = false
                            }
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) { BasicText(if (loading) "批改中…" else "提交批改", style = TextStyle(color = t.onAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)) }
            }
        }
    }
}
