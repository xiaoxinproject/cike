package com.xiaoxin.cike.domain.study

import com.xiaoxin.cike.data.model.WordCard
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow

data class ExamCrunchReport(
    val daysRemaining: Int,
    val highRiskKeys: Set<String>,
    val highRiskCount: Int,
    val avgProjectedRetentionPct: Int
)

object ExamCrunchPlanner {
    /**
     * Projects FSRS memory retention at the configured exam date and flags words
     * projected to drop below 80% retention as high-risk crunch targets.
     */
    fun evaluate(
        cards: List<WordCard>,
        examDateEpochMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): ExamCrunchReport? {
        if (examDateEpochMs <= nowMs) return null
        val daysLeft = max(1, ((examDateEpochMs - nowMs) / 86_400_000L).toInt())

        val highRisk = mutableSetOf<String>()
        var sumRetention = 0.0
        var counted = 0

        cards.forEach { card ->
            val daysSinceDue = max(0.0, (examDateEpochMs - card.dueAtEpochMs).toDouble() / 86_400_000.0)
            val stability = card.stability
            val projected = when {
                card.reps == 0 -> 0.25
                stability > 0.1 -> (1.0 + daysSinceDue / (9.0 * stability)).pow(-1.0)
                else -> exp(-daysLeft / 4.5)
            }.coerceIn(0.05, 0.99)

            if (projected < 0.80) highRisk += card.keyHash
            sumRetention += projected
            counted++
        }

        val avgPct = if (counted > 0) ((sumRetention / counted) * 100.0).toInt().coerceIn(0, 100) else 100
        return ExamCrunchReport(
            daysRemaining = daysLeft,
            highRiskKeys = highRisk,
            highRiskCount = highRisk.size,
            avgProjectedRetentionPct = avgPct
        )
    }
}
