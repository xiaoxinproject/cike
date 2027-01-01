package com.xiaoxin.cike.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.ui.components.KeycapHint
import com.xiaoxin.cike.ui.components.rememberHasHardwareKeyboard
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.edgeFadeVertical
import com.xiaoxin.cike.ui.theme.vocabSurface

/**
 * Contextual Cloze Practice with smooth progress bar, sentence transitions,
 * and animated hint/feedback reveals.
 */
@Composable
fun ClozePracticeScreen(
    cards: List<WordCard>,
    onSpeak: (String) -> Unit,
    onRecordOutcome: (String, Boolean, Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    val hasHwKeyboard = rememberHasHardwareKeyboard()
    val targets = remember(cards) {
        cards.filter { !it.isSlashed && it.exampleEn.isNotBlank() }.shuffled().take(15)
    }
    var index by remember { mutableIntStateOf(0) }
    var solvedCount by remember { mutableIntStateOf(0) }
    var input by remember(index) { mutableStateOf("") }
    var status by remember(index) { mutableStateOf<Boolean?>(null) }
    var showHint by remember(index) { mutableStateOf(false) }

    val progressTarget = if (targets.isEmpty()) 0f else (index.toFloat() / targets.size).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cloze-progress"
    )

    val current = targets.getOrNull(index)
    val clozeSentence = remember(current?.keyHash) {
        if (current == null) ""
        else {
            val escaped = Regex.escape(current.word.trim())
            val rx = Regex("\\b$escaped\\w*\\b", RegexOption.IGNORE_CASE)
            if (rx.containsMatchIn(current.exampleEn)) {
                rx.replace(current.exampleEn, "______")
            } else {
                current.exampleEn
            }
        }
    }

    fun submit() {
        val c = current ?: return
        val ok = input.trim().equals(c.word.trim(), ignoreCase = true)
        status = ok
        onRecordOutcome(c.keyHash, ok, 0L)
        if (ok) {
            solvedCount += 1
            onSpeak(c.exampleEn)
        }
    }

    BackHandler { onBack() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .vocabSurface(shape = RoundedCornerShape(999.dp))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onBack() }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    BasicText("← 返回", maxLines = 1, softWrap = false, style = TextStyle(color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium))
                }
                BasicText("语境填空", style = TextStyle(color = t.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold))
                BasicText(
                    text = if (targets.isEmpty()) "0/0" else "${(index + 1).coerceAtMost(targets.size)}/${targets.size}",
                    style = TextStyle(color = t.muted, fontSize = 12.5.sp, fontFeatureSettings = "tnum")
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(t.surfaceTonal)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(t.accent)
                )
            }
        }

        AnimatedContent(
            targetState = index,
            transitionSpec = {
                (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 5 } + fadeIn(tween(220)))
                    .togetherWith(slideOutHorizontally { -it / 6 } + fadeOut(tween(150)))
            },
            label = "cloze-question-switch",
            modifier = Modifier.weight(1f)
        ) { pageIdx ->
            val pageCard = targets.getOrNull(pageIdx)
            val pageCloze = remember(pageCard?.keyHash) {
                if (pageCard == null) ""
                else if (pageCard.keyHash == current?.keyHash) clozeSentence
                else {
                    val escaped = Regex.escape(pageCard.word.trim())
                    val rx = Regex("\\b$escaped\\w*\\b", RegexOption.IGNORE_CASE)
                    if (rx.containsMatchIn(pageCard.exampleEn)) rx.replace(pageCard.exampleEn, "______") else pageCard.exampleEn
                }
            }
            val isActivePage = pageIdx == index
            val pageStatus = if (isActivePage) status else null
            val pageHint = if (isActivePage) showHint else false
            if (pageCard == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(24.dp)).padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BasicText(if (targets.isEmpty()) "当前词书缺少例句，可先用 AI 批量补全" else "语境填空完成", style = TextStyle(color = t.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold))
                        if (targets.isNotEmpty()) {
                            BasicText("正确完成 $solvedCount / ${targets.size}", style = TextStyle(color = t.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
                        }
                        Box(
                            modifier = Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(999.dp)).background(t.accent)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onBack() }
                                .padding(horizontal = 24.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) { BasicText("返回主页", maxLines = 1, softWrap = false, style = TextStyle(color = t.onAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)) }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().edgeFadeVertical(topFraction = 0.01f, bottomFraction = 0.04f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(24.dp)).padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BasicText("例句挖空", style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
                        BasicText(pageCloze, style = TextStyle(color = t.ink, fontSize = 19.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold))
                        if (pageCard.exampleZh.isNotBlank()) {
                            BasicText(pageCard.exampleZh, style = TextStyle(color = t.muted, fontSize = 13.sp, lineHeight = 20.sp))
                        }
                        BasicText(
                            text = "提示释义：${pageCard.coreMeanings.joinToString("；").ifBlank { pageCard.explanation.take(36) }}",
                            style = TextStyle(color = t.inkSecondary, fontSize = 12.5.sp)
                        )
                        AnimatedVisibility(
                            visible = pageHint,
                            enter = expandVertically(spring(dampingRatio = Spring.DampingRatioLowBouncy)) + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            val w = pageCard.word.trim()
                            val anchor = if (w.length >= 2) "${w.first()}…${w.last()}" else w
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(t.accentTonal)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSpeak(w) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BasicText(
                                    text = "锚点：$anchor  ${pageCard.phonetic}",
                                    style = TextStyle(color = t.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).vocabSurface(shape = RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        BasicTextField(
                            value = input,
                            onValueChange = { input = it; if (status == false) status = null },
                            singleLine = true,
                            enabled = isActivePage && pageStatus != true,
                            textStyle = TextStyle(color = t.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                            cursorBrush = SolidColor(t.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                if (input.isEmpty()) BasicText("填入缺失的单词", style = TextStyle(color = t.muted, fontSize = 15.sp))
                                inner()
                            }
                        )
                    }

                    AnimatedVisibility(visible = pageStatus != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                        when (pageStatus) {
                            false -> BasicText("还不准确，可点「提示」查看首尾锚点与读音", style = TextStyle(color = t.again, fontSize = 13.sp))
                            true -> BasicText("正确 · ${pageCard.word}", style = TextStyle(color = t.good, fontSize = 14.sp, fontWeight = FontWeight.Bold))
                            null -> {}
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (pageStatus != true) {
                            Box(
                                modifier = Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).background(t.surfaceTonal)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        showHint = true; onSpeak(pageCard.word)
                                    }
                                    .padding(horizontal = 20.dp, vertical = 13.dp),
                                contentAlignment = Alignment.Center
                            ) { BasicText("提示", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)) }
                            Box(
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).background(t.accent)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { submit() }
                                    .padding(vertical = 13.dp),
                                contentAlignment = Alignment.Center
                            ) { Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    BasicText("校验", maxLines = 1, softWrap = false, style = TextStyle(color = t.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                                    if (hasHwKeyboard) KeycapHint("Enter", onAccent = true)
                                } }
                        } else {
                            Box(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).background(t.accent)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { index += 1 }
                                    .padding(vertical = 13.dp),
                                contentAlignment = Alignment.Center
                            ) { Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    BasicText(if (index + 1 >= targets.size) "查看结果" else "下一题 →", maxLines = 1, softWrap = false, style = TextStyle(color = t.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                                    if (hasHwKeyboard) KeycapHint("Enter", onAccent = true)
                                } }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}
