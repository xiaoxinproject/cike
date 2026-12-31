package com.xiaoxin.cike.domain.study

import com.xiaoxin.cike.data.model.WordCard

object SynonymClusterAnalyzer {
    private val stripRegex = Regex("^(n\\.|v\\.|vt\\.|vi\\.|adj\\.|adv\\.|prep\\.|conj\\.)\\s*")

    private fun normalizeMeaning(raw: String): String {
        return raw.replace(stripRegex, "").trim().lowercase()
    }

    /**
     * Finds other words in the local library that share at least one normalized Chinese core meaning.
     */
    fun findSynonyms(target: WordCard, library: List<WordCard>, limit: Int = 5): List<WordCard> {
        val targetMeanings = target.coreMeanings
            .map(::normalizeMeaning)
            .filter { it.length >= 2 }
            .toSet()
        if (targetMeanings.isEmpty()) return emptyList()

        return library
            .asSequence()
            .filter { it.keyHash != target.keyHash && !it.word.equals(target.word, ignoreCase = true) }
            .filter { other ->
                other.coreMeanings.any { normalizeMeaning(it) in targetMeanings }
            }
            .distinctBy { it.word.lowercase() }
            .take(limit)
            .toList()
    }
}
