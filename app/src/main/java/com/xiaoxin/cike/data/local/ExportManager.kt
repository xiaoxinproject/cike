package com.xiaoxin.cike.data.local

import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.data.model.XxtBank
import com.xiaoxin.cike.data.model.XxtBundle
import com.xiaoxin.cike.data.model.XxtQuestion
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class ExportFormat(val label: String, val ext: String, val mime: String) {
    CSV("CSV 表格", "csv", "text/csv"),
    TXT("TXT 文本", "txt", "text/plain"),
    CKE(".cke 词书", "cke", "application/json"),
    XXT(".xxt 题库", "xxt", "application/json")
}

object ExportManager {
    private val json = Json { prettyPrint = true; encodeDefaults = true }

    fun exportCards(title: String, cards: List<WordCard>, format: ExportFormat): String {
        return when (format) {
            ExportFormat.CSV -> buildCsv(cards)
            ExportFormat.TXT -> buildTxt(title, cards)
            ExportFormat.CKE -> buildXxt(title, cards)
            ExportFormat.XXT -> buildXxt(title, cards)
        }
    }

    private fun csvCell(raw: String): String {
        val escaped = raw.replace("\"", "\"\"").replace("\n", " ")
        return "\"$escaped\""
    }

    private fun buildCsv(cards: List<WordCard>): String {
        val sb = StringBuilder("\uFEFF单词,音标,释义,例句,例句翻译,助记笔记,章节,错误次数,收藏\n")
        cards.forEach { c ->
            val meaning = c.explanation.ifBlank { c.coreMeanings.joinToString("；") }
            sb.append(
                listOf(
                    csvCell(c.word),
                    csvCell(c.phonetic),
                    csvCell(meaning),
                    csvCell(c.exampleEn),
                    csvCell(c.exampleZh),
                    csvCell(c.mnemonic),
                    csvCell(c.chapter),
                    c.errorCountTotal.toString(),
                    if (c.isStarred) "是" else "否"
                ).joinToString(",")
            ).append('\n')
        }
        return sb.toString()
    }

    private fun buildTxt(title: String, cards: List<WordCard>): String {
        val sb = StringBuilder("$title（共 ${cards.size} 词）\n\n")
        cards.forEachIndexed { idx, c ->
            val meaning = c.explanation.ifBlank { c.coreMeanings.joinToString("；") }
            sb.append("${idx + 1}. ${c.word}")
            if (c.phonetic.isNotBlank()) sb.append("  ${c.phonetic}")
            sb.append('\n')
            sb.append("   释义：$meaning\n")
            if (c.exampleEn.isNotBlank()) sb.append("   例句：${c.exampleEn}\n")
            if (c.exampleZh.isNotBlank()) sb.append("   译文：${c.exampleZh}\n")
            if (c.mnemonic.isNotBlank()) sb.append("   助记：${c.mnemonic}\n")
            sb.append('\n')
        }
        return sb.toString()
    }

    private fun buildXxt(title: String, cards: List<WordCard>): String {
        val questions = cards.map { c ->
            val meaning = c.explanation.ifBlank { c.coreMeanings.joinToString("；") }
            val expParts = mutableListOf<String>()
            if (c.phonetic.isNotBlank()) expParts += c.phonetic
            expParts += meaning
            if (c.exampleEn.isNotBlank()) expParts += "例句：${c.exampleEn}"
            if (c.exampleZh.isNotBlank()) expParts += c.exampleZh
            if (c.mnemonic.isNotBlank()) expParts += "助记：${c.mnemonic}"
            XxtQuestion(
                type = "SHORT_ANSWER",
                question = c.word,
                correctAnswers = c.coreMeanings.ifEmpty { listOf(meaning) },
                explanation = expParts.joinToString("\n"),
                chapter = c.chapter,
                tags = c.tags
            )
        }
        val bundle = XxtBundle(
            v = 1,
            type = "xxtk-bundle",
            count = 1,
            banks = listOf(XxtBank(title = title, summary = "由词刻导出", questions = questions))
        )
        return json.encodeToString(bundle)
    }
}
