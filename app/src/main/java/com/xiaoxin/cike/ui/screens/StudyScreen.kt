package com.xiaoxin.cike.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.domain.study.ChoiceOptionItem
import com.xiaoxin.cike.domain.study.ReviewHistoryEntry
import com.xiaoxin.cike.domain.study.SessionPhase
import com.xiaoxin.cike.domain.study.SessionWordState
import com.xiaoxin.cike.domain.study.WordStage
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.vocabSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Adaptive study screen (NO manual mode tabs):
 * - First encounter: 4-choice (auto-advance on first-try correct; on wrong, reveals clicked option's English,
 *   highlights correct answer, lets user inspect unclicked options' English, and requires manual "下一词 →").
 * - After passing 4-choice: Recognition mode (English word only, 模糊 / 认识 -> 我记错了 / 下一词).
 * - Two consecutive recognition progresses mark a word mastered for the current round.
 * - Swipe right anywhere to peek at previously studied words; swipe left to return.
 * - Round summary offers Spelling (all words or wrong words) or Finish Round.
 * - Spelling requires exact correct spelling to advance (no skip/next button).
 * - Independent Spelling summary completes the round and feeds cross-round memory-curve scheduling.
 */
@Composable
fun StudyScreen(
    bookTitle: String,
    roundCards: List<WordCard>,
    allBookCards: List<WordCard>,
    autoSpeak: Boolean,
    onBack: () -> Unit,
    onToggleStar: (cardKeyHash: String, starred: Boolean) -> Unit = { _, _ -> },
    onRecordOutcome: (cardKeyHash: String, isCorrect: Boolean) -> Unit,
    onCompleteRound: (roundResults: Map<String, Int>) -> Unit,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    val scope = rememberCoroutineScope()

    val wordStates = remember(roundCards) {
        mutableStateListOf<SessionWordState>().apply {
            addAll(roundCards.map { SessionWordState(card = it) })
        }
    }
    val queue = remember(roundCards) {
        mutableStateListOf<String>().apply {
            addAll(roundCards.map { it.keyHash })
        }
    }
    val history = remember(roundCards) { mutableStateListOf<ReviewHistoryEntry>() }

    var phase by remember(roundCards) { mutableStateOf(SessionPhase.LEARNING) }
    var historyOffset by remember(roundCards) { mutableIntStateOf(0) } // 0 = active card, 1 = prev, 2 = prev-2...
    var spellingTargets by remember(roundCards) { mutableStateOf<List<WordCard>>(emptyList()) }
    var spellingIndex by remember(roundCards) { mutableIntStateOf(0) }
    var spellingAttempts by remember(roundCards) { mutableIntStateOf(0) }
    var dragAccum by remember { mutableFloatStateOf(0f) }

    val currentKey = queue.firstOrNull()
    val currentState = wordStates.firstOrNull { it.card.keyHash == currentKey }
    val masteredCount = wordStates.count { it.masteredInRound }
    val totalCount = wordStates.size
    val wrongWords = wordStates.filter { it.missedInRound }.map { it.card }
    val totalErrors = wordStates.sumOf { it.errorsInRound }

    val viewingHistoryEntry = if (historyOffset > 0) {
        history.getOrNull(history.size - historyOffset)
    } else null

    BackHandler {
        if (historyOffset > 0) historyOffset = 0 else onBack()
    }

    LaunchedEffect(currentState?.card?.keyHash, phase, historyOffset, autoSpeak) {
        if (autoSpeak && historyOffset == 0 && phase == SessionPhase.LEARNING && currentState != null) {
            onSpeak(currentState.card.word)
        }
    }

    fun finishRoundAndExit() {
        val resultMap = wordStates.associate { it.card.keyHash to it.errorsInRound }
        onCompleteRound(resultMap)
    }

    fun advanceQueue(reinsertDistance: Int? = null) {
        val head = queue.removeFirstOrNull() ?: return
        if (reinsertDistance != null) {
            val idx = reinsertDistance.coerceIn(0, queue.size)
            queue.add(idx, head)
        }
        if (queue.isEmpty()) {
            phase = SessionPhase.ROUND_SUMMARY
        }
    }

    fun updateState(keyHash: String, transform: (SessionWordState) -> SessionWordState) {
        val idx = wordStates.indexOfFirst { it.card.keyHash == keyHash }
        if (idx >= 0) wordStates[idx] = transform(wordStates[idx])
    }

    if (totalCount == 0) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BasicText("当前词书暂无可学习单词", style = TextStyle(color = t.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(t.accent)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onBack() }
                    .padding(horizontal = 24.dp, vertical = 11.dp)
            ) {
                BasicText("返回主页", style = TextStyle(color = t.onAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
            .pointerInput(phase, history.size, historyOffset) {
                if (phase != SessionPhase.LEARNING) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onHorizontalDrag = { _, delta -> dragAccum += delta },
                    onDragEnd = {
                        if (dragAccum > 95f && historyOffset < history.size) {
                            historyOffset += 1
                        } else if (dragAccum < -95f && historyOffset > 0) {
                            historyOffset -= 1
                        }
                        dragAccum = 0f
                    },
                    onDragCancel = { dragAccum = 0f }
                )
            }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Minimal top header (NO mode tabs)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val isSummaryPhase = phase == SessionPhase.ROUND_SUMMARY || phase == SessionPhase.SPELLING_SUMMARY
            if (isSummaryPhase) {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                    BasicText(bookTitle, style = TextStyle(color = t.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .vocabSurface(shape = RoundedCornerShape(999.dp))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                if (historyOffset > 0) historyOffset = 0 else onBack()
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        BasicText(
                            text = if (historyOffset > 0) "← 当前词" else "← 返回",
                            style = TextStyle(color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        )
                    }
                    BasicText(bookTitle, style = TextStyle(color = t.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        val activeCard = if (phase == SessionPhase.LEARNING) currentState?.card else spellingTargets.getOrNull(spellingIndex)
                        if (activeCard != null) {
                            val isStar = activeCard.isStarred
                            BasicText(
                                text = if (isStar) "★" else "☆",
                                style = TextStyle(color = if (isStar) Color(0xFFD97706) else t.muted, fontSize = 20.sp),
                                modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    onToggleStar(activeCard.keyHash, !isStar)
                                }
                            )
                        }
                        val counterText = if (phase == SessionPhase.LEARNING) "$masteredCount / $totalCount"
                        else "${(spellingIndex + 1).coerceAtMost(spellingTargets.size)} / ${spellingTargets.size}"
                        BasicText(counterText, style = TextStyle(color = t.muted, fontSize = 12.5.sp, fontFeatureSettings = "tnum"))
                    }
                }
            }

            if (phase == SessionPhase.LEARNING || phase == SessionPhase.SPELLING) {
                val frac = when (phase) {
                    SessionPhase.LEARNING -> if (totalCount > 0) masteredCount.toFloat() / totalCount else 0f
                    SessionPhase.SPELLING -> if (spellingTargets.isNotEmpty()) spellingIndex.toFloat() / spellingTargets.size else 0f
                    else -> 1f
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(t.border)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac.coerceIn(0f, 1f))
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(t.accent)
                    )
                }
            }
        }

        // Main content area
        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 14.dp)) {
            when {
                viewingHistoryEntry != null -> {
                    HistoryPeekCard(
                        entry = viewingHistoryEntry,
                        onSpeak = onSpeak,
                        onReturn = { historyOffset = 0 }
                    )
                }
                phase == SessionPhase.LEARNING && currentState != null -> {
                    AnimatedContent(
                        targetState = Pair(currentState.card.keyHash, currentState.stage),
                        transitionSpec = {
                            (slideInHorizontally(tween(240)) { it / 4 } + fadeIn(tween(180)))
                                .togetherWith(slideOutHorizontally(tween(200)) { -it / 4 } + fadeOut(tween(160)))
                        },
                        label = "adaptive-card"
                    ) { (_, stage) ->
                        when (stage) {
                            WordStage.CHOICE -> AdaptiveChoiceCard(
                                state = currentState,
                                pool = allBookCards.ifEmpty { roundCards },
                                onSpeak = onSpeak,
                                onPassFirstTry = {
                                    onRecordOutcome(currentState.card.keyHash, true)
                                    history.add(
                                        ReviewHistoryEntry(
                                            card = currentState.card,
                                            stage = WordStage.CHOICE,
                                            wasCorrect = true,
                                            note = "四选一 · 一次答对"
                                        )
                                    )
                                    updateState(currentState.card.keyHash) {
                                        it.copy(stage = WordStage.RECOGNITION)
                                    }
                                    scope.launch {
                                        delay(320L)
                                        advanceQueue(reinsertDistance = 2)
                                    }
                                },
                                onWrongThenNext = {
                                    onRecordOutcome(currentState.card.keyHash, false)
                                    history.add(
                                        ReviewHistoryEntry(
                                            card = currentState.card,
                                            stage = WordStage.CHOICE,
                                            wasCorrect = false,
                                            note = "四选一 · 答错"
                                        )
                                    )
                                    updateState(currentState.card.keyHash) {
                                        it.copy(
                                            stage = WordStage.CHOICE,
                                            recognitionStreak = 0,
                                            missedInRound = true,
                                            errorsInRound = it.errorsInRound + 1
                                        )
                                    }
                                    advanceQueue(reinsertDistance = 1)
                                }
                            )
                            WordStage.RECOGNITION -> AdaptiveRecognitionCard(
                                state = currentState,
                                onSpeak = onSpeak,
                                onFuzzy = {
                                    onRecordOutcome(currentState.card.keyHash, false)
                                    history.add(
                                        ReviewHistoryEntry(
                                            card = currentState.card,
                                            stage = WordStage.RECOGNITION,
                                            wasCorrect = false,
                                            note = "识别 · 模糊退回四选一"
                                        )
                                    )
                                    updateState(currentState.card.keyHash) {
                                        it.copy(
                                            stage = WordStage.CHOICE,
                                            recognitionStreak = 0,
                                            missedInRound = true,
                                            errorsInRound = it.errorsInRound + 1
                                        )
                                    }
                                    advanceQueue(reinsertDistance = 1)
                                },
                                onRememberedMisread = {
                                    onRecordOutcome(currentState.card.keyHash, false)
                                    history.add(
                                        ReviewHistoryEntry(
                                            card = currentState.card,
                                            stage = WordStage.RECOGNITION,
                                            wasCorrect = false,
                                            note = "识别 · 我记错了"
                                        )
                                    )
                                    updateState(currentState.card.keyHash) {
                                        it.copy(
                                            stage = WordStage.CHOICE,
                                            recognitionStreak = 0,
                                            missedInRound = true,
                                            errorsInRound = it.errorsInRound + 1
                                        )
                                    }
                                    advanceQueue(reinsertDistance = 1)
                                },
                                onConfirmNext = {
                                    onRecordOutcome(currentState.card.keyHash, true)
                                    val newStreak = currentState.recognitionStreak + 1
                                    val mastered = newStreak >= 2
                                    history.add(
                                        ReviewHistoryEntry(
                                            card = currentState.card,
                                            stage = WordStage.RECOGNITION,
                                            wasCorrect = true,
                                            note = if (mastered) "已掌握（2/2）" else "认识进度（1/2）"
                                        )
                                    )
                                    updateState(currentState.card.keyHash) {
                                        it.copy(
                                            recognitionStreak = newStreak,
                                            masteredInRound = mastered
                                        )
                                    }
                                    if (mastered) {
                                        advanceQueue(reinsertDistance = null)
                                    } else {
                                        advanceQueue(reinsertDistance = 2)
                                    }
                                }
                            )
                        }
                    }
                }
                phase == SessionPhase.ROUND_SUMMARY -> {
                    RoundSummaryScreen(
                        totalWords = totalCount,
                        wrongWordsCount = wrongWords.size,
                        totalErrors = totalErrors,
                        onSpellAll = {
                            spellingTargets = wordStates.map { it.card }.shuffled()
                            spellingIndex = 0
                            spellingAttempts = 0
                            phase = SessionPhase.SPELLING
                        },
                        onSpellWrong = {
                            spellingTargets = wrongWords.shuffled()
                            spellingIndex = 0
                            spellingAttempts = 0
                            phase = SessionPhase.SPELLING
                        },
                        onFinishRound = { finishRoundAndExit() }
                    )
                }
                phase == SessionPhase.SPELLING -> {
                    val target = spellingTargets.getOrNull(spellingIndex)
                    if (target != null) {
                        MandatorySpellingCard(
                            card = target,
                            onSpeak = onSpeak,
                            onAttempt = { correct ->
                                spellingAttempts += 1
                                if (!correct) {
                                    updateState(target.keyHash) {
                                        it.copy(missedInRound = true, errorsInRound = it.errorsInRound + 1)
                                    }
                                }
                            },
                            onSolved = {
                                onRecordOutcome(target.keyHash, true)
                                scope.launch {
                                    delay(350L)
                                    if (spellingIndex + 1 >= spellingTargets.size) {
                                        phase = SessionPhase.SPELLING_SUMMARY
                                    } else {
                                        spellingIndex += 1
                                    }
                                }
                            }
                        )
                    }
                }
                phase == SessionPhase.SPELLING_SUMMARY -> {
                    SpellingSummaryScreen(
                        spelledCount = spellingTargets.size,
                        attempts = spellingAttempts,
                        onComplete = { finishRoundAndExit() }
                    )
                }
            }
        }
    }
}

