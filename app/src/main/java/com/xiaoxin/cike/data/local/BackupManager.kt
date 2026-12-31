package com.xiaoxin.cike.data.local

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class CikeBackupBundle(
    val version: Int = 3,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val books: List<WordBookEntity> = emptyList(),
    val cards: List<WordCardEntity> = emptyList(),
    val progress: List<WordProgressEntity> = emptyList(),
    val logs: List<ReviewLogEntity> = emptyList(),
    val sessions: List<SessionRecordEntity> = emptyList(),
    val confusionPairs: List<ConfusionPairEntity> = emptyList()
)

object BackupManager {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }

    suspend fun exportJson(dao: VocabDao): String {
        val bundle = CikeBackupBundle(
            books = dao.getAllBooksOnce(),
            cards = dao.getAllCardsOnce(),
            progress = dao.getAllProgressOnce(),
            logs = dao.getAllLogsOnce(),
            sessions = dao.getAllSessionsOnce(),
            confusionPairs = dao.getAllConfusionPairsOnce()
        )
        return json.encodeToString(bundle)
    }

    suspend fun restoreJson(dao: VocabDao, rawJson: String): Int {
        val bundle = json.decodeFromString<CikeBackupBundle>(rawJson)
        dao.clearAllConfusionPairs()
        dao.clearAllSessionRecords()
        dao.clearAllLogs()
        dao.clearAllProgress()
        dao.clearAllCards()
        dao.clearAllBooks()
        if (bundle.books.isNotEmpty()) dao.upsertBooks(bundle.books)
        if (bundle.cards.isNotEmpty()) dao.upsertCards(bundle.cards)
        if (bundle.progress.isNotEmpty()) dao.upsertProgressBatch(bundle.progress)
        if (bundle.logs.isNotEmpty()) dao.insertLogs(bundle.logs)
        if (bundle.sessions.isNotEmpty()) dao.insertSessionRecords(bundle.sessions)
        if (bundle.confusionPairs.isNotEmpty()) dao.upsertConfusionPairs(bundle.confusionPairs)
        return bundle.cards.size
    }
}
