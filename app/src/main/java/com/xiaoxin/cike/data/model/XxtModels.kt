package com.xiaoxin.cike.data.model

import kotlinx.serialization.Serializable

@Serializable
data class XxtBundle(
    val v: Int = 1,
    val type: String = "xxtk-bundle",
    val count: Int = 0,
    val banks: List<XxtBank> = emptyList()
)

@Serializable
data class XxtBank(
    val title: String = "未命名词书",
    val summary: String = "",
    val questions: List<XxtQuestion> = emptyList()
)

@Serializable
data class XxtQuestion(
    val type: String = "SHORT_ANSWER",
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctOptionIndex: Int? = null,
    val correctOptionIndices: List<Int> = emptyList(),
    val correctAnswers: List<String> = emptyList(),
    val explanation: String = "",
    val chapter: String = "",
    val tags: List<String> = emptyList()
)

@Serializable
data class WordCard(
    val keyHash: String,
    val word: String,
    val phonetic: String = "",
    val coreMeanings: List<String> = emptyList(),
    val explanation: String = "",
    val exampleEn: String = "",
    val exampleZh: String = "",
    val mnemonic: String = "",
    val chapter: String = "",
    val tags: List<String> = emptyList(),
    val stability: Double = 0.0,
    val difficulty: Double = 5.0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val dueAtEpochMs: Long = 0L,
    val isStarred: Boolean = false,
    val errorCountTotal: Int = 0,
    val avgResponseMs: Long = 0L
)

data class WordBookSummary(
    val id: String,
    val title: String,
    val summary: String,
    val totalCount: Int,
    val masteredCount: Int,
    val dueCount: Int
)
