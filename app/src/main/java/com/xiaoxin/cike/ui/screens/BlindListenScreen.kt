package com.xiaoxin.cike.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.ui.components.KeycapHint
import com.xiaoxin.cike.ui.components.rememberHasHardwareKeyboard
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.edgeFadeVertical
import com.xiaoxin.cike.ui.theme.vocabSurface

/**
 * Audio-first blind listening reflex drill with sonar pulse rings, smooth progress bar,
 * and slide/fade question transitions.
 */
@Composable
fun BlindListenScreen(
    cards: List<WordCard>,
    pool: List<WordCard>,
    onSpeak: (String) -> Unit,
    onRecordOutcome: (String, Boolean, Long) -> Unit,
    onRecordConfusion: (String, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    val hasHwKeyboard = rememberHasHardwareKeyboard()
    val focusRequester = remember { FocusRequester() }
    val targets = remember(cards) { cards.filter { !it.isSlashed }.shuffled().take(15) }
    var index by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    var pickedKey by remember(index) { mutableStateOf<String?>(null) }
    var shownAtMs by remember(index) { mutableStateOf(System.currentTimeMillis()) }

    val progressTarget = if (targets.isEmpty()) 0f else (index.toFloat() / targets.size).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "blind-progress"
    )

    val sonarTransition = rememberInfiniteTransition(label = "blind-sonar")
    val ring1 by sonarTransition.animateFloat(
        initialValue = 0.72f, targetValue = 1.48f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "ring-1"
    )
    val ring1Alpha by sonarTransition.animateFloat(
        initialValue = 0.34f, targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "ring-1-alpha"
    )
    val ring2 by sonarTransition.animateFloat(
        initialValue = 0.62f, targetValue = 1.28f,
        animationSpec = infiniteRepeatable(tween(1800, delayMillis = 550, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "ring-2"
    )
    val ring2Alpha by sonarTransition.animateFloat(
        initialValue = 0.24f, targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(1800, delayMillis = 550, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "ring-2-alpha"
    )

    val current = targets.getOrNull(index)
    val options = remember(current?.keyHash) {
        if (current == null) emptyList()
        else {
            val distractors = pool
                .filter { it.keyHash != current.keyHash && !it.word.equals(current.word, ignoreCase = true) }
                .sortedBy {
                    val prefixBonus = if (it.word.take(2).equals(current.word.take(2), ignoreCase = true)) -5 else 0
                    prefixBonus + kotlin.math.abs(it.word.length - current.word.length)
                }
                .take(12)
                .shuffled()
                .take(3)
            (listOf(current) + distractors).shuffled()
        }
    }

    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    LaunchedEffect(current?.keyHash) {
        if (current != null) {
            shownAtMs = System.currentTimeMillis()
            onSpeak(current.word)
        }
    }

    BackHandler { onBack() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown || current == null) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.Spacebar -> { onSpeak(current.word); true }
                    Key.Enter -> { if (pickedKey != null) { index += 1; true } else false }
                    Key.One, Key.Two, Key.Three, Key.Four -> {
                        val idx = when (ev.key) { Key.One -> 0; Key.Two -> 1; Key.Three -> 2; else -> 3 }
                        val opt = options.getOrNull(idx)
                        if (pickedKey == null && opt != null) {
                            pickedKey = opt.keyHash
                            val elapsed = (System.currentTimeMillis() - shownAtMs).coerceIn(200L, 30_000L)
                            if (opt.keyHash == current.keyHash) {
                                correctCount += 1
                                onRecordOutcome(current.keyHash, true, elapsed)
                            } else {
                                onRecordOutcome(current.keyHash, false, elapsed)
                                onRecordConfusion(current.keyHash, opt.keyHash)
                            }
                            true
                        } else false
                    }
                    else -> false
                }
            }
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
                BasicText("听音抓词", style = TextStyle(color = t.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold))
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
            label = "blind-question-switch",
            modifier = Modifier.weight(1f)
        ) { pageIdx ->
            val pageCard = targets.getOrNull(pageIdx)
            val pageOptions = remember(pageCard?.keyHash) {
                if (pageCard == null) emptyList()
                else if (pageCard.keyHash == current?.keyHash) options
                else {
                    val distractors = pool
                        .filter { it.keyHash != pageCard.keyHash && !it.word.equals(pageCard.word, ignoreCase = true) }
                        .sortedBy {
                            val prefixBonus = if (it.word.take(2).equals(pageCard.word.take(2), ignoreCase = true)) -5 else 0
                            prefixBonus + kotlin.math.abs(it.word.length - pageCard.word.length)
                        }
                        .take(12).shuffled().take(3)
                    (listOf(pageCard) + distractors).shuffled()
                }
            }
            val isActivePage = pageIdx == index
            val pagePicked = if (isActivePage) pickedKey else null
            if (pageCard == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(24.dp)).padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BasicText(if (targets.isEmpty()) "暂无可练单词" else "盲听特训完成", style = TextStyle(color = t.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold))
                        if (targets.isNotEmpty()) {
                            BasicText("听辨命中 $correctCount / ${targets.size}", style = TextStyle(color = t.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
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
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Audio Hero with sonar pulse rings
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .vocabSurface(shape = RoundedCornerShape(26.dp))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSpeak(pageCard.word) }
                            .padding(vertical = 32.dp, horizontal = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(92.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .graphicsLayer { scaleX = ring1; scaleY = ring1; alpha = ring1Alpha }
                                    .border(2.dp, t.accent, CircleShape)
                            )
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .graphicsLayer { scaleX = ring2; scaleY = ring2; alpha = ring2Alpha }
                                    .border(1.6.dp, t.accent, CircleShape)
                            )
                            Box(
                                modifier = Modifier
                                    .size(66.dp)
                                    .clip(CircleShape)
                                    .background(t.accentTonal),
                                contentAlignment = Alignment.Center
                            ) {
                                BasicText("听", style = TextStyle(color = t.accent, fontSize = 24.sp, fontWeight = FontWeight.Bold))
                            }
                        }
                        if (pagePicked == null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                BasicText("点击重播读音 · 盲听选义", style = TextStyle(color = t.muted, fontSize = 13.5.sp))
                                if (hasHwKeyboard) KeycapHint("Space")
                            }
                        } else {
                            BasicText(pageCard.word, style = TextStyle(color = t.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold))
                            if (pageCard.phonetic.isNotBlank()) {
                                BasicText(pageCard.phonetic, style = TextStyle(color = t.muted, fontSize = 13.5.sp))
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        pageOptions.forEachIndexed { idx, opt ->
                            val isCorrect = opt.keyHash == pageCard.keyHash
                            val isPicked = pagePicked == opt.keyHash
                            val reveal = pagePicked != null
                            val bg by animateColorAsState(
                                targetValue = when {
                                    reveal && isCorrect -> t.good.copy(alpha = 0.16f)
                                    reveal && isPicked && !isCorrect -> t.again.copy(alpha = 0.16f)
                                    else -> Color.Transparent
                                },
                                animationSpec = tween(220),
                                label = "opt-bg"
                            )
                            val borderCol by animateColorAsState(
                                targetValue = when {
                                    reveal && isCorrect -> t.good
                                    reveal && isPicked && !isCorrect -> t.again
                                    else -> Color.Transparent
                                },
                                animationSpec = tween(220),
                                label = "opt-border"
                            )
                            val optScale by animateFloatAsState(
                                targetValue = if (isPicked) 0.985f else 1f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                label = "opt-scale"
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .graphicsLayer { scaleX = optScale; scaleY = optScale }
                                    .vocabSurface(shape = RoundedCornerShape(16.dp))
                                    .background(bg, RoundedCornerShape(16.dp))
                                    .border(if (borderCol != Color.Transparent) 1.5.dp else 0.dp, borderCol, RoundedCornerShape(16.dp))
                                    .clickable(enabled = isActivePage && pagePicked == null, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        pickedKey = opt.keyHash
                                        val elapsed = (System.currentTimeMillis() - shownAtMs).coerceIn(200L, 30_000L)
                                        if (isCorrect) {
                                            correctCount += 1
                                            onRecordOutcome(pageCard.keyHash, true, elapsed)
                                        } else {
                                            onRecordOutcome(pageCard.keyHash, false, elapsed)
                                            onRecordConfusion(pageCard.keyHash, opt.keyHash)
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BasicText(
                                        text = "${('A' + idx)}.  ${opt.coreMeanings.joinToString("；").ifBlank { opt.explanation.take(22) }}",
                                        style = TextStyle(color = t.ink, fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (hasHwKeyboard) {
                                        KeycapHint(label = "${idx + 1}", modifier = Modifier.padding(start = 10.dp))
                                    }
                                }
                            }
                        }

                        if (pagePicked != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(t.accent)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        index += 1
                                    }
                                    .padding(vertical = 13.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    BasicText(if (index + 1 >= targets.size) "查看结果" else "下一题 →", maxLines = 1, softWrap = false, style = TextStyle(color = t.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                                    if (hasHwKeyboard) KeycapHint("Enter", onAccent = true)
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}
