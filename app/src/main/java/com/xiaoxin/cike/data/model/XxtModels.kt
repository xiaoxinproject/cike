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
    val avgResponseMs: Long = 0L,
    val isSlashed: Boolean = false
)

data class WordBookSummary(
    val id: String,
    val title: String,
    val summary: String,
    val totalCount: Int,
    val masteredCount: Int,
    val dueCount: Int
)

/**
 * Strips lines from raw explanation that duplicate fields rendered separately
 * (phonetic, example sentence, Chinese translation, mnemonic).
 */
fun WordCard.cleanExplanationText(): String {
    val raw = explanation.trim()
    if (raw.isBlank()) return coreMeanings.joinToString("；")
    val normPhonetic = phonetic.trim().lowercase()
    val normExEn = exampleEn.trim().lowercase()
    val normExZh = exampleZh.trim().lowercase()
    val normMn = mnemonic.trim().lowercase()

    val kept = raw.lines()
        .map { it.trim() }
        .filter { line ->
            if (line.isBlank()) return@filter false
            val low = line.lowercase()
            if (normPhonetic.isNotBlank() && (low == normPhonetic || low.replace(" ", "") == normPhonetic.replace(" ", ""))) {
                return@filter false
            }
            if (line.startsWith("/") && line.endsWith("/") && line.length <= 48 && !line.contains(" ")) {
                return@filter false
            }
            if (low.startsWith("助记：") || low.startsWith("助记:") || low.startsWith("记忆：") || low.startsWith("记忆:")) {
                return@filter false
            }
            if (normMn.isNotBlank() && low.contains(normMn)) {
                return@filter false
            }
            if (low.startsWith("ex:") || low.startsWith("ex：") || low.startsWith("例句：") || low.startsWith("例句:") || low.startsWith("例:") || low.startsWith("例：")) {
                return@filter false
            }
            if (normExEn.isNotBlank() && low.contains(normExEn)) {
                return@filter false
            }
            if (normExZh.isNotBlank() && (low == normExZh || low.contains(normExZh))) {
                return@filter false
            }
            true
        }
    return kept.joinToString("\n").ifBlank { coreMeanings.joinToString("；") }
}

/**
 * Natural numeric comparator for chapter/tag labels so "List 1, List 2, ..., List 10"
 * sort numerically instead of lexicographically ("List 1, List 10, List 2").
 */
val NaturalLabelComparator: Comparator<String> = Comparator { a, b ->
    val tokenRegex = Regex("\\d+|\\D+")
    val tokensA = tokenRegex.findAll(a.trim()).map { it.value }.toList()
    val tokensB = tokenRegex.findAll(b.trim()).map { it.value }.toList()
    val count = minOf(tokensA.size, tokensB.size)
    for (i in 0 until count) {
        val ta = tokensA[i]
        val tb = tokensB[i]
        val na = ta.toLongOrNull()
        val nb = tb.toLongOrNull()
        val cmp = if (na != null && nb != null) {
            na.compareTo(nb)
        } else {
            ta.compareTo(tb, ignoreCase = true)
        }
        if (cmp != 0) return@Comparator cmp
    }
    tokensA.size.compareTo(tokensB.size)
}
