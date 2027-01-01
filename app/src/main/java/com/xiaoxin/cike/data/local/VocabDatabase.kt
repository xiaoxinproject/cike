package com.xiaoxin.cike.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.xiaoxin.cike.data.model.WordBookSummary
import com.xiaoxin.cike.data.model.WordCard
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "word_books")
data class WordBookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val summary: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "word_cards")
data class WordCardEntity(
    @PrimaryKey val keyHash: String,
    val bookId: String,
    val word: String,
    val phonetic: String,
    val coreMeaningsJoined: String,
    val explanation: String,
    val exampleEn: String,
    val chapter: String,
    val tagsJoined: String,
    val isStarred: Boolean = false,
    val exampleZh: String = "",
    val mnemonic: String = ""
)

@Serializable
@Entity(tableName = "word_progress")
data class WordProgressEntity(
    @PrimaryKey val keyHash: String,
    val stability: Double = 0.0,
    val difficulty: Double = 5.0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val dueAtEpochMs: Long = 0L,
    val errorCountTotal: Int = 0,
    val consecutiveCleanRounds: Int = 0,
    val needsRequeueNextRound: Boolean = false,
    val avgResponseMs: Long = 0L,
    val isSlashed: Boolean = false
)

@Serializable
@Entity(tableName = "review_logs")
data class ReviewLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val keyHash: String,
    val rating: Int,
    val reviewedAtMs: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "session_records")
data class SessionRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookTitle: String,
    val wordCount: Int,
    val errorCount: Int,
    val accuracyPct: Int,
    val durationSec: Int,
    val finishedAtMs: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "confusion_pairs")
data class ConfusionPairEntity(
    @PrimaryKey val pairKey: String,
    val keyA: String,
    val keyB: String,
    val wrongPicks: Int = 1,
    val lastMissedAtMs: Long = System.currentTimeMillis()
)

@Dao
interface VocabDao {
    @Query("SELECT * FROM word_books ORDER BY createdAtMs DESC")
    fun observeBooks(): Flow<List<WordBookEntity>>

    @Query("SELECT * FROM word_cards ORDER BY chapter ASC, word ASC")
    fun observeAllCards(): Flow<List<WordCardEntity>>

    @Query("SELECT * FROM word_progress")
    fun observeAllProgress(): Flow<List<WordProgressEntity>>

    @Query("SELECT * FROM review_logs WHERE reviewedAtMs >= :sinceMs ORDER BY reviewedAtMs ASC")
    fun observeLogsSince(sinceMs: Long): Flow<List<ReviewLogEntity>>

    @Query("SELECT * FROM session_records ORDER BY finishedAtMs DESC LIMIT :limit")
    fun observeSessionRecords(limit: Int = 30): Flow<List<SessionRecordEntity>>

    @Query("SELECT * FROM word_books")
    suspend fun getAllBooksOnce(): List<WordBookEntity>

    @Query("SELECT * FROM word_cards")
    suspend fun getAllCardsOnce(): List<WordCardEntity>

    @Query("SELECT * FROM word_progress")
    suspend fun getAllProgressOnce(): List<WordProgressEntity>

    @Query("SELECT * FROM review_logs")
    suspend fun getAllLogsOnce(): List<ReviewLogEntity>

    @Query("SELECT * FROM session_records ORDER BY finishedAtMs DESC")
    suspend fun getAllSessionsOnce(): List<SessionRecordEntity>

