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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.data.model.cleanExplanationText
import com.xiaoxin.cike.data.remote.AiClient
import com.xiaoxin.cike.data.remote.AiProviderConfig
import com.xiaoxin.cike.data.remote.AiTextResult
import com.xiaoxin.cike.data.remote.AiUsageStore
import com.xiaoxin.cike.ui.components.AiCritiqueDialog
import com.xiaoxin.cike.ui.components.KeycapHint
import com.xiaoxin.cike.ui.components.rememberHasHardwareKeyboard
import com.xiaoxin.cike.ui.components.AiStoryDialog
import com.xiaoxin.cike.domain.study.ActiveStudySnapshot
import com.xiaoxin.cike.domain.study.ChoiceOptionItem
import com.xiaoxin.cike.domain.study.ReviewHistoryEntry
import com.xiaoxin.cike.domain.study.SessionPhase
import com.xiaoxin.cike.domain.study.SessionWordState
import com.xiaoxin.cike.domain.study.SynonymClusterAnalyzer
import com.xiaoxin.cike.domain.study.WordStage
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.edgeFadeVertical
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
    sessionKey: String,
    bookTitle: String,
    roundCards: List<WordCard>,
    allBookCards: List<WordCard>,
    autoSpeak: Boolean,
    fontScale: Float = 1.0f,
    hapticsEnabled: Boolean = true,
    initialSnapshot: ActiveStudySnapshot? = null,
    onSnapshotChange: (ActiveStudySnapshot) -> Unit = {},
    onBack: () -> Unit,
    onToggleStar: (cardKeyHash: String, starred: Boolean) -> Unit = { _, _ -> },
    onSlashWord: (cardKeyHash: String) -> Unit = {},
    aiConfig: AiProviderConfig = AiProviderConfig(),
    aiUsageStore: AiUsageStore? = null,
    charErrorCounts: Map<String, Int> = emptyMap(),
    onAiUsageUpdated: () -> Unit = {},
    onUpdateMnemonic: (cardKeyHash: String, mnemonic: String) -> Unit = { _, _ -> },
    onShareCard: (WordCard) -> Unit = {},
    onPlaySound: (type: String) -> Unit = {},
    confusionOpponentMap: Map<String, Set<String>> = emptyMap(),
    onRecordConfusion: (targetKey: String, wrongOptionKey: String) -> Unit = { _, _ -> },
    onSpellingCharError: (List<Char>) -> Unit = {},
    onRecordOutcome: (cardKeyHash: String, isCorrect: Boolean, responseMs: Long) -> Unit,
    onCompleteRound: (roundResults: Map<String, Int>, durationSec: Int) -> Unit,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    val scope = rememberCoroutineScope()

    val wordStates = remember(sessionKey) {
        mutableStateListOf<SessionWordState>().apply {
            if (initialSnapshot != null && initialSnapshot.wordStates.isNotEmpty()) {
                addAll(initialSnapshot.wordStates)
            } else {
                addAll(roundCards.map { SessionWordState(card = it) })
            }
        }
    }
    val queue = remember(sessionKey) {
        mutableStateListOf<String>().apply {
            if (initialSnapshot != null && initialSnapshot.wordStates.isNotEmpty()) {
                addAll(initialSnapshot.queue)
            } else {
                addAll(roundCards.map { it.keyHash })
            }
        }
    }
    val history = remember(sessionKey) {
        mutableStateListOf<ReviewHistoryEntry>().apply {
            if (initialSnapshot != null) addAll(initialSnapshot.history)
        }
    }

    var phase by remember(sessionKey) { mutableStateOf(initialSnapshot?.phase ?: SessionPhase.LEARNING) }
    var historyOffset by remember(sessionKey) { mutableIntStateOf(0) } // 0 = active card, 1 = prev, 2 = prev-2...
    var spellingTargets by remember(sessionKey) { mutableStateOf(initialSnapshot?.spellingTargets ?: emptyList()) }
    var spellingIndex by remember(sessionKey) { mutableIntStateOf(initialSnapshot?.spellingIndex ?: 0) }
    var spellingAttempts by remember(sessionKey) { mutableIntStateOf(initialSnapshot?.spellingAttempts ?: 0) }
    var turnCounter by remember(sessionKey) { mutableIntStateOf(initialSnapshot?.turnCounter ?: 0) }
    var cardShownAtMs by remember(sessionKey) { mutableLongStateOf(System.currentTimeMillis()) }
    var isAdvancing by remember(sessionKey) { mutableStateOf(false) }
    var dragAccum by remember { mutableFloatStateOf(0f) }
    val sessionStartMs = remember(sessionKey) { initialSnapshot?.startedAtMs ?: System.currentTimeMillis() }
    var showMnemonicDialog by remember(sessionKey) { mutableStateOf(false) }
    var showAiStoryDialog by remember(sessionKey) { mutableStateOf(false) }
    var critiqueTargetCard by remember(sessionKey) { mutableStateOf<WordCard?>(null) }
    var choiceKeyTrigger by remember(sessionKey) { mutableIntStateOf(-1) }
    var spaceKeyTrigger by remember(sessionKey) { mutableIntStateOf(0) }
    var enterKeyTrigger by remember(sessionKey) { mutableIntStateOf(0) }
    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(sessionKey, phase) {
        if (phase == SessionPhase.LEARNING) runCatching { rootFocus.requestFocus() }
    }

    val starLookup = allBookCards.associateBy({ it.keyHash }, { it.isStarred })

    val currentKey = queue.firstOrNull()
    val currentState = wordStates.firstOrNull { it.card.keyHash == currentKey }
    val masteredCount = wordStates.count { it.masteredInRound }
    val totalCount = wordStates.size
    val wrongWords = wordStates.filter { it.missedInRound }.map { it.card }
    val totalErrors = wordStates.sumOf { it.errorsInRound }

    val viewingHistoryEntry = if (historyOffset > 0) {
        history.getOrNull(history.size - historyOffset)
    } else null

    fun emitSnapshot() {
        onSnapshotChange(
            ActiveStudySnapshot(
                sessionKey = sessionKey,
                wordStates = wordStates.toList(),
                queue = queue.toList(),
                history = history.toList(),
                phase = phase,
                spellingTargets = spellingTargets,
                spellingIndex = spellingIndex,
                spellingAttempts = spellingAttempts,
                turnCounter = turnCounter,
                startedAtMs = sessionStartMs
            )
        )
    }

    fun exitPreservingProgress() {
        emitSnapshot()
        onBack()
    }

    BackHandler {
        if (historyOffset > 0) historyOffset = 0 else exitPreservingProgress()
    }

    LaunchedEffect(currentState?.card?.keyHash, turnCounter, phase, historyOffset) {
        if (historyOffset == 0 && phase == SessionPhase.LEARNING && currentState != null) {
            cardShownAtMs = System.currentTimeMillis()
        }
    }
    LaunchedEffect(currentState?.card?.keyHash, turnCounter, phase, historyOffset, autoSpeak) {
        if (autoSpeak && historyOffset == 0 && phase == SessionPhase.LEARNING && currentState != null) {
            onSpeak(currentState.card.word)
        }
    }

    fun finishRoundAndExit() {
        onPlaySound("complete")
        val durSec = ((System.currentTimeMillis() - sessionStartMs) / 1000L).toInt().coerceAtLeast(1)
        val resultMap = wordStates.associate { it.card.keyHash to it.errorsInRound }
        onCompleteRound(resultMap, durSec)
    }

    fun advanceQueue(reinsertDistance: Int? = null) {
        val head = queue.removeFirstOrNull() ?: return
        if (reinsertDistance != null) {
            val idx = reinsertDistance.coerceIn(0, queue.size)
            queue.add(idx, head)
        }
        turnCounter += 1
        if (queue.isEmpty()) {
            phase = SessionPhase.ROUND_SUMMARY
        }
        emitSnapshot()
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
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown || phase != SessionPhase.LEARNING || showMnemonicDialog) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.One -> { choiceKeyTrigger = 0; true }
                    Key.Two -> { choiceKeyTrigger = 1; true }
                    Key.Three -> { choiceKeyTrigger = 2; true }
                    Key.Four -> { choiceKeyTrigger = 3; true }
                    Key.Spacebar -> {
                        val c = currentState?.card
                        if (c != null) onSpeak(c.word)
                        spaceKeyTrigger += 1
                        true
                    }
                    Key.Enter -> { enterKeyTrigger += 1; true }
                    Key.DirectionLeft -> {
                        if (historyOffset < history.size) historyOffset += 1
                        true
                    }
                    Key.DirectionRight -> {
                        if (historyOffset > 0) historyOffset -= 1
                        true
                    }
                    Key.S -> {
                        val c = currentState?.card
                        if (c != null) {
                            val nextStar = !(starLookup[c.keyHash] ?: c.isStarred)
                            updateState(c.keyHash) { it.copy(card = it.card.copy(isStarred = nextStar)) }
                            onToggleStar(c.keyHash, nextStar)
                        }
                        true
                    }
                    else -> false
                }
            }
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
                                if (historyOffset > 0) historyOffset = 0 else exitPreservingProgress()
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
                            val isStar = starLookup[activeCard.keyHash] ?: activeCard.isStarred
                            BasicText(
                                text = "斩词",
                                maxLines = 1,
                                softWrap = false,
                                style = TextStyle(color = t.again, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    val k = activeCard.keyHash
                                    onSlashWord(k)
                                    if (phase == SessionPhase.LEARNING) {
                                        queue.remove(k)
                                        wordStates.removeAll { it.card.keyHash == k }
                                        turnCounter += 1
                                        if (queue.isEmpty()) phase = SessionPhase.ROUND_SUMMARY
                                        emitSnapshot()
                                    } else if (phase == SessionPhase.SPELLING) {
                                        val nextTargets = spellingTargets.filterNot { it.keyHash == k }
                                        spellingTargets = nextTargets
                                        if (nextTargets.isEmpty() || spellingIndex >= nextTargets.size) {
                                            phase = SessionPhase.SPELLING_SUMMARY
                                        }
                                        emitSnapshot()
                                    }
                                }
                            )
                            BasicText(
                                text = if (isStar) "★" else "☆",
                                style = TextStyle(color = if (isStar) Color(0xFFD97706) else t.muted, fontSize = 20.sp),
                                modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    val nextStar = !isStar; updateState(activeCard.keyHash) { it.copy(card = it.card.copy(isStarred = nextStar)) }; onToggleStar(activeCard.keyHash, nextStar)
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
                        targetState = Triple(currentState.card.keyHash, currentState.stage, turnCounter),
                        transitionSpec = {
                            (slideInHorizontally(tween(240)) { it / 4 } + fadeIn(tween(180)))
                                .togetherWith(slideOutHorizontally(tween(200)) { -it / 4 } + fadeOut(tween(160)))
                        },
                        label = "adaptive-card"
                    ) { (targetKey, stage, targetTurn) ->
                        val cardState = wordStates.firstOrNull { it.card.keyHash == targetKey } ?: currentState
                        when (stage) {
                            WordStage.CHOICE -> AdaptiveChoiceCard(
                                state = cardState,
                                turnKey = targetTurn,
                                fontScale = fontScale,
                                hapticsEnabled = hapticsEnabled,
                                keyChoiceIndex = choiceKeyTrigger,
                                keyEnterTrigger = enterKeyTrigger,
                                onConsumeKeyChoice = { choiceKeyTrigger = -1 },
                                onPlaySound = onPlaySound,
                                preferredDistractorKeys = confusionOpponentMap[cardState.card.keyHash].orEmpty(),
                                onWrongPickPair = { wrongOptKey ->
                                    onRecordConfusion(cardState.card.keyHash, wrongOptKey)
                                },
                                pool = allBookCards.ifEmpty { roundCards },
                                onOpenMnemonic = { showMnemonicDialog = true },
                                onSpeak = onSpeak,
                                onPassFirstTry = {
                                    if (isAdvancing) return@AdaptiveChoiceCard
                                    isAdvancing = true
                                    val passCard = cardState.card
                                    val elapsed = (System.currentTimeMillis() - cardShownAtMs).coerceIn(200L, 30_000L)
                                    onPlaySound("correct")
                                    onRecordOutcome(passCard.keyHash, true, elapsed)
                                    history.add(
                                        ReviewHistoryEntry(
                                            card = passCard,
                                            stage = WordStage.CHOICE,
                                            wasCorrect = true,
                                            note = "四选一 · 一次答对"
                                        )
                                    )
                                    // Keep card in CHOICE while green feedback shows, then atomically promote & advance
                                    scope.launch {
                                        delay(320L)
                                        updateState(passCard.keyHash) {
                                            it.copy(stage = WordStage.RECOGNITION)
                                        }
                                        advanceQueue(reinsertDistance = 2)
                                        isAdvancing = false
                                    }
                                },
                                onWrongThenNext = {
                                    if (isAdvancing) return@AdaptiveChoiceCard
                                    val wrongCard = cardState.card
                                    val elapsed = (System.currentTimeMillis() - cardShownAtMs).coerceIn(200L, 30_000L)
                                    onPlaySound("wrong")
                                    onRecordOutcome(wrongCard.keyHash, false, elapsed)
                                    history.add(
                                        ReviewHistoryEntry(
                                            card = wrongCard,
                                            stage = WordStage.CHOICE,
                                            wasCorrect = false,
                                            note = "四选一 · 答错"
                                        )
                                    )
                                    updateState(wrongCard.keyHash) {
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
                                state = cardState,
                                turnKey = targetTurn,
                                fontScale = fontScale,
                                spaceTrigger = spaceKeyTrigger,
                                enterTrigger = enterKeyTrigger,
                                library = allBookCards.ifEmpty { roundCards },
                                aiConfig = aiConfig,
                                aiUsageStore = aiUsageStore,
                                confusionOpponentWords = confusionOpponentMap[cardState.card.keyHash]
                                    ?.mapNotNull { k -> allBookCards.firstOrNull { it.keyHash == k }?.word }
                                    .orEmpty(),
                                onAiUsageUpdated = onAiUsageUpdated,
                                onOpenCritique = { critiqueTargetCard = cardState.card },
                                onShareCard = onShareCard,
                                onOpenMnemonic = { showMnemonicDialog = true },
                                onSpeak = onSpeak,
                                onFuzzy = {
                                    if (isAdvancing) return@AdaptiveRecognitionCard
                                    val c = cardState.card
                                    val elapsed = (System.currentTimeMillis() - cardShownAtMs).coerceIn(200L, 30_000L)
                                    onRecordOutcome(c.keyHash, false, elapsed)
                                    history.add(
                                        ReviewHistoryEntry(
                                            card = c,
                                            stage = WordStage.RECOGNITION,
                                            wasCorrect = false,
                                            note = "识别 · 模糊退回四选一"
                                        )
                                    )
                                    updateState(c.keyHash) {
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
                                    if (isAdvancing) return@AdaptiveRecognitionCard
                                    val c = cardState.card
                                    val elapsed = (System.currentTimeMillis() - cardShownAtMs).coerceIn(200L, 30_000L)
                                    onRecordOutcome(c.keyHash, false, elapsed)
                                    history.add(
                                        ReviewHistoryEntry(
                                            card = c,
                                            stage = WordStage.RECOGNITION,
                                            wasCorrect = false,
                                            note = "识别 · 我记错了"
                                        )
                                    )
                                    updateState(c.keyHash) {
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
                                    if (isAdvancing) return@AdaptiveRecognitionCard
                                    val c = cardState.card
                                    val elapsed = (System.currentTimeMillis() - cardShownAtMs).coerceIn(200L, 30_000L)
                                    onRecordOutcome(c.keyHash, true, elapsed)
                                    val newStreak = cardState.recognitionStreak + 1
                                    val mastered = newStreak >= 2
                                    history.add(
                                        ReviewHistoryEntry(
                                            card = c,
                                            stage = WordStage.RECOGNITION,
                                            wasCorrect = true,
                                            note = if (mastered) "已掌握（2/2）" else "认识进度（1/2）"
                                        )
                                    )
                                    updateState(c.keyHash) {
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
                            emitSnapshot()
                        },
                        onSpellWrong = {
                            spellingTargets = wrongWords.shuffled()
                            spellingIndex = 0
                            spellingAttempts = 0
                            phase = SessionPhase.SPELLING
                            emitSnapshot()
                        },
                        onOpenAiStory = if (aiConfig.enabled && (wrongWords.isNotEmpty() || wordStates.isNotEmpty())) {
                            { showAiStoryDialog = true }
                        } else null,
                        onFinishRound = { finishRoundAndExit() }
                    )
                }
                phase == SessionPhase.SPELLING -> {
                    val target = spellingTargets.getOrNull(spellingIndex)
                    if (target != null) {
                        MandatorySpellingCard(
                            card = target,
                            aiConfig = aiConfig,
                            aiUsageStore = aiUsageStore,
                            charErrorCounts = charErrorCounts,
                            onAiUsageUpdated = onAiUsageUpdated,
                            onSpeak = onSpeak,
                            onCharErrors = onSpellingCharError,
                            onAttempt = { correct ->
                                spellingAttempts += 1
                                if (!correct) {
                                    updateState(target.keyHash) {
                                        it.copy(missedInRound = true, errorsInRound = it.errorsInRound + 1)
                                    }
                                }
                            },
                            onSolved = {
                                onRecordOutcome(target.keyHash, true, 0L)
                                scope.launch {
                                    delay(350L)
                                    if (spellingIndex + 1 >= spellingTargets.size) {
                                        phase = SessionPhase.SPELLING_SUMMARY
                                        emitSnapshot()
                                    } else {
                                        spellingIndex += 1
                                        emitSnapshot()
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

    if (showMnemonicDialog) {
        val activeCard = if (phase == SessionPhase.LEARNING) currentState?.card else spellingTargets.getOrNull(spellingIndex)
        if (activeCard != null) {
            var mn by remember(activeCard.keyHash) { mutableStateOf(activeCard.mnemonic) }
            Dialog(onDismissRequest = { showMnemonicDialog = false }) {
                Column(
                    modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(22.dp), isModal = true).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BasicText("助记笔记 · ${activeCard.word}", style = TextStyle(color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(t.surfaceTonal).padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        BasicTextField(
                            value = mn,
                            onValueChange = { mn = it },
                            textStyle = TextStyle(color = t.ink, fontSize = 14.sp),
                            cursorBrush = SolidColor(t.accent),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                if (mn.isEmpty()) BasicText("写下词根词缀或联想记忆法…", style = TextStyle(color = t.muted, fontSize = 13.5.sp))
                                inner()
                            }
                        )
                    }
                    var aiGeneratingMn by remember(activeCard.keyHash) { mutableStateOf(false) }
                    var aiMnError by remember(activeCard.keyHash) { mutableStateOf<String?>(null) }
                    if (!aiMnError.isNullOrBlank()) {
                        BasicText(aiMnError!!, style = TextStyle(color = t.again, fontSize = 11.5.sp))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(t.accentTonal)
                                .clickable(enabled = !aiGeneratingMn, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    aiGeneratingMn = true
                                    aiMnError = null
                                    scope.launch {
                                        when (val res = AiClient.generateMnemonic(aiConfig, aiUsageStore, activeCard)) {
                                            is AiTextResult.Success -> { mn = res.text.trim(); onAiUsageUpdated() }
                                            is AiTextResult.Error -> aiMnError = res.message
                                        }
                                        aiGeneratingMn = false
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) { BasicText(if (aiGeneratingMn) "生成中…" else "AI 生成", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)) }
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.surfaceTonal)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { showMnemonicDialog = false }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) { BasicText("取消", style = TextStyle(color = t.ink, fontSize = 13.sp)) }
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.accent)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    updateState(activeCard.keyHash) { it.copy(card = it.card.copy(mnemonic = mn.trim())) }
                                    onUpdateMnemonic(activeCard.keyHash, mn.trim())
                                    showMnemonicDialog = false
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) { BasicText("保存", style = TextStyle(color = t.onAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)) }
                    }
                }
            }
        }
    }

    if (showAiStoryDialog && aiUsageStore != null) {
        val targetCards = wrongWords.ifEmpty { wordStates.map { it.card } }
        AiStoryDialog(
            title = if (wrongWords.isNotEmpty()) "本轮错词" else "本轮词表",
            cards = targetCards,
            aiConfig = aiConfig,
            usageStore = aiUsageStore,
            onSpeak = onSpeak,
            onDismiss = { showAiStoryDialog = false; onAiUsageUpdated() }
        )
    }

    critiqueTargetCard?.let { cCard ->
        if (aiUsageStore != null) {
            AiCritiqueDialog(
                card = cCard,
                aiConfig = aiConfig,
                usageStore = aiUsageStore,
                onDismiss = { critiqueTargetCard = null; onAiUsageUpdated() }
            )
        }
    }
}

@Composable
private fun AdaptiveChoiceCard(
    state: SessionWordState,
    turnKey: Int,
    fontScale: Float = 1.0f,
    hapticsEnabled: Boolean = true,
    keyChoiceIndex: Int = -1,
    keyEnterTrigger: Int = 0,
    onConsumeKeyChoice: () -> Unit = {},
    onPlaySound: (String) -> Unit = {},
    preferredDistractorKeys: Set<String> = emptySet(),
    onWrongPickPair: (String) -> Unit = {},
    pool: List<WordCard>,
    onOpenMnemonic: () -> Unit = {},
    onSpeak: (String) -> Unit,
    onPassFirstTry: () -> Unit,
    onWrongThenNext: () -> Unit
) {
    val t = LocalVocabTokens.current
    val haptics = LocalHapticFeedback.current
    val card = state.card

    val options = remember(card.keyHash, turnKey, preferredDistractorKeys) {
        val correctMeaning = card.coreMeanings.joinToString("；").ifBlank { card.explanation.take(22) }
        val candidates = pool
            .filter { it.keyHash != card.keyHash && !it.word.equals(card.word, ignoreCase = true) }
            .distinctBy { it.word.lowercase() }
        val prioritized = candidates.filter { it.keyHash in preferredDistractorKeys }.shuffled()
        val fallback = candidates.filter { it.keyHash !in preferredDistractorKeys }.shuffled()
        val distractors = (prioritized + fallback)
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

    var wrongPicked by remember(card.keyHash, turnKey) { mutableStateOf(false) }
    var firstCorrect by remember(card.keyHash, turnKey) { mutableStateOf(false) }
    var revealedOptionKeys by remember(card.keyHash, turnKey) { mutableStateOf(setOf<String>()) }
    var wrongKey by remember(card.keyHash, turnKey) { mutableStateOf<String?>(null) }

    LaunchedEffect(keyChoiceIndex) {
        if (keyChoiceIndex in options.indices && !firstCorrect) {
            val opt = options[keyChoiceIndex]
            onConsumeKeyChoice()
            if (!wrongPicked) {
                if (opt.isCorrect) {
                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    firstCorrect = true
                    onPassFirstTry()
                } else {
                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onPlaySound("wrong")
                    onWrongPickPair(opt.wordKeyHash)
                    wrongPicked = true
                    wrongKey = opt.wordKeyHash
                    revealedOptionKeys = revealedOptionKeys + opt.wordKeyHash
                }
            } else {
                revealedOptionKeys = revealedOptionKeys + opt.wordKeyHash
            }
        }
    }
    LaunchedEffect(keyEnterTrigger) {
        if (keyEnterTrigger > 0 && wrongPicked) onWrongThenNext()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .edgeFadeVertical(topFraction = 0.025f, bottomFraction = 0.06f)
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 128.dp)
                    .edgeFadeVertical(topFraction = 0.10f, bottomFraction = 0.10f)
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                BasicText(card.word, style = TextStyle(color = t.ink, fontSize = (34f * fontScale).sp, fontWeight = FontWeight.Bold, lineHeight = (40f * fontScale).sp))
            }
            Spacer(Modifier.height(6.dp))
            BasicText(
                text = if (card.phonetic.isNotBlank()) "${card.phonetic}  🔊" else "🔊",
                style = TextStyle(color = t.muted, fontSize = 14.sp)
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (card.mnemonic.isNotBlank()) t.accentTonal else t.surfaceTonal)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOpenMnemonic() }
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                BasicText(
                    text = if (card.mnemonic.isNotBlank()) "助记 · 已记" else "助记",
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(color = if (card.mnemonic.isNotBlank()) t.accent else t.muted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                )
            }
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
                                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                firstCorrect = true
                                onPassFirstTry()
                            } else {
                                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onPlaySound("wrong")
                                onWrongPickPair(opt.wordKeyHash)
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
                val hasHwKeyboard = rememberHasHardwareKeyboard()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText(
                        text = "${('A' + idx)}.  ${opt.meaningText}",
                        style = TextStyle(color = t.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                        modifier = Modifier.weight(1f)
                    )
                    if (hasHwKeyboard) {
                        KeycapHint(label = "${idx + 1}", modifier = Modifier.padding(start = 10.dp))
                    }
                }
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
    turnKey: Int,
    fontScale: Float = 1.0f,
    spaceTrigger: Int = 0,
    enterTrigger: Int = 0,
    library: List<WordCard> = emptyList(),
    aiConfig: AiProviderConfig = AiProviderConfig(),
    aiUsageStore: AiUsageStore? = null,
    confusionOpponentWords: List<String> = emptyList(),
    onAiUsageUpdated: () -> Unit = {},
    onOpenCritique: () -> Unit = {},
    onShareCard: (WordCard) -> Unit = {},
    onOpenMnemonic: () -> Unit = {},
    onSpeak: (String) -> Unit,
    onFuzzy: () -> Unit,
    onRememberedMisread: () -> Unit,
    onConfirmNext: () -> Unit
) {
    val t = LocalVocabTokens.current
    val card = state.card
    var revealed by remember(card.keyHash, turnKey) { mutableStateOf(false) }
    val synonyms = remember(card.keyHash, library.size) {
        SynonymClusterAnalyzer.findSynonyms(card, library, limit = 4)
    }

    LaunchedEffect(spaceTrigger) {
        if (spaceTrigger > 0 && !revealed) revealed = true
    }
    LaunchedEffect(enterTrigger) {
        if (enterTrigger > 0 && revealed) onConfirmNext()
    }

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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 140.dp)
                    .edgeFadeVertical(topFraction = 0.10f, bottomFraction = 0.10f)
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                BasicText(card.word, style = TextStyle(color = t.ink, fontSize = (38f * fontScale).sp, fontWeight = FontWeight.Bold, lineHeight = (44f * fontScale).sp))
            }
            Spacer(Modifier.height(8.dp))
            BasicText(
                text = if (card.phonetic.isNotBlank()) "${card.phonetic}  🔊" else "🔊",
                style = TextStyle(color = t.muted, fontSize = 14.sp)
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (card.mnemonic.isNotBlank()) t.accentTonal else t.surfaceTonal)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOpenMnemonic() }
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                BasicText(
                    text = if (card.mnemonic.isNotBlank()) "助记 · 已记" else "助记",
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(color = if (card.mnemonic.isNotBlank()) t.accent else t.muted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                )
            }

            if (revealed) {
                Spacer(Modifier.height(16.dp))
                val cleanedMeaning = remember(card.keyHash, card.explanation, card.exampleEn, card.exampleZh, card.mnemonic) {
                    card.cleanExplanationText()
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .edgeFadeVertical(topFraction = 0.04f, bottomFraction = 0.10f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BasicText(
                        text = cleanedMeaning,
                        style = TextStyle(color = t.inkSecondary, fontSize = 15.5.sp, lineHeight = 23.sp)
                    )
                    if (card.exampleEn.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        BasicText(
                            text = "${card.exampleEn}  🔊",
                            style = TextStyle(color = t.muted, fontSize = (13.5f * fontScale).sp, lineHeight = (21f * fontScale).sp),
                            modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSpeak(card.exampleEn) }
                        )
                    }
                    if (card.exampleZh.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        BasicText(
                            text = card.exampleZh,
                            style = TextStyle(color = t.muted.copy(alpha = 0.85f), fontSize = (12.5f * fontScale).sp, lineHeight = (19f * fontScale).sp)
                        )
                    }
                    if (card.mnemonic.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(t.accentTonal)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            BasicText(
                                text = "助记：${card.mnemonic}",
                                style = TextStyle(color = t.accent, fontSize = 12.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
                            )
                        }
                    }
                    if (synonyms.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicText("同义：", style = TextStyle(color = t.muted, fontSize = 11.5.sp))
                            synonyms.forEach { syn ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(t.surfaceTonal)
                                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSpeak(syn.word) }
                                        .padding(horizontal = 9.dp, vertical = 3.dp)
                                ) {
                                    BasicText(syn.word, style = TextStyle(color = t.inkSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium), maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                    val recScope = rememberCoroutineScope()
                    var aiLoadingTool by remember(card.keyHash, turnKey) { mutableStateOf(false) }
                    var aiNoteText by remember(card.keyHash, turnKey) { mutableStateOf<String?>(null) }
                    var aiNoteSpeakable by remember(card.keyHash, turnKey) { mutableStateOf<String?>(null) }

                    if (!aiNoteText.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(t.surfaceTonal)
                                .clickable(enabled = !aiNoteSpeakable.isNullOrBlank(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    aiNoteSpeakable?.let { onSpeak(it) }
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            BasicText(aiNoteText!!, style = TextStyle(color = t.inkSecondary, fontSize = 12.sp, lineHeight = 18.sp))
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(t.surfaceTonal)
                                .clickable(enabled = !aiLoadingTool, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    aiLoadingTool = true
                                    aiNoteText = "AI 正在生成新例句…"
                                    aiNoteSpeakable = null
                                    recScope.launch {
                                        AiClient.generateExample(aiConfig, aiUsageStore, card).onSuccess { ex ->
                                            aiNoteText = "${ex.en}  🔊\n${ex.zh}"
                                            aiNoteSpeakable = ex.en
                                            onAiUsageUpdated()
                                        }.onFailure { err ->
                                            aiNoteText = err.message ?: "生成失败"
                                        }
                                        aiLoadingTool = false
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) { BasicText("AI 例句", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)) }
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(t.surfaceTonal)
                                .clickable(enabled = !aiLoadingTool, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    aiLoadingTool = true
                                    aiNoteText = "AI 正在辨析易混词…"
                                    aiNoteSpeakable = null
                                    recScope.launch {
                                        when (val res = AiClient.generateConfusionContrast(aiConfig, aiUsageStore, card, confusionOpponentWords.firstOrNull())) {
                                            is AiTextResult.Success -> { aiNoteText = res.text; onAiUsageUpdated() }
                                            is AiTextResult.Error -> aiNoteText = res.message
                                        }
                                        aiLoadingTool = false
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) { BasicText("AI 辨析", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)) }
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(t.surfaceTonal)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOpenCritique() }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) { BasicText("AI 造句", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)) }
                    }

                    Spacer(Modifier.height(12.dp))
                    BasicText(
                        text = "分享单词卡",
                        style = TextStyle(color = t.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onShareCard(card) }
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
    aiConfig: AiProviderConfig = AiProviderConfig(),
    aiUsageStore: AiUsageStore? = null,
    charErrorCounts: Map<String, Int> = emptyMap(),
    onAiUsageUpdated: () -> Unit = {},
    onSpeak: (String) -> Unit,
    onCharErrors: (List<Char>) -> Unit = {},
    onAttempt: (Boolean) -> Unit,
    onSolved: () -> Unit
) {
    val t = LocalVocabTokens.current
    val focusRequester = remember { FocusRequester() }
    val targetWord = card.word.trim()
    var input by remember(card.keyHash) { mutableStateOf("") }
    var feedback by remember(card.keyHash) { mutableStateOf<Boolean?>(null) }
    var hintRevealed by remember(card.keyHash) { mutableStateOf(false) }

    LaunchedEffect(card.keyHash) {
        runCatching { focusRequester.requestFocus() }
    }

    fun submit() {
        val trimmed = input.trim()
        val correct = trimmed.equals(targetWord, ignoreCase = true)
        feedback = correct
        if (!correct) {
            val missed = mutableListOf<Char>()
            targetWord.forEachIndexed { idx, ch ->
                val typed = trimmed.getOrNull(idx)
                if (ch.isLetter() && (typed == null || !typed.equals(ch, ignoreCase = true))) {
                    missed += ch.lowercaseChar()
                }
            }
            if (missed.isNotEmpty()) onCharErrors(missed)
        }
        onAttempt(correct)
        if (correct) onSolved()
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(shape = RoundedCornerShape(24.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BasicText("拼写巩固", style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 160.dp)
                    .edgeFadeVertical(topFraction = 0.08f, bottomFraction = 0.08f)
                    .verticalScroll(rememberScrollState())
            ) {
                BasicText(
                    text = card.explanation.ifBlank { card.coreMeanings.joinToString("；") },
                    style = TextStyle(color = t.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp)
                )
            }
            if (hintRevealed) {
                BasicText(
                    text = if (card.phonetic.isNotBlank()) "${card.phonetic}  🔊" else "🔊 点击重播读音",
                    style = TextStyle(color = t.accent, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                    modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        onSpeak(targetWord)
                    }
                )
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
                onValueChange = {
                    input = it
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
                    if (input.isEmpty()) BasicText("输入拼写", style = TextStyle(color = t.muted, fontSize = 15.sp))
                    inner()
                }
            )
        }

        val spScope = rememberCoroutineScope()
        var aiSpellHint by remember(card.keyHash) { mutableStateOf<String?>(null) }
        var aiSpellLoading by remember(card.keyHash) { mutableStateOf(false) }

        if (feedback == false) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                BasicText("再试一次，可点「提示」查看音标并听读音", style = TextStyle(color = t.again, fontSize = 12.5.sp, fontWeight = FontWeight.Medium), modifier = Modifier.weight(1f))
                if (aiConfig.enabled) {
                    BasicText(
                        text = if (aiSpellLoading) "诊断中…" else "AI 微诊",
                        maxLines = 1,
                        softWrap = false,
                        style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .clickable(enabled = !aiSpellLoading, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                aiSpellLoading = true
                                val freqChars = charErrorCounts.entries.sortedByDescending { it.value }.take(4).joinToString(",") { it.key }
                                spScope.launch {
                                    when (val res = AiClient.generateSpellingHint(aiConfig, aiUsageStore, card, input.trim(), freqChars.ifBlank { "无" })) {
                                        is AiTextResult.Success -> { aiSpellHint = res.text; onAiUsageUpdated() }
                                        is AiTextResult.Error -> aiSpellHint = res.message
                                    }
                                    aiSpellLoading = false
                                }
                            }
                    )
                }
            }
            if (!aiSpellHint.isNullOrBlank()) {
                Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(t.accentTonal).padding(horizontal = 12.dp, vertical = 8.dp)) {
                    BasicText(aiSpellHint!!, style = TextStyle(color = t.accent, fontSize = 12.sp, lineHeight = 18.sp))
                }
            }
        } else if (feedback == true) {
            BasicText("正确 · $targetWord", style = TextStyle(color = t.good, fontSize = 14.sp, fontWeight = FontWeight.Bold))
        }

        if (feedback != true) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(t.surfaceTonal)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            hintRevealed = true
                            onSpeak(targetWord)
                        }
                        .padding(horizontal = 18.dp, vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("提示 · 读音", style = TextStyle(color = t.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, softWrap = false)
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
    onOpenAiStory: (() -> Unit)? = null,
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
            if (onOpenAiStory != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(t.accentTonal)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOpenAiStory() }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("AI 错词短文串烧", style = TextStyle(color = t.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                }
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
                    .vocabSurface(shape = RoundedCornerShape(26.dp), isModal = true)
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
