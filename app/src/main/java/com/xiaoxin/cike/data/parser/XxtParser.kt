package com.xiaoxin.cike.data.parser

import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.data.model.XxtBank
import com.xiaoxin.cike.data.model.XxtBundle
import com.xiaoxin.cike.data.model.XxtQuestion
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.security.MessageDigest

/**
 * Bidirectional parser for Xiaoxintiku (.xxt) single-bank and xxtk-bundle JSON files.
 * Card keys are scoped by bookId so identical words across different books never collide.
 */
object XxtParser {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun parseBanks(rawText: String): List<XxtBank> {
        val clean = rawText.removePrefix("\uFEFF").trim()
        val element = json.parseToJsonElement(clean).jsonObject
        val type = element["type"]?.jsonPrimitive?.content
        return if (type == "xxtk-bundle") {
            json.decodeFromString<XxtBundle>(clean).banks
        } else {
            listOf(json.decodeFromString<XxtBank>(clean))
        }
    }

    fun bankToCards(bank: XxtBank, bookId: String = stableKeyHash(bank.title, "book")): List<WordCard> {
        return bank.questions.map { q ->
            val chapter = q.chapter.takeIf { it.isNotBlank() } ?: "默认单元"
            val lines = q.explanation.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val phonetic = lines.firstOrNull { it.startsWith("/") && it.endsWith("/") } ?: ""
            val exIdx = lines.indexOfFirst {
                it.startsWith("例:") || it.startsWith("例：") || it.startsWith("Ex:") || it.startsWith("例句：")
            }
            val exampleEn = if (exIdx >= 0) {
                lines[exIdx].substringAfter(':').substringAfter('：').trim()
            } else ""
            val exampleZh = if (exIdx >= 0 && exIdx + 1 < lines.size) {
                val nextLine = lines[exIdx + 1]
                if (!nextLine.startsWith("助记")) nextLine else ""
            } else ""
            val mnemonic = lines.firstOrNull { it.startsWith("助记：") || it.startsWith("助记:") }
                ?.substringAfter('：')?.substringAfter(':')?.trim() ?: ""
            val core = if (q.correctAnswers.isNotEmpty()) q.correctAnswers
            else listOfNotNull(lines.firstOrNull { it != phonetic })

            WordCard(
                keyHash = stableKeyHash(q.question, chapter, bookId),
                word = q.question.trim(),
                phonetic = phonetic,
                coreMeanings = core,
                explanation = q.explanation.trim(),
                exampleEn = exampleEn,
                exampleZh = exampleZh,
                mnemonic = mnemonic,
                chapter = chapter,
                tags = q.tags
            )
        }
    }

    fun exportCardsToXxt(title: String, summary: String, cards: List<WordCard>): String {
        val bank = XxtBank(
            title = title,
            summary = summary,
            questions = cards.map { c ->
                XxtQuestion(
                    type = "SHORT_ANSWER",
                    question = c.word,
                    options = emptyList(),
                    correctOptionIndices = emptyList(),
                    correctAnswers = c.coreMeanings.ifEmpty { listOf(c.explanation.take(24)) },
                    explanation = c.explanation.ifBlank { c.coreMeanings.joinToString("；") },
                    chapter = c.chapter,
                    tags = c.tags
                )
            }
        )
        return json.encodeToString(bank)
    }

    fun exportBundleToXxt(banks: List<XxtBank>): String {
        val bundle = XxtBundle(v = 1, type = "xxtk-bundle", count = banks.size, banks = banks)
        return json.encodeToString(bundle)
    }

    fun stableKeyHash(word: String, chapter: String, bookId: String = "global"): String {
        val md = MessageDigest.getInstance("SHA-256")
        val payload = "${bookId.trim()}|${word.trim().lowercase()}|${chapter.trim()}"
        val bytes = md.digest(payload.toByteArray(Charsets.UTF_8))
        return bytes.take(12).joinToString("") { "%02x".format(it) }
    }
}