    @Query("SELECT COUNT(*) FROM word_cards")
    suspend fun countCards(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBook(book: WordBookEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBooks(books: List<WordBookEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCard(card: WordCardEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCards(cards: List<WordCardEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: WordProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgressBatch(items: List<WordProgressEntity>)

    @Insert
    suspend fun insertLog(log: ReviewLogEntity)

    @Insert
    suspend fun insertLogs(logs: List<ReviewLogEntity>)

    @Insert
    suspend fun insertSessionRecord(record: SessionRecordEntity)

    @Insert
    suspend fun insertSessionRecords(records: List<SessionRecordEntity>)

    @Query("UPDATE word_books SET title = :title WHERE id = :bookId")
    suspend fun renameBook(bookId: String, title: String)

    @Query("UPDATE word_cards SET isStarred = :starred WHERE keyHash = :keyHash")
    suspend fun setCardStarred(keyHash: String, starred: Boolean)

    @Query("UPDATE word_cards SET isStarred = :starred WHERE keyHash IN (:keys)")
    suspend fun setCardsStarred(keys: List<String>, starred: Boolean)

    @Query("UPDATE word_cards SET mnemonic = :mnemonic WHERE keyHash = :keyHash")
    suspend fun updateCardMnemonic(keyHash: String, mnemonic: String)

    @Query("UPDATE word_cards SET exampleEn = :exampleEn, exampleZh = :exampleZh, mnemonic = :mnemonic WHERE keyHash = :keyHash")
    suspend fun updateCardAiFields(keyHash: String, exampleEn: String, exampleZh: String, mnemonic: String)

    @Query("DELETE FROM word_cards WHERE keyHash = :keyHash")
    suspend fun deleteCard(keyHash: String)

    @Query("DELETE FROM word_cards WHERE keyHash IN (:keys)")
    suspend fun deleteCards(keys: List<String>)

    @Query("DELETE FROM word_progress WHERE keyHash = :keyHash")
    suspend fun deleteProgress(keyHash: String)

    @Query("DELETE FROM word_progress WHERE keyHash IN (:keys)")
    suspend fun deleteProgressBatch(keys: List<String>)

    @Query("DELETE FROM word_cards WHERE bookId = :bookId")
    suspend fun deleteCardsByBook(bookId: String)

    @Query("DELETE FROM word_books WHERE id = :bookId")
    suspend fun deleteBook(bookId: String)

    @Query("DELETE FROM word_cards")
    suspend fun clearAllCards()

    @Query("DELETE FROM word_books")
    suspend fun clearAllBooks()

    @Query("DELETE FROM word_progress")
    suspend fun clearAllProgress()

    @Query("DELETE FROM review_logs")
    suspend fun clearAllLogs()

    @Query("SELECT * FROM confusion_pairs ORDER BY wrongPicks DESC, lastMissedAtMs DESC")
    fun observeConfusionPairs(): Flow<List<ConfusionPairEntity>>

    @Query("SELECT * FROM confusion_pairs WHERE pairKey = :pairKey LIMIT 1")
    suspend fun getConfusionPair(pairKey: String): ConfusionPairEntity?

    @Query("SELECT * FROM confusion_pairs")
    suspend fun getAllConfusionPairsOnce(): List<ConfusionPairEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfusionPair(pair: ConfusionPairEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfusionPairs(pairs: List<ConfusionPairEntity>)

    @Query("DELETE FROM confusion_pairs")
    suspend fun clearAllConfusionPairs()

    @Query("UPDATE word_progress SET isSlashed = :slashed, needsRequeueNextRound = 0 WHERE keyHash = :keyHash")
    suspend fun setSlashed(keyHash: String, slashed: Boolean)

    @Query("DELETE FROM session_records")
    suspend fun clearAllSessionRecords()
}

@Database(
    entities = [
        WordBookEntity::class,
        WordCardEntity::class,
        WordProgressEntity::class,
        ReviewLogEntity::class,
        SessionRecordEntity::class,
        ConfusionPairEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class VocabDatabase : RoomDatabase() {
    abstract fun vocabDao(): VocabDao

    companion object {
        @Volatile
        private var INSTANCE: VocabDatabase? = null

        /**
         * Preserves all user-imported wordbooks, cards, progress, logs, sessions, and confusion pairs
         * when upgrading from Room v6 (v1.4.x) to v7 (v1.5.0+ / v1.6.x).
         */
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                var hasIsSlashed = false
                db.query("PRAGMA table_info(word_progress)").use { cursor ->
                    val nameIdx = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIdx >= 0 && cursor.getString(nameIdx) == "isSlashed") {
                            hasIsSlashed = true
                            break
                        }
                    }
                }
                if (!hasIsSlashed) {
                    db.execSQL("ALTER TABLE word_progress ADD COLUMN isSlashed INTEGER NOT NULL DEFAULT 0")
                }
            }
        }

        fun getInstance(context: Context): VocabDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VocabDatabase::class.java,
                    "cike_vocab.db"
                )
                    .addMigrations(MIGRATION_6_7)
                    .fallbackToDestructiveMigrationFrom(1, 2, 3, 4, 5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

fun WordCardEntity.toDomain(progress: WordProgressEntity?): WordCard = WordCard(
    keyHash = keyHash,
    word = word,
    phonetic = phonetic,
    coreMeanings = coreMeaningsJoined.split("||").filter { it.isNotBlank() },
    explanation = explanation,
    exampleEn = exampleEn,
    exampleZh = exampleZh,
    mnemonic = mnemonic,
    chapter = chapter,
    tags = tagsJoined.split(",").filter { it.isNotBlank() },
    stability = progress?.stability ?: 0.0,
    difficulty = progress?.difficulty ?: 5.0,
    reps = progress?.reps ?: 0,
    lapses = progress?.lapses ?: 0,
    dueAtEpochMs = progress?.dueAtEpochMs ?: 0L,
    isStarred = isStarred,
    errorCountTotal = progress?.errorCountTotal ?: 0,
    avgResponseMs = progress?.avgResponseMs ?: 0L,
    isSlashed = progress?.isSlashed ?: false
)

fun WordCard.toEntity(bookId: String): WordCardEntity = WordCardEntity(
    keyHash = keyHash,
    bookId = bookId,
    word = word,
    phonetic = phonetic,
    coreMeaningsJoined = coreMeanings.joinToString("||"),
    explanation = explanation,
    exampleEn = exampleEn,
    exampleZh = exampleZh,
    mnemonic = mnemonic,
    chapter = chapter,
    tagsJoined = tags.joinToString(","),
    isStarred = isStarred
)

fun WordBookEntity.toSummary(
    cards: List<WordCardEntity>,
    progressMap: Map<String, WordProgressEntity>,
    nowMs: Long
): WordBookSummary {
    val bookCards = cards.filter { it.bookId == id }
    val activeCards = bookCards.filter { progressMap[it.keyHash]?.isSlashed != true }
    val mastered = bookCards.count {
        val p = progressMap[it.keyHash]
        p != null && (p.isSlashed || (p.reps >= 2 && !p.needsRequeueNextRound))
    }
    val due = activeCards.count {
        val p = progressMap[it.keyHash]
        p == null || p.needsRequeueNextRound || p.dueAtEpochMs <= nowMs
    }
    return WordBookSummary(
        id = id,
        title = title,
        summary = summary,
        totalCount = bookCards.size,
        masteredCount = mastered,
        dueCount = due
    )
}
