package com.xiaoxin.cike

import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.data.parser.XxtParser
import com.xiaoxin.cike.domain.fsrs.FsrsScheduler
import com.xiaoxin.cike.domain.fsrs.FsrsState
import com.xiaoxin.cike.domain.fsrs.ReviewRating
import com.xiaoxin.cike.domain.study.SpellingEvaluator
import com.xiaoxin.cike.domain.study.SpellingResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class XxtParserAndFsrsTest {
    @Test
    fun roundTripSingleBankXxt() {
        val sample = listOf(
            WordCard(
                keyHash = XxtParser.stableKeyHash("abandon", "Unit 1"),
                word = "abandon",
                phonetic = "/əˈbæn.dən/",
                coreMeanings = listOf("放弃", "遗弃"),
                explanation = "v. 放弃；抛弃",
                chapter = "Unit 1",
                tags = listOf("高频")
            )
        )
        val exported = XxtParser.exportCardsToXxt("测试词书", "单元测试", sample)
        val banks = XxtParser.parseBanks(exported)
        assertEquals(1, banks.size)
        assertEquals("abandon", banks.first().questions.first().question)
    }

    @Test
    fun fsrsSchedulesIncreasingIntervalOnGood() {
        val s1 = FsrsScheduler.schedule(FsrsState(), ReviewRating.GOOD, nowMs = 0L)
        val s2 = FsrsScheduler.schedule(s1, ReviewRating.GOOD, nowMs = s1.dueAtEpochMs)
        assertTrue(s2.intervalDays > s1.intervalDays)
    }

    @Test
    fun spellingEvaluatorDetectsExactCloseAndWrong() {
        assertEquals(SpellingResult.EXACT, SpellingEvaluator.evaluate("serendipity", "serendipity"))
        assertEquals(SpellingResult.CLOSE, SpellingEvaluator.evaluate("serendpity", "serendipity"))
        assertEquals(SpellingResult.WRONG, SpellingEvaluator.evaluate("apple", "serendipity"))
    }
}
