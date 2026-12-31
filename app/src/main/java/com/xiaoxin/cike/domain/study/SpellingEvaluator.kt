package com.xiaoxin.cike.domain.study

import kotlin.math.min

enum class SpellingResult {
    EXACT,
    CLOSE,
    WRONG
}

object SpellingEvaluator {
    fun evaluate(input: String, target: String): SpellingResult {
        val a = input.trim().lowercase()
        val b = target.trim().lowercase()
        if (a.isEmpty()) return SpellingResult.WRONG
        if (a == b) return SpellingResult.EXACT
        val dist = levenshtein(a, b)
        return if (dist <= if (b.length <= 5) 1 else 2) SpellingResult.CLOSE else SpellingResult.WRONG
    }

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length

        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
