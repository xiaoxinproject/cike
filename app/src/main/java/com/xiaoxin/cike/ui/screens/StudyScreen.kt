package com.xiaoxin.cike.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.domain.fsrs.FsrsScheduler
import com.xiaoxin.cike.domain.fsrs.FsrsState
import com.xiaoxin.cike.domain.fsrs.ReviewRating
import com.xiaoxin.cike.domain.study.SpellingEvaluator
import com.xiaoxin.cike.domain.study.SpellingResult
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.VocabMotion
import com.xiaoxin.cike.ui.theme.vocabSurface

enum class StudyMode(val label: String) {
    FLASHCARD("闪卡"),
    CHOICE("四选一"),
    SPELLING("拼写")
}

@Composable
fun StudyScreen(
    card: WordCard?,
    allCards: List<WordCard>,
    progressIndex: Int,
    totalCount: Int,
    onRate: (ReviewRating) -> Unit,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    var studyMode by remember { mutableStateOf(StudyMode.FLASHCARD) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .vocabSurface(shape = RoundedCornerShape(999.dp), useTonalFill = true)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StudyMode.entries.forEach { m ->
                    val selected = m == studyMode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) t.surface else Color.Transparent)
                            .clickable { studyMode = m }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(
                            text = m.label,
                            style = TextStyle(
                                color = if (selected) t.accent else t.muted,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                BasicText("卡片 $progressIndex / $totalCount", style = TextStyle(color = t.muted, fontSize = 12.sp, fontFeatureSettings = "tnum"))
                BasicText(card?.chapter ?: "", style = TextStyle(color = t.muted, fontSize = 12.sp))
            }
            val fraction = if (totalCount > 0) progressIndex.toFloat() / totalCount else 0f
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(t.border)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceIn(0f, 1f))
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(t.accent)
                )
            }
        }

        if (card == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .vocabSurface(),
                contentAlignment = Alignment.Center
            ) {
                BasicText("今日复习已完成", style = TextStyle(color = t.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold))
            }
            Spacer(Modifier.height(76.dp))
        } else {
            when (studyMode) {
                StudyMode.FLASHCARD -> FlashcardContent(card, onRate, onSpeak)
                StudyMode.CHOICE -> ChoiceQuizContent(card, allCards, onRate, onSpeak)
                StudyMode.SPELLING -> SpellingContent(card, onRate, onSpeak)
            }
        }
    }
}

