package com.xiaoxin.cike.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import kotlin.math.abs

enum class StudyMode(val label: String) {
    FLASHCARD("闪卡"),
    CHOICE("四选一"),
    SPELLING("拼写")
}

@Composable
fun StudyScreen(
    bookTitle: String,
    card: WordCard?,
    allCards: List<WordCard>,
    progressIndex: Int,
    totalCount: Int,
    autoSpeak: Boolean,
    onBack: () -> Unit,
    onRate: (ReviewRating) -> Unit,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    var studyMode by remember { mutableStateOf(StudyMode.FLASHCARD) }

    BackHandler(onBack = onBack)

    LaunchedEffect(card?.keyHash, autoSpeak) {
        if (autoSpeak && card != null) onSpeak(card.word)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .vocabSurface(shape = RoundedCornerShape(999.dp))
                        .clickable { onBack() }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    BasicText("← 返回", style = TextStyle(color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium))
                }
                BasicText(bookTitle, style = TextStyle(color = t.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                BasicText("$progressIndex / $totalCount", style = TextStyle(color = t.muted, fontSize = 12.5.sp, fontFeatureSettings = "tnum"))
            }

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

            val fraction = if (totalCount > 0) progressIndex.toFloat() / totalCount else 0f
            val animFrac by animateFloatAsState(
                targetValue = fraction.coerceIn(0f, 1f),
                animationSpec = VocabMotion.CrispSpring,
                label = "progress-frac"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(t.border)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animFrac)
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(t.accent)
                )
            }
        }

        AnimatedContent(
            targetState = card,
            transitionSpec = {
                (slideInHorizontally(tween(240)) { it / 3 } + fadeIn(tween(200)))
                    .togetherWith(slideOutHorizontally(tween(220)) { -it / 3 } + fadeOut(tween(180)))
            },
            label = "word-transition",
            modifier = Modifier.weight(1f).padding(top = 18.dp)
        ) { targetCard ->
            if (targetCard == null) {
                Box(
                    modifier = Modifier.fillMaxSize().vocabSurface(),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("已完成", style = TextStyle(color = t.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold))
                }
            } else {
                when (studyMode) {
                    StudyMode.FLASHCARD -> FlashcardContent(targetCard, onRate, onSpeak)
                    StudyMode.CHOICE -> ChoiceQuizContent(targetCard, allCards, onRate, onSpeak) { studyMode = StudyMode.FLASHCARD }
                    StudyMode.SPELLING -> SpellingContent(targetCard, onRate, onSpeak)
                }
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
    val focusRequester = remember { FocusRequester() }

    var revealed by remember(card.keyHash) { mutableStateOf(false) }
    var dragX by remember(card.keyHash) { mutableFloatStateOf(0f) }

    LaunchedEffect(card.keyHash) {
        runCatching { focusRequester.requestFocus() }
    }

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
    val cardInteraction = remember(card.keyHash) { MutableInteractionSource() }
    val isCardPressed by cardInteraction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isCardPressed) 0.985f else 1f,
        animationSpec = VocabMotion.CrispSpring,
        label = "card-press-scale"
    )
    val dragRatio = (abs(animatedDragX) / 220f).coerceIn(0f, 1f)
    val state = FsrsState(card.stability, card.difficulty, card.reps, card.lapses, 0.0, card.dueAtEpochMs)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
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
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentAlignment = Alignment.Center
        ) {
            // Backing card dynamically rises and scales up as user drags top card
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .height(344.dp)
                    .graphicsLayer {
                        val s = 0.94f + 0.06f * dragRatio
                        scaleX = s
                        scaleY = s
                        translationY = 16f * (1f - dragRatio)
                        alpha = 0.45f + 0.45f * dragRatio
                    }
                    .vocabSurface(shape = RoundedCornerShape(26.dp), useTonalFill = true)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(352.dp)
                    .pointerInput(card.keyHash) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                when {
                                    dragX > 180f -> {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onRate(ReviewRating.GOOD)
                                    }
                                    dragX < -180f -> {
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
                        scaleX = pressScale
                        scaleY = pressScale
                        translationX = animatedDragX
                        rotationZ = (animatedDragX / 42f).coerceIn(-8f, 8f)
                        rotationY = flipAngle
                        cameraDistance = 12f * density
                    }
                    .vocabSurface(shape = RoundedCornerShape(26.dp))
                    .clickable(
                        interactionSource = cardInteraction,
                        indication = null
                    ) {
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
                            Spacer(Modifier.height(18.dp))
                        }
                        BasicText(card.word, style = TextStyle(color = t.ink, fontSize = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp))
                        Spacer(Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(t.surfaceTonal)
                                .clickable { onSpeak(card.word) }
                                .padding(horizontal = 16.dp, vertical = 7.dp)
                        ) {
                            BasicText(
                                text = if (card.phonetic.isNotBlank()) "${card.phonetic}  🔊" else "发音  🔊",
                                style = TextStyle(color = t.inkSecondary, fontSize = 14.sp)
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().graphicsLayer { rotationY = 180f },
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BasicText(card.word, style = TextStyle(color = t.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(t.surfaceTonal)
                                        .clickable { onSpeak(card.word) }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    BasicText("🔊", style = TextStyle(fontSize = 14.sp))
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            BasicText(card.explanation.ifBlank { card.coreMeanings.joinToString("；") }, style = TextStyle(color = t.inkSecondary, fontSize = 16.sp, lineHeight = 25.sp))
                            if (card.exampleEn.isNotBlank()) {
                                Spacer(Modifier.height(14.dp))
                                BasicText(card.exampleEn, style = TextStyle(color = t.muted, fontSize = 14.sp, lineHeight = 22.sp))
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            BasicText("难度 %.1f".format(state.difficulty), style = TextStyle(color = t.muted, fontSize = 12.sp, fontFeatureSettings = "tnum"))
                            BasicText("复习 ${state.reps}", style = TextStyle(color = t.muted, fontSize = 12.sp, fontFeatureSettings = "tnum"))
                        }
                    }
                }
            }
        }

        RatingBar(state = state, onRate = onRate)
    }
}