@Composable
private fun AdaptiveChoiceCard(
    state: SessionWordState,
    pool: List<WordCard>,
    onSpeak: (String) -> Unit,
    onPassFirstTry: () -> Unit,
    onWrongThenNext: () -> Unit
) {
    val t = LocalVocabTokens.current
    val haptics = LocalHapticFeedback.current
    val card = state.card

    val options = remember(card.keyHash, pool) {
        val correctMeaning = card.coreMeanings.joinToString("；").ifBlank { card.explanation.take(22) }
        val distractors = pool
            .filter { it.keyHash != card.keyHash }
            .distinctBy { it.word.lowercase() }
            .shuffled()
            .take(3)
            .map {
                ChoiceOptionItem(
                    wordKeyHash = it.keyHash,
                    wordEnglish = it.word,
                    meaningText = it.coreMeanings.joinToString("；").ifBlank { it.explanation.take(22) },
                    isCorrect = false
                )
            }
        (listOf(ChoiceOptionItem(card.keyHash, card.word, correctMeaning, true)) + distractors).shuffled()
    }

    var wrongPicked by remember(card.keyHash) { mutableStateOf(false) }
    var firstCorrect by remember(card.keyHash) { mutableStateOf(false) }
    var revealedOptionKeys by remember(card.keyHash) { mutableStateOf(setOf<String>()) }
    var wrongKey by remember(card.keyHash) { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(shape = RoundedCornerShape(24.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSpeak(card.word) }
                .padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BasicText(card.word, style = TextStyle(color = t.ink, fontSize = 34.sp, fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(6.dp))
            BasicText(
                text = if (card.phonetic.isNotBlank()) "${card.phonetic}  🔊" else "🔊",
                style = TextStyle(color = t.muted, fontSize = 14.sp)
            )
        }

        options.forEachIndexed { idx, opt ->
            val isRevealed = opt.wordKeyHash in revealedOptionKeys
            val isWrongChoice = wrongKey == opt.wordKeyHash
            val highlightCorrect = (firstCorrect || wrongPicked) && opt.isCorrect

            val bg = when {
                highlightCorrect -> t.good.copy(alpha = 0.16f)
                isWrongChoice -> t.again.copy(alpha = 0.16f)
                else -> Color.Transparent
            }
            val borderCol = when {
                highlightCorrect -> t.good
                isWrongChoice -> t.again
                else -> Color.Transparent
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .vocabSurface(shape = RoundedCornerShape(16.dp))
                    .background(bg, RoundedCornerShape(16.dp))
                    .border(if (borderCol != Color.Transparent) 1.5.dp else 0.dp, borderCol, RoundedCornerShape(16.dp))
                    .clickable(
                        enabled = !firstCorrect,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (!wrongPicked) {
                            if (opt.isCorrect) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                firstCorrect = true
                                onPassFirstTry()
                            } else {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                wrongPicked = true
                                wrongKey = opt.wordKeyHash
                                revealedOptionKeys = revealedOptionKeys + opt.wordKeyHash
                            }
                        } else {
                            // After a wrong pick, clicking any other option reveals its original English word
                            revealedOptionKeys = revealedOptionKeys + opt.wordKeyHash
                        }
                    }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BasicText(
                    text = "${('A' + idx)}.  ${opt.meaningText}",
                    style = TextStyle(color = t.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                )
                if (wrongPicked && (isRevealed || opt.isCorrect)) {
                    BasicText(
                        text = opt.wordEnglish,
                        style = TextStyle(
                            color = if (opt.isCorrect) t.good else if (isWrongChoice) t.again else t.muted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }

        if (wrongPicked) {
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(t.accent)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onWrongThenNext() }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicText("下一词 →", style = TextStyle(color = t.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
            }
        }
    }
}

@Composable
private fun AdaptiveRecognitionCard(
    state: SessionWordState,
    onSpeak: (String) -> Unit,
    onFuzzy: () -> Unit,
    onRememberedMisread: () -> Unit,
    onConfirmNext: () -> Unit
) {
    val t = LocalVocabTokens.current
    val card = state.card
    var revealed by remember(card.keyHash) { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .vocabSurface(shape = RoundedCornerShape(26.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSpeak(card.word) }
                .padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BasicText(
                text = "掌握进度 ${state.recognitionStreak} / 2",
                style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
            )
            Spacer(Modifier.height(14.dp))
            BasicText(card.word, style = TextStyle(color = t.ink, fontSize = 38.sp, fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(8.dp))
            BasicText(
                text = if (card.phonetic.isNotBlank()) "${card.phonetic}  🔊" else "🔊",
                style = TextStyle(color = t.muted, fontSize = 14.sp)
            )

            if (revealed) {
                Spacer(Modifier.height(22.dp))
                BasicText(
                    text = card.explanation.ifBlank { card.coreMeanings.joinToString("；") },
                    style = TextStyle(color = t.inkSecondary, fontSize = 16.sp, lineHeight = 24.sp)
                )
                if (card.exampleEn.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    BasicText(
                        text = "${card.exampleEn}  🔊",
                        style = TextStyle(color = t.muted, fontSize = 13.5.sp, lineHeight = 21.sp),
                        modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSpeak(card.exampleEn) }
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (!revealed) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(t.hard.copy(alpha = 0.16f))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onFuzzy() }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("模糊", style = TextStyle(color = t.hard, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(t.good)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { revealed = true }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("认识", style = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(t.again.copy(alpha = 0.16f))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onRememberedMisread() }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("我记错了", style = TextStyle(color = t.again, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(t.accent)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onConfirmNext() }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("下一词 →", style = TextStyle(color = t.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }
}

@Composable
private fun HistoryPeekCard(
    entry: ReviewHistoryEntry,
    onSpeak: (String) -> Unit,
    onReturn: () -> Unit
) {
    val t = LocalVocabTokens.current
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .vocabSurface(shape = RoundedCornerShape(26.dp), useTonalFill = true)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSpeak(entry.card.word) }
                .padding(28.dp),
            verticalArrangement = Arrangement.Center
        ) {
            BasicText(
                text = "回看 · ${entry.note}",
                style = TextStyle(
                    color = if (entry.wasCorrect) t.good else t.again,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Spacer(Modifier.height(14.dp))
            BasicText(entry.card.word, style = TextStyle(color = t.ink, fontSize = 34.sp, fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(6.dp))
            BasicText(
                text = if (entry.card.phonetic.isNotBlank()) "${entry.card.phonetic}  🔊" else "🔊",
                style = TextStyle(color = t.muted, fontSize = 14.sp)
            )
            Spacer(Modifier.height(16.dp))
            BasicText(
                text = entry.card.explanation.ifBlank { entry.card.coreMeanings.joinToString("；") },
                style = TextStyle(color = t.inkSecondary, fontSize = 16.sp, lineHeight = 24.sp)
            )
            if (entry.card.exampleEn.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                BasicText(entry.card.exampleEn, style = TextStyle(color = t.muted, fontSize = 13.5.sp, lineHeight = 21.sp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(t.accent)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onReturn() }
                .padding(vertical = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            BasicText("返回当前词 →", style = TextStyle(color = t.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
        }
    }
}

@Composable
private fun MandatorySpellingCard(
    card: WordCard,
    onSpeak: (String) -> Unit,
    onAttempt: (Boolean) -> Unit,
    onSolved: () -> Unit
) {
    val t = LocalVocabTokens.current
    val focusRequester = remember { FocusRequester() }
    val targetWord = card.word.trim()
    var input by remember(card.keyHash) { mutableStateOf("") }
    var feedback by remember(card.keyHash) { mutableStateOf<Boolean?>(null) }
    var hintCount by remember(card.keyHash) { mutableIntStateOf(0) }

    LaunchedEffect(card.keyHash) {
        runCatching { focusRequester.requestFocus() }
    }

    fun submit() {
        val correct = input.trim().equals(targetWord, ignoreCase = true)
        feedback = correct
        onAttempt(correct)
        if (correct) onSolved()
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(shape = RoundedCornerShape(24.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BasicText("拼写巩固", style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
            BasicText(
                text = card.explanation.ifBlank { card.coreMeanings.joinToString("；") },
                style = TextStyle(color = t.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp)
            )
            BasicText(
                text = if (card.phonetic.isNotBlank()) "${card.phonetic}  🔊" else "🔊",
                style = TextStyle(color = t.accent, fontSize = 13.5.sp),
                modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSpeak(targetWord) }
            )
        }

        // Progressive letter-slot display
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
        ) {
            targetWord.forEachIndexed { idx, ch ->
                val typed = input.getOrNull(idx)
                val hinted = idx < hintCount
                val shown = when {
                    typed != null -> typed.toString()
                    hinted -> ch.toString()
                    else -> ""
                }
                val slotBorder = when {
                    feedback == true -> t.good
                    feedback == false && typed != null && !typed.equals(ch, ignoreCase = true) -> t.again
                    typed != null -> t.accent
                    else -> t.border
                }
                Box(
                    modifier = Modifier
                        .width(22.dp)
                        .height(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (hinted && typed == null) t.accentTonal else t.surface)
                        .border(1.dp, slotBorder, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        text = shown,
                        style = TextStyle(
                            color = if (hinted && typed == null) t.accent else t.ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(shape = RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            BasicTextField(
                value = input,
                onValueChange = {
                    input = it.take(targetWord.length + 4)
                    if (feedback == false) feedback = null
                },
                singleLine = true,
                enabled = feedback != true,
                textStyle = TextStyle(color = t.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                cursorBrush = SolidColor(t.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                decorationBox = { inner ->
                    if (input.isEmpty()) BasicText("输入拼写（${targetWord.length} 字母）", style = TextStyle(color = t.muted, fontSize = 15.sp))
                    inner()
                }
            )
        }

        if (feedback == false) {
            BasicText("再试一次，可点「提示 +1」揭开字母", style = TextStyle(color = t.again, fontSize = 13.sp, fontWeight = FontWeight.Medium))
        } else if (feedback == true) {
            BasicText("正确", style = TextStyle(color = t.good, fontSize = 14.sp, fontWeight = FontWeight.Bold))
        }

        if (feedback != true) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(t.surfaceTonal)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            hintCount = (hintCount + 1).coerceAtMost(targetWord.length)
                        }
                        .padding(horizontal = 18.dp, vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("提示 +1", style = TextStyle(color = t.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(t.accent)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { submit() }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("校验", style = TextStyle(color = t.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }
}

@Composable
private fun RoundSummaryScreen(
    totalWords: Int,
    wrongWordsCount: Int,
    totalErrors: Int,
    onSpellAll: () -> Unit,
    onSpellWrong: () -> Unit,
    onFinishRound: () -> Unit
) {
    val t = LocalVocabTokens.current
    val ease = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    val ringProgress = remember { Animatable(0f) }
    val cardAlpha = remember { Animatable(0f) }
    val lineWidthDp = remember { Animatable(0f) }
    val curveProgress = remember { Animatable(0f) }
    var showSpellSheet by remember { mutableStateOf(false) }

    val cleanRatio = if (totalWords > 0) ((totalWords - wrongWordsCount).coerceAtLeast(0).toFloat() / totalWords) else 1f

    LaunchedEffect(Unit) {
        ringProgress.animateTo(1f, tween(920, easing = ease))
    }
    LaunchedEffect(Unit) {
        delay(280L)
        lineWidthDp.animateTo(112f, tween(520, easing = ease))
    }
    LaunchedEffect(Unit) {
        delay(420L)
        cardAlpha.animateTo(1f, tween(520, easing = ease))
    }
    LaunchedEffect(Unit) {
        delay(620L)
        curveProgress.animateTo(1f, tween(880, easing = ease))
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(top = 12.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Dual-arc mastery orbit hero (NO duplicate app logo)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.size(128.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(128.dp)) {
                    val stroke = 7.dp.toPx()
                    val outerInset = stroke / 2f
                    val outerSize = size.width - stroke
                    drawArc(t.border, 0f, 360f, false, Offset(outerInset, outerInset), Size(outerSize, outerSize), style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(t.good, -90f, 360f * ringProgress.value, false, Offset(outerInset, outerInset), Size(outerSize, outerSize), style = Stroke(stroke, cap = StrokeCap.Round))

                    val innerPad = stroke * 2.1f
                    val innerSize = size.width - innerPad * 2f
                    drawArc(t.border, 0f, 360f, false, Offset(innerPad, innerPad), Size(innerSize, innerSize), style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(t.accent, -90f, 360f * cleanRatio * ringProgress.value, false, Offset(innerPad, innerPad), Size(innerSize, innerSize), style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    BasicText(
                        text = "${(totalWords * ringProgress.value).toInt()}",
                        style = TextStyle(color = t.ink, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum")
                    )
                    BasicText(
                        text = "全部掌握",
                        style = TextStyle(color = t.muted, fontSize = 10.5.sp)
                    )
                }
            }

            BasicText("本轮已掌握", style = TextStyle(color = t.ink, fontSize = 23.sp, fontWeight = FontWeight.Bold))
            Box(
                modifier = Modifier
                    .width(lineWidthDp.value.dp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, t.accent, Color.Transparent)))
            )
            BasicText("记忆曲线已更新", style = TextStyle(color = t.muted, fontSize = 11.5.sp, letterSpacing = 2.sp))
        }

        // Frosted Bento KPI card + memory curve sparkline
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = cardAlpha.value
                    translationY = (1f - cardAlpha.value) * 20f
                }
                .vocabSurface(shape = RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryStatTile("掌握", "$totalWords", t.good, Modifier.weight(1f))
                SummaryStatTile("错词", "$wrongWordsCount", t.again, Modifier.weight(1f))
                SummaryStatTile("出错", "$totalErrors", t.hard, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText("遗忘曲线巩固", style = TextStyle(color = t.muted, fontSize = 11.5.sp))
                Canvas(modifier = Modifier.width(146.dp).height(26.dp)) {
                    val full = Path().apply {
                        moveTo(2f, size.height * 0.88f)
                        cubicTo(size.width * 0.2f, size.height * 0.78f, size.width * 0.34f, size.height * 0.25f, size.width * 0.52f, size.height * 0.42f)
                        cubicTo(size.width * 0.7f, size.height * 0.55f, size.width * 0.84f, size.height * 0.14f, size.width - 2f, size.height * 0.22f)
                    }
                    val pm = PathMeasure().apply { setPath(full, false) }
                    val seg = Path()
                    pm.getSegment(0f, pm.length * curveProgress.value, seg, true)
                    drawPath(seg, t.accent, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round))
                }
            }
        }

        // Generous breathing room above merged spelling button + finish button
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(t.accent)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        if (wrongWordsCount > 0) showSpellSheet = true else onSpellAll()
                    }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicText("拼写本轮单词", style = TextStyle(color = t.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .vocabSurface(shape = RoundedCornerShape(16.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onFinishRound() }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicText("结束本轮", style = TextStyle(color = t.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
            }
        }
    }

    if (showSpellSheet) {
        Dialog(onDismissRequest = { showSpellSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .vocabSurface(shape = RoundedCornerShape(26.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BasicText(
                    text = "选择拼写范围",
                    style = TextStyle(color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 4.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(t.accent)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            showSpellSheet = false
                            onSpellAll()
                        }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("全部单词（$totalWords）", style = TextStyle(color = t.onAccent, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(t.again.copy(alpha = 0.14f))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            showSpellSheet = false
                            onSpellWrong()
                        }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("仅错词（$wrongWordsCount）", style = TextStyle(color = t.again, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(t.surfaceTonal)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { showSpellSheet = false }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("取消", style = TextStyle(color = t.muted, fontSize = 14.sp, fontWeight = FontWeight.Medium))
                }
            }
        }
    }
}

@Composable
private fun SpellingSummaryScreen(
    spelledCount: Int,
    attempts: Int,
    onComplete: () -> Unit
) {
    val t = LocalVocabTokens.current
    val accuracy = if (attempts > 0) ((spelledCount * 100f) / attempts).toInt().coerceIn(0, 100) else 100
    val ease = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    val dialProgress = remember { Animatable(0f) }
    val lineWidthDp = remember { Animatable(0f) }
    val cardAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        dialProgress.animateTo(1f, tween(920, easing = ease))
    }
    LaunchedEffect(Unit) {
        delay(280L)
        lineWidthDp.animateTo(112f, tween(520, easing = ease))
    }
    LaunchedEffect(Unit) {
        delay(420L)
        cardAlpha.animateTo(1f, tween(500, easing = ease))
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(top = 12.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(120.dp)) {
                    val stroke = 7.5.dp.toPx()
                    val inset = stroke / 2f
                    val arcSize = size.width - stroke
                    drawArc(t.border, 0f, 360f, false, Offset(inset, inset), Size(arcSize, arcSize), style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(t.accent, -90f, 360f * (accuracy / 100f) * dialProgress.value, false, Offset(inset, inset), Size(arcSize, arcSize), style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    BasicText(
                        text = "${(accuracy * dialProgress.value).toInt()}%",
                        style = TextStyle(color = t.accent, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum")
                    )
                    BasicText("正确率", style = TextStyle(color = t.muted, fontSize = 10.5.sp))
                }
            }

            // Keycap checkmarks strip
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(5) { idx ->
                    val showKey = dialProgress.value >= (0.2f + idx * 0.14f)
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .graphicsLayer { alpha = if (showKey) 1f else 0.18f; scaleX = if (showKey) 1f else 0.85f; scaleY = if (showKey) 1f else 0.85f }
                            .vocabSurface(shape = RoundedCornerShape(7.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText("✓", style = TextStyle(color = t.good, fontSize = 11.sp, fontWeight = FontWeight.Bold))
                    }
                }
            }

            BasicText("拼写已完成", style = TextStyle(color = t.ink, fontSize = 23.sp, fontWeight = FontWeight.Bold))
            Box(
                modifier = Modifier
                    .width(lineWidthDp.value.dp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, t.accent, Color.Transparent)))
            )
            BasicText("拼写记忆已巩固", style = TextStyle(color = t.muted, fontSize = 11.5.sp, letterSpacing = 2.sp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = cardAlpha.value
                    translationY = (1f - cardAlpha.value) * 20f
                }
                .vocabSurface(shape = RoundedCornerShape(24.dp))
                .padding(16.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryStatTile("拼对", "$spelledCount", t.good, Modifier.weight(1f))
                SummaryStatTile("总尝试", "$attempts", t.accent, Modifier.weight(1f))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(t.accent)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onComplete() }
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            BasicText("完成本轮", style = TextStyle(color = t.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
        }
    }
}

@Composable
private fun SummaryStatTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val t = LocalVocabTokens.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(t.surfaceTonal)
            .padding(vertical = 14.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BasicText(value, style = TextStyle(color = color, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"))
        Spacer(Modifier.height(2.dp))
        BasicText(label, style = TextStyle(color = t.muted, fontSize = 12.sp))
    }
}