@Composable
private fun FlashcardContent(
    card: WordCard,
    onRate: (ReviewRating) -> Unit,
    onSpeak: (String) -> Unit
) {
    val t = LocalVocabTokens.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current.density

    var revealed by remember(card.keyHash) { mutableStateOf(false) }
    var dragX by remember(card.keyHash) { mutableFloatStateOf(0f) }

    val flipAngle by animateFloatAsState(
        targetValue = if (revealed) 180f else 0f,
        animationSpec = VocabMotion.CardFlipSpring,
        label = "card-flip"
    )
    val animatedDragX by animateFloatAsState(
        targetValue = dragX,
        animationSpec = VocabMotion.CrispSpring,
        label = "card-drag"
    )
    val state = FsrsState(card.stability, card.difficulty, card.reps, card.lapses, 0.0, card.dueAtEpochMs)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Spacebar, Key.Enter -> { revealed = !revealed; true }
                    Key.One -> { onRate(ReviewRating.AGAIN); true }
                    Key.Two -> { onRate(ReviewRating.HARD); true }
                    Key.Three -> { onRate(ReviewRating.GOOD); true }
                    Key.Four -> { onRate(ReviewRating.EASY); true }
                    Key.R -> { onSpeak(card.word); true }
                    else -> false
                }
            },
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .pointerInput(card.keyHash) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                dragX > 220f -> {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRate(ReviewRating.GOOD)
                                }
                                dragX < -220f -> {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRate(ReviewRating.AGAIN)
                                }
                            }
                            dragX = 0f
                        },
                        onDragCancel = { dragX = 0f },
                        onHorizontalDrag = { _, delta -> dragX += delta }
                    )
                }
                .graphicsLayer {
                    translationX = animatedDragX
                    rotationZ = (animatedDragX / 45f).coerceIn(-8f, 8f)
                    rotationY = flipAngle
                    cameraDistance = 12f * density
                }
                .vocabSurface(shape = RoundedCornerShape(26.dp))
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    revealed = !revealed
                }
                .padding(28.dp),
            contentAlignment = Alignment.Center
        ) {
            if (flipAngle <= 90f) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (card.tags.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(t.accentTonal)
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            BasicText(card.tags.joinToString(" · "), style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                    BasicText(card.word, style = TextStyle(color = t.ink, fontSize = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp))
                    if (card.phonetic.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(t.surfaceTonal)
                                .clickable { onSpeak(card.word) }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            BasicText("${card.phonetic}  🔊", style = TextStyle(color = t.inkSecondary, fontSize = 14.sp))
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().graphicsLayer { rotationY = 180f },
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        BasicText(card.word, style = TextStyle(color = t.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold))
                        Spacer(Modifier.height(10.dp))
                        BasicText(card.explanation.ifBlank { card.coreMeanings.joinToString("；") }, style = TextStyle(color = t.inkSecondary, fontSize = 16.sp, lineHeight = 25.sp))
                        if (card.exampleEn.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            BasicText(card.exampleEn, style = TextStyle(color = t.muted, fontSize = 14.sp, lineHeight = 22.sp))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        BasicText("难度 %.1f".format(state.difficulty), style = TextStyle(color = t.muted, fontSize = 12.sp, fontFeatureSettings = "tnum"))
                        BasicText("复习 ${state.reps} 次", style = TextStyle(color = t.muted, fontSize = 12.sp, fontFeatureSettings = "tnum"))
                    }
                }
            }
        }

        RatingBar(state = state, onRate = onRate)
        Spacer(Modifier.height(62.dp))
    }
}

@Composable
private fun ChoiceQuizContent(
    card: WordCard,
    allCards: List<WordCard>,
    onRate: (ReviewRating) -> Unit,
    onSpeak: (String) -> Unit
) {
    val t = LocalVocabTokens.current
    val options = remember(card.keyHash, allCards.size) {
        val correctText = card.coreMeanings.joinToString("；").ifBlank { card.explanation.take(20) }
        val distractors = allCards
            .filter { it.keyHash != card.keyHash }
            .map { it.coreMeanings.joinToString("；").ifBlank { it.explanation.take(20) } }
            .distinct()
            .filter { it != correctText }
            .shuffled()
            .take(3)
        (listOf(correctText to true) + distractors.map { it to false }).shuffled()
    }
    var pickedIndex by remember(card.keyHash) { mutableStateOf<Int?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(shape = RoundedCornerShape(24.dp))
                .clickable { onSpeak(card.word) }
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BasicText(card.word, style = TextStyle(color = t.ink, fontSize = 36.sp, fontWeight = FontWeight.Bold))
            if (card.phonetic.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                BasicText("${card.phonetic}  🔊", style = TextStyle(color = t.muted, fontSize = 14.sp))
            }
        }

        options.forEachIndexed { idx, (label, isCorrect) ->
            val picked = pickedIndex == idx
            val showReveal = pickedIndex != null
            val borderColor = when {
                showReveal && isCorrect -> t.good
                picked && !isCorrect -> t.again
                else -> Color.Transparent
            }
            val bgColor = when {
                showReveal && isCorrect -> t.good.copy(alpha = 0.14f)
                picked && !isCorrect -> t.again.copy(alpha = 0.14f)
                else -> Color.Transparent
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .vocabSurface(shape = RoundedCornerShape(16.dp))
                    .background(bgColor, RoundedCornerShape(16.dp))
                    .border(if (borderColor != Color.Transparent) 1.5.dp else 0.dp, borderColor, RoundedCornerShape(16.dp))
                    .clickable(enabled = pickedIndex == null) { pickedIndex = idx }
                    .padding(horizontal = 18.dp, vertical = 15.dp)
            ) {
                BasicText("${('A' + idx)}.  $label", style = TextStyle(color = t.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium))
            }
        }

        if (pickedIndex != null) {
            val wasCorrect = options[pickedIndex!!].second
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (wasCorrect) t.good else t.again)
                    .clickable { onRate(if (wasCorrect) ReviewRating.GOOD else ReviewRating.AGAIN) }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicText(
                    if (wasCorrect) "回答正确 · 下一词 →" else "已记入错词 · 下一词 →",
                    style = TextStyle(color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                )
            }
        }
        Spacer(Modifier.height(74.dp))
    }
}

