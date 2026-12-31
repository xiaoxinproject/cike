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
    val isStarred: Boolean = false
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
    val needsRequeueNextRound: Boolean = false
)

@Serializable
@Entity(tableName = "review_logs")
data class ReviewLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val keyHash: String,
    val rating: Int,
    val reviewedAtMs: Long = System.currentTimeMillis()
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

    @Query("SELECT * FROM word_books")
    suspend fun getAllBooksOnce(): List<WordBookEntity>

    @Query("SELECT * FROM word_cards")
    suspend fun getAllCardsOnce(): List<WordCardEntity>

    @Query("SELECT * FROM word_progress")
    suspend fun getAllProgressOnce(): List<WordProgressEntity>

    @Query("SELECT * FROM review_logs")
    suspend fun getAllLogsOnce(): List<ReviewLogEntity>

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

    @Query("UPDATE word_books SET title = :title WHERE id = :bookId")
    suspend fun renameBook(bookId: String, title: String)

    @Query("UPDATE word_cards SET isStarred = :starred WHERE keyHash = :keyHash")
    suspend fun setCardStarred(keyHash: String, starred: Boolean)

    @Query("DELETE FROM word_cards WHERE keyHash = :keyHash")
    suspend fun deleteCard(keyHash: String)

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
}

@Database(
    entities = [
        WordBookEntity::class,
        WordCardEntity::class,
        WordProgressEntity::class,
        ReviewLogEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class VocabDatabase : RoomDatabase() {
    abstract fun vocabDao(): VocabDao

    companion object {
        @Volatile
        private var INSTANCE: VocabDatabase? = null

        fun getInstance(context: Context): VocabDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VocabDatabase::class.java,
                    "cike_vocab.db"
                )
                    .fallbackToDestructiveMigration()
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
    chapter = chapter,
    tags = tagsJoined.split(",").filter { it.isNotBlank() },
    stability = progress?.stability ?: 0.0,
    difficulty = progress?.difficulty ?: 5.0,
    reps = progress?.reps ?: 0,
    lapses = progress?.lapses ?: 0,
    dueAtEpochMs = progress?.dueAtEpochMs ?: 0L,
    isStarred = isStarred,
    errorCountTotal = progress?.errorCountTotal ?: 0
)

fun WordCard.toEntity(bookId: String): WordCardEntity = WordCardEntity(
    keyHash = keyHash,
    bookId = bookId,
    word = word,
    phonetic = phonetic,
    coreMeaningsJoined = coreMeanings.joinToString("||"),
    explanation = explanation,
    exampleEn = exampleEn,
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
    val mastered = bookCards.count {
        val p = progressMap[it.keyHash]
        p != null && p.reps >= 2 && !p.needsRequeueNextRound
    }
    val due = bookCards.count {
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
