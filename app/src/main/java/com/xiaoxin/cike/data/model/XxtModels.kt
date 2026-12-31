package com.xiaoxin.cike.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class QuestionType {
    SINGLE_CHOICE,
    MULTIPLE_CHOICE,
    FILL_IN_THE_BLANK,
    SHORT_ANSWER
}

@Serializable
data class XxtQuestion(
    val type: QuestionType = QuestionType.SHORT_ANSWER,
    val question: String,
    val options: List<String> = emptyList(),
    val correctOptionIndex: Int? = null,
    val correctOptionIndices: List<Int> = emptyList(),
    val correctAnswers: List<String> = emptyList(),
    val explanation: String = "",
    val chapter: String? = null,
    val tags: List<String> = emptyList()
)

@Serializable
data class XxtBank(
    val title: String,
    val summary: String? = null,
    val questions: List<XxtQuestion>
)

@Serializable
data class XxtBundle(
    val v: Int = 1,
    val type: String = "xxtk-bundle",
    val count: Int,
    val banks: List<XxtBank>
)

/**
 * Domain model for a local vocabulary card decoupled from .xxt schema.
 */
data class WordCard(
    val keyHash: String,
    val word: String,
    val phonetic: String = "",
    val coreMeanings: List<String> = emptyList(),
    val explanation: String = "",
    val exampleEn: String = "",
    val exampleZh: String = "",
    val chapter: String = "默认单元",
    val tags: List<String> = emptyList(),
    val stability: Double = 0.0,
    val difficulty: Double = 5.0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val dueAtEpochMs: Long = 0L
)

data class WordBookSummary(
    val id: String,
    val title: String,
    val summary: String,
    val totalCount: Int,
    val masteredCount: Int,
    val dueCount: Int
)
