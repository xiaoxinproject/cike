package com.xiaoxin.cike.domain.fsrs

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

enum class ReviewRating(val code: Int, val label: String) {
    AGAIN(1, "重来"),
    HARD(2, "模糊"),
    GOOD(3, "认识"),
    EASY(4, "简单")
}

data class FsrsState(
    val stability: Double = 0.0,
    val difficulty: Double = 5.0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val intervalDays: Double = 0.0,
    val dueAtEpochMs: Long = 0L
)

/**
 * Lightweight, zero-server FSRS-4.5 inspired scheduler in pure Kotlin.
 */
object FsrsScheduler {
    private const val DAY_MS = 86_400_000L

    fun schedule(current: FsrsState, rating: ReviewRating, nowMs: Long = System.currentTimeMillis()): FsrsState {
        val isNew = current.reps == 0
        val newDifficulty = clamp(
            if (isNew) {
                when (rating) {
                    ReviewRating.AGAIN -> 7.2
                    ReviewRating.HARD -> 6.0
                    ReviewRating.GOOD -> 4.8
                    ReviewRating.EASY -> 3.4
                }
            } else {
                current.difficulty + (3 - rating.code) * 0.65
            },
            1.0,
            10.0
        )

        val newStability = if (isNew) {
            when (rating) {
                ReviewRating.AGAIN -> 0.002 // ~3 min re-learn
                ReviewRating.HARD -> 0.5    // 12h
                ReviewRating.GOOD -> 2.0    // 2d
                ReviewRating.EASY -> 4.5    // 4-5d
            }
        } else {
            val growth = when (rating) {
                ReviewRating.AGAIN -> 0.22
                ReviewRating.HARD -> 1.18
                ReviewRating.GOOD -> 2.15 - (newDifficulty - 1.0) * 0.06
                ReviewRating.EASY -> 2.95 - (newDifficulty - 1.0) * 0.07
            }
            max(0.002, current.stability * growth)
        }

        val lapses = current.lapses + if (rating == ReviewRating.AGAIN) 1 else 0
        val nextDue = nowMs + (newStability * DAY_MS).roundToLong()

        return FsrsState(
            stability = newStability,
            difficulty = newDifficulty,
            reps = current.reps + 1,
            lapses = lapses,
            intervalDays = newStability,
            dueAtEpochMs = nextDue
        )
    }

    fun formatIntervalPreview(current: FsrsState, rating: ReviewRating): String {
        val next = schedule(current, rating, nowMs = 0L)
        val days = next.intervalDays
        return when {
            days < 1.0 / 24.0 -> "${max(1, (days * 1440).roundToLong())}m"
            days < 1.0 -> "${max(1, (days * 24).roundToLong())}h"
            days < 30.0 -> "${max(1, days.roundToLong())}d"
            else -> "${max(1, (days / 30.0).roundToLong())}mo"
        }
    }

    private fun clamp(v: Double, lo: Double, hi: Double): Double = min(hi, max(lo, v))
}
