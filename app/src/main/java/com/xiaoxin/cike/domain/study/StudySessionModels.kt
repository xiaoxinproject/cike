package com.xiaoxin.cike.domain.study

import com.xiaoxin.cike.data.model.WordCard
import kotlinx.serialization.Serializable

@Serializable
enum class WordStage {
    CHOICE,
    RECOGNITION
}

@Serializable
enum class SessionPhase {
    LEARNING,
    ROUND_SUMMARY,
    SPELLING,
    SPELLING_SUMMARY
}

@Serializable
data class SessionWordState(
    val card: WordCard,
    val stage: WordStage = WordStage.CHOICE,
    val recognitionStreak: Int = 0, // 0, 1, 2 (2 = mastered for this round)
    val missedInRound: Boolean = false,
    val errorsInRound: Int = 0,
    val masteredInRound: Boolean = false
)

@Serializable
data class ReviewHistoryEntry(
    val card: WordCard,
    val stage: WordStage,
    val wasCorrect: Boolean,
    val note: String
)

data class ChoiceOptionItem(
    val wordKeyHash: String,
    val wordEnglish: String,
    val meaningText: String,
    val isCorrect: Boolean
)

/**
 * Serializable snapshot of an in-progress study session persisted to disk so
 * leaving mid-round or killing the app process keeps exact progress intact.
 */
@Serializable
data class ActiveStudySnapshot(
    val sessionKey: String,
    val wordStates: List<SessionWordState>,
    val queue: List<String>,
    val history: List<ReviewHistoryEntry>,
    val phase: SessionPhase,
    val spellingTargets: List<WordCard>,
    val spellingIndex: Int,
    val spellingAttempts: Int,
    val turnCounter: Int,
    val startedAtMs: Long = System.currentTimeMillis()
)