@Composable
private fun SpellingContent(
    card: WordCard,
    onRate: (ReviewRating) -> Unit,
    onSpeak: (String) -> Unit
) {
    val t = LocalVocabTokens.current
    var input by remember(card.keyHash) { mutableStateOf("") }
    var result by remember(card.keyHash) { mutableStateOf<SpellingResult?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(shape = RoundedCornerShape(24.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BasicText("根据释义拼写单词", style = TextStyle(color = t.muted, fontSize = 12.5.sp))
            BasicText(card.explanation.ifBlank { card.coreMeanings.joinToString("；") }, style = TextStyle(color = t.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp))
            if (card.phonetic.isNotBlank()) {
                BasicText("${card.phonetic}  🔊", style = TextStyle(color = t.accent, fontSize = 13.5.sp), modifier = Modifier.clickable { onSpeak(card.word) })
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(shape = RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            BasicTextField(
                value = input,
                onValueChange = { input = it; if (result != null) result = null },
                singleLine = true,
                textStyle = TextStyle(color = t.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                cursorBrush = SolidColor(t.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { result = SpellingEvaluator.evaluate(input, card.word) }),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (input.isEmpty()) BasicText("在此输入英文拼写...", style = TextStyle(color = t.muted, fontSize = 17.sp))
                    inner()
                }
            )
        }

        val currentResult = result
        if (currentResult == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(t.accent)
                    .clickable { result = SpellingEvaluator.evaluate(input, card.word) }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicText("校验拼写", style = TextStyle(color = t.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
            }
        } else {
            val (msg, col, rating) = when (currentResult) {
                SpellingResult.EXACT -> Triple("拼写完全正确：${card.word}", t.good, ReviewRating.GOOD)
                SpellingResult.CLOSE -> Triple("接近正确！标准拼写：${card.word}", t.hard, ReviewRating.HARD)
                SpellingResult.WRONG -> Triple("拼写有误，正确为：${card.word}", t.again, ReviewRating.AGAIN)
            }
            Column(
                modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(16.dp), useTonalFill = true).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BasicText(msg, style = TextStyle(color = col, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(col).clickable { onRate(rating) }.padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("继续下一词 →", style = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                }
            }
        }
        Spacer(Modifier.height(74.dp))
    }
}

@Composable
private fun RatingBar(state: FsrsState, onRate: (ReviewRating) -> Unit) {
    val t = LocalVocabTokens.current
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(999.dp)).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(
            ReviewRating.AGAIN to t.again,
            ReviewRating.HARD to t.hard,
            ReviewRating.GOOD to t.good,
            ReviewRating.EASY to t.easy
        ).forEach { (rating, color) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(color.copy(alpha = 0.14f))
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRate(rating)
                    }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BasicText(rating.label, style = TextStyle(color = color, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold))
                BasicText(FsrsScheduler.formatIntervalPreview(state, rating), style = TextStyle(color = t.muted, fontSize = 11.sp, fontFeatureSettings = "tnum"))
            }
        }
    }
}
