package com.xiaoxin.cike.domain.study

import com.xiaoxin.cike.data.local.ConfusionPairEntity
import com.xiaoxin.cike.data.model.WordCard
import kotlin.math.max
import kotlin.math.min

data class ConfusionDisplayItem(
    val wordA: String,
    val meaningA: String,
    val wordB: String,
    val meaningB: String,
    val wrongPicks: Int,
    val isSimilarSpelling: Boolean
)

object ConfusionAnalyzer {
    fun pairKey(k1: String, k2: String): String = if (k1 < k2) "${k1}__${k2}" else "${k2}__${k1}"

    fun editDistance(a: String, b: String): Int {
        val s1 = a.lowercase()
        val s2 = b.lowercase()
        if (s1 == s2) return 0
        if (s1.isEmpty()) return s2.length
        if (s2.isEmpty()) return s1.length
        val prev = IntArray(s2.length + 1) { it }
        val curr = IntArray(s2.length + 1)
        for (i in s1.indices) {
            curr[0] = i + 1
            for (j in s2.indices) {
                val cost = if (s1[i] == s2[j]) 0 else 1
                curr[j + 1] = min(min(curr[j] + 1, prev[j + 1] + 1), prev[j] + cost)
            }
            System.arraycopy(curr, 0, prev, 0, prev.size)
        }
        return prev[s2.length]
    }

    fun spellingSimilarity(a: String, b: String): Float {
        val maxLen = max(a.length, b.length)
        if (maxLen == 0) return 1f
        return 1f - editDistance(a, b).toFloat() / maxLen.toFloat()
    }

    fun buildDisplayPairs(
        cards: List<WordCard>,
        recordedPairs: List<ConfusionPairEntity>,
        limit: Int = 8
    ): List<ConfusionDisplayItem> {
        val byKey = cards.associateBy { it.keyHash }
        val result = linkedMapOf<String, ConfusionDisplayItem>()

        // 1. Prioritize real user wrong-pick pairs
        recordedPairs.sortedByDescending { it.wrongPicks }.forEach { p ->
            val a = byKey[p.keyA]
            val b = byKey[p.keyB]
            if (a != null && b != null && a.keyHash != b.keyHash) {
                val sim = spellingSimilarity(a.word, b.word)
                result[p.pairKey] = ConfusionDisplayItem(
                    wordA = a.word,
                    meaningA = a.coreMeanings.firstOrNull() ?: a.explanation.take(12),
                    wordB = b.word,
                    meaningB = b.coreMeanings.firstOrNull() ?: b.explanation.take(12),
                    wrongPicks = p.wrongPicks,
                    isSimilarSpelling = sim >= 0.56f
                )
            }
        }

        // 2. Supplement with high-similarity spelling neighbors (capped for O(n^2) speed)
        if (result.size < limit) {
            val scan = cards.take(160)
            for (i in scan.indices) {
                if (result.size >= limit) break
                val a = scan[i]
                for (j in i + 1 until scan.size) {
                    val b = scan[j]
                    if (a.word.equals(b.word, ignoreCase = true)) continue
                    val sim = spellingSimilarity(a.word, b.word)
                    if (sim >= 0.58f) {
                        val pk = pairKey(a.keyHash, b.keyHash)
                        if (pk !in result) {
                            result[pk] = ConfusionDisplayItem(
                                wordA = a.word,
                                meaningA = a.coreMeanings.firstOrNull() ?: a.explanation.take(12),
                                wordB = b.word,
                                meaningB = b.coreMeanings.firstOrNull() ?: b.explanation.take(12),
                                wrongPicks = 0,
                                isSimilarSpelling = true
                            )
                            if (result.size >= limit) break
                        }
                    }
                }
            }
        }
        return result.values.take(limit)
    }
}