@Composable
private fun ChoiceQuizContent(
    card: WordCard,
    allCards: List<WordCard>,
    onRate: (ReviewRating) -> Unit,
    onSpeak: (String) -> Unit,
    onSwitchToFlashcard: () -> Unit
) {
    val t = LocalVocabTokens.current
    if (allCards.size < 4) {
        Box(
            modifier = Modifier.fillMaxSize().vocabSurface().padding(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                BasicText("当前词书不足 4 词", style = TextStyle(color = t.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(t.accent)
                        .clickable { onSwitchToFlashcard() }
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    BasicText("切回闪卡", style = TextStyle(color = t.onAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                }
            }
        }
        return
    }

    val focusRequester = remember { FocusRequester() }
    val options = remember(card.keyHash, allCards) {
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

    LaunchedEffect(card.keyHash) {
        runCatching { focusRequester.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.A, Key.One -> { if (pickedIndex == null && options.isNotEmpty()) pickedIndex = 0; true }
                    Key.B, Key.Two -> { if (pickedIndex == null && options.size > 1) pickedIndex = 1; true }
                    Key.C, Key.Three -> { if (pickedIndex == null && options.size > 2) pickedIndex = 2; true }
                    Key.D, Key.Four -> { if (pickedIndex == null && options.size > 3) pickedIndex = 3; true }
                    Key.Spacebar, Key.Enter -> {
                        pickedIndex?.let { idx ->
                            onRate(if (options[idx].second) ReviewRating.GOOD else ReviewRating.AGAIN)
                        }
                        true
                    }
                    Key.R -> { onSpeak(card.word); true }
                    else -> false
                }
            },
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(shape = RoundedCornerShape(24.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSpeak(card.word) }
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BasicText(card.word, style = TextStyle(color = t.ink, fontSize = 36.sp, fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(6.dp))
            BasicText(
                text = if (card.phonetic.isNotBlank()) "${card.phonetic}  🔊" else "🔊",
                style = TextStyle(color = t.muted, fontSize = 14.sp)
            )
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
                    .clickable(enabled = pickedIndex == null, interactionSource = remember { MutableInteractionSource() }, indication = null) { pickedIndex = idx }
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
                BasicText("下一词 →", style = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
            }
        }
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

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(shape = RoundedCornerShape(24.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BasicText(card.explanation.ifBlank { card.coreMeanings.joinToString("；") }, style = TextStyle(color = t.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp))
            BasicText(
                text = if (card.phonetic.isNotBlank()) "${card.phonetic}  🔊" else "🔊",
                style = TextStyle(color = t.accent, fontSize = 13.5.sp),
                modifier = Modifier.clickable { onSpeak(card.word) }
            )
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
                    if (input.isEmpty()) BasicText("输入拼写", style = TextStyle(color = t.muted, fontSize = 17.sp))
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
                BasicText("校验", style = TextStyle(color = t.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
            }
        } else {
            val (msg, col, rating) = when (currentResult) {
                SpellingResult.EXACT -> Triple(card.word, t.good, ReviewRating.GOOD)
                SpellingResult.CLOSE -> Triple("接近 · ${card.word}", t.hard, ReviewRating.HARD)
                SpellingResult.WRONG -> Triple(card.word, t.again, ReviewRating.AGAIN)
            }
            Column(
                modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(16.dp), useTonalFill = true).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BasicText(msg, style = TextStyle(color = col, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(col).clickable { onRate(rating) }.padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("下一词 →", style = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                }
            }
        }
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
