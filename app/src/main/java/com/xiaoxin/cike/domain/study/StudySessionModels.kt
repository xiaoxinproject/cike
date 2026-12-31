package com.xiaoxin.cike.domain.study

import com.xiaoxin.cike.data.model.WordCard

enum class WordStage {
    CHOICE,
    RECOGNITION
}

enum class SessionPhase {
    LEARNING,
    ROUND_SUMMARY,
    SPELLING,
    SPELLING_SUMMARY
}

data class SessionWordState(
    val card: WordCard,
    val stage: WordStage = WordStage.CHOICE,
    val recognitionStreak: Int = 0, // 0, 1, 2 (2 = mastered for this round)
    val missedInRound: Boolean = false,
    val errorsInRound: Int = 0,
    val masteredInRound: Boolean = false
)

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
