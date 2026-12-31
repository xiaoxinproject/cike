package com.xiaoxin.cike.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoxin.cike.data.local.BackupManager
import com.xiaoxin.cike.data.local.ReviewLogEntity
import com.xiaoxin.cike.data.local.StoredAppConfig
import com.xiaoxin.cike.data.local.ThemePreferences
import com.xiaoxin.cike.data.local.VocabDatabase
import com.xiaoxin.cike.data.local.WordBookEntity
import com.xiaoxin.cike.data.local.WordCardEntity
import com.xiaoxin.cike.data.local.WordProgressEntity
import com.xiaoxin.cike.data.local.toDomain
import com.xiaoxin.cike.data.local.toEntity
import com.xiaoxin.cike.data.local.toSummary
import com.xiaoxin.cike.data.model.WordBookSummary
import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.data.parser.XxtParser
import com.xiaoxin.cike.domain.fsrs.FsrsScheduler
import com.xiaoxin.cike.domain.fsrs.FsrsState
import com.xiaoxin.cike.domain.fsrs.ReviewRating
import com.xiaoxin.cike.system.CikeWidgetProvider
import com.xiaoxin.cike.system.ReminderScheduler
import com.xiaoxin.cike.ui.theme.AppIconManager
import com.xiaoxin.cike.ui.theme.AppMaterialStyle
import com.xiaoxin.cike.ui.theme.AppThemePalette
import com.xiaoxin.cike.ui.theme.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class CikeUiState(
    val books: List<WordBookSummary> = emptyList(),
    val activeBookId: String? = null,
    val allCards: List<WordCard> = emptyList(),
    val activeBookCards: List<WordCard> = emptyList(),
    val wrongBookCards: List<WordCard> = emptyList(),
    val starredCards: List<WordCard> = emptyList(),
    val roundCards: List<WordCard> = emptyList(),
    val todayReviews: Int = 0,
    val streakDays: Int = 0,
    val last7DaysPace: List<Float> = List(7) { 0f },
    val dailyCounts70: List<Int> = List(70) { 0 },
    val dueCount: Int = 0,
    val masteredCount: Int = 0,
    val bannerMessage: String? = null
)

class CikeViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = VocabDatabase.getInstance(application).vocabDao()
    private val prefs = ThemePreferences(application)

    private val activeBookId = MutableStateFlow<String?>(null)
    private val bannerMessage = MutableStateFlow<String?>(null)
    private var bannerJob: Job? = null
    private var pendingIconPalette: AppThemePalette? = null

    private val seventyDaysAgoMs: Long = dayStartMs(offsetDays = -69)
    private val sevenDaysAgoMs: Long = dayStartMs(offsetDays = -6)

    val appConfig: StateFlow<StoredAppConfig> = prefs.config
        .stateIn(viewModelScope, SharingStarted.Eagerly, prefs.readCachedConfig())

    private var latestProgressMap: Map<String, WordProgressEntity> = emptyMap()

    val uiState: StateFlow<CikeUiState> = combine(
        dao.observeBooks(),
        dao.observeAllCards(),
        dao.observeAllProgress(),
        dao.observeLogsSince(seventyDaysAgoMs),
        activeBookId,
        bannerMessage
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val books = arr[0] as List<WordBookEntity>
        @Suppress("UNCHECKED_CAST")
        val cardEntities = arr[1] as List<WordCardEntity>
        @Suppress("UNCHECKED_CAST")
        val progressEntities = arr[2] as List<WordProgressEntity>
        @Suppress("UNCHECKED_CAST")
        val logs = arr[3] as List<ReviewLogEntity>
        val selectedBookId = arr[4] as String?
        val banner = arr[5] as String?

        val now = System.currentTimeMillis()
        val progressMap = progressEntities.associateBy { it.keyHash }
        latestProgressMap = progressMap
        val summaries = books.map { it.toSummary(cardEntities, progressMap, now) }

        val resolvedBookId = selectedBookId?.takeIf { id -> books.any { it.id == id } } ?: books.firstOrNull()?.id
        val allDomainCards = cardEntities.map { it.toDomain(progressMap[it.keyHash]) }
        val scopedCards = cardEntities
            .filter { resolvedBookId == null || it.bookId == resolvedBookId }
            .map { it.toDomain(progressMap[it.keyHash]) }
        val wrongCards = allDomainCards.filter { (progressMap[it.keyHash]?.errorCountTotal ?: 0) > 0 || progressMap[it.keyHash]?.needsRequeueNextRound == true }
        val starredList = allDomainCards.filter { it.isStarred }

        // Slice current round by configured roundSize (10/15/20/30)
        val roundLimit = appConfig.value.roundSize.coerceIn(5, 100)
        val priorityRequeue = scopedCards.filter { progressMap[it.keyHash]?.needsRequeueNextRound == true }
        val dueByCurve = scopedCards.filter {
            val p = progressMap[it.keyHash]
            p != null && !p.needsRequeueNextRound && p.dueAtEpochMs <= now
        }
        val unseen = scopedCards.filter { progressMap[it.keyHash] == null }
        val roundList = (priorityRequeue + dueByCurve + unseen).distinctBy { it.keyHash }.ifEmpty { scopedCards }.take(roundLimit)

        // 70-day heatmap + 7-day pace + streak days
        val buckets70 = IntArray(70)
        val buckets7 = FloatArray(7)
        val todayStart = dayStartMs(0)
        var todayCount = 0
        logs.forEach { log ->
            if (log.reviewedAtMs >= todayStart) todayCount++
            val idx70 = ((log.reviewedAtMs - seventyDaysAgoMs) / 86_400_000L).toInt()
            if (idx70 in 0..69) buckets70[idx70] += 1
            if (log.reviewedAtMs >= sevenDaysAgoMs) {
                val idx7 = ((log.reviewedAtMs - sevenDaysAgoMs) / 86_400_000L).toInt()
                if (idx7 in 0..6) buckets7[idx7] += 1f
            }
        }
        var streak = 0
        for (i in 69 downTo 0) {
            if (buckets70[i] > 0) streak++ else if (i < 69) break
        }

        val allDue = cardEntities.count {
            val p = progressMap[it.keyHash]
            p == null || p.needsRequeueNextRound || p.dueAtEpochMs <= now
        }
        val allMastered = cardEntities.count {
            val p = progressMap[it.keyHash]
            p != null && p.reps >= 2 && !p.needsRequeueNextRound
        }

        val sampleWord = roundList.firstOrNull() ?: allDomainCards.firstOrNull()
        if (sampleWord != null) {
            CikeWidgetProvider.pushUpdate(
                getApplication(),
                "$todayCount / ${appConfig.value.dailyGoal}",
                sampleWord.word,
                sampleWord.coreMeanings.joinToString(" · ").ifBlank { sampleWord.explanation }
            )
        }

        CikeUiState(
            books = summaries,
            activeBookId = resolvedBookId,
            allCards = allDomainCards,
            activeBookCards = scopedCards,
            wrongBookCards = wrongCards,
            starredCards = starredList,
            roundCards = roundList,
            todayReviews = todayCount,
            streakDays = streak,
            last7DaysPace = buckets7.toList(),
            dailyCounts70 = buckets70.toList(),
            dueCount = allDue,
            masteredCount = allMastered,
            bannerMessage = banner
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, CikeUiState())

    init {
        viewModelScope.launch { seedStarterBooksIfEmpty() }
    }

    private fun dayStartMs(offsetDays: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, offsetDays)
        return cal.timeInMillis
    }

    private fun showBanner(message: String) {
        bannerMessage.value = message
        bannerJob?.cancel()
        bannerJob = viewModelScope.launch {
            delay(2400L)
            bannerMessage.value = null
        }
    }

    private suspend fun seedStarterBooksIfEmpty() {
        if (dao.countCards() > 0) return

        val coreId = "starter_core"
        dao.upsertBook(WordBookEntity(coreId, "核心高频词", ""))
        dao.upsertCards(
            listOf(
                WordCard(XxtParser.stableKeyHash("serendipity", "List 1", coreId), "serendipity", "/ˌser.ənˈdɪp.ə.ti/", listOf("缘分", "意外之喜"), "n. 缘分；意外发现珍奇事物的机缘", "Finding this quiet library was pure serendipity.", "List 1", listOf("高频", "雅思")),
                WordCard(XxtParser.stableKeyHash("resilient", "List 1", coreId), "resilient", "/rɪˈzɪl.jənt/", listOf("有韧性的", "能迅速恢复的"), "adj. 有弹性的；能迅速恢复适应的", "Materials with high strength are more resilient.", "List 1", listOf("高频", "考研")),
                WordCard(XxtParser.stableKeyHash("pragmatic", "List 1", coreId), "pragmatic", "/præɡˈmæt.ɪk/", listOf("务实的", "实用的"), "adj. 务实的；讲究实际的", "We took a pragmatic approach to the design.", "List 1", listOf("四六级", "考研")),
                WordCard(XxtParser.stableKeyHash("ephemeral", "List 1", coreId), "ephemeral", "/ɪˈfem.ər.əl/", listOf("短暂的", "转瞬即逝的"), "adj. 短暂的；瞬息的", "Morning mist over the lake is ephemeral.", "List 1", listOf("雅思", "高频"))
            ).map { it.toEntity(coreId) }
        )

        val writingId = "starter_writing"
        dao.upsertBook(WordBookEntity(writingId, "写作进阶词", ""))
        dao.upsertCards(
            listOf(
                WordCard(XxtParser.stableKeyHash("coherent", "Unit 1", writingId), "coherent", "/koʊˈhɪr.ənt/", listOf("连贯的", "有条理的"), "adj. 连贯的；逻辑一致的", "She presented a clear and coherent plan.", "Unit 1", listOf("六级", "写作")),
                WordCard(XxtParser.stableKeyHash("substantiate", "Unit 1", writingId), "substantiate", "/səbˈstæn.ʃi.eɪt/", listOf("证实", "证明"), "v. 证实；提供证据支持", "Please substantiate your argument with data.", "Unit 1", listOf("考研", "写作")),
                WordCard(XxtParser.stableKeyHash("mitigate", "Unit 1", writingId), "mitigate", "/ˈmɪt.ɪ.ɡeɪt/", listOf("缓解", "减轻"), "v. 减轻；缓和负面影响", "New policies aim to mitigate urban traffic.", "Unit 1", listOf("雅思", "写作")),
                WordCard(XxtParser.stableKeyHash("concise", "Unit 1", writingId), "concise", "/kənˈsaɪs/", listOf("简洁的", "简明的"), "adj. 简洁的；言简意赅的", "Keep the summary concise and direct.", "Unit 1", listOf("写作", "高频"))
            ).map { it.toEntity(writingId) }
        )
    }

    fun selectBook(bookId: String) { activeBookId.value = bookId }

    fun renameBook(bookId: String, newTitle: String) {
        viewModelScope.launch {
            dao.renameBook(bookId, newTitle)
            showBanner("已重命名词书")
        }
    }

    fun deleteBook(bookId: String) {
        viewModelScope.launch {
            dao.deleteCardsByBook(bookId)
            dao.deleteBook(bookId)
            if (activeBookId.value == bookId) activeBookId.value = null
            showBanner("已删除词书")
        }
    }

    fun toggleStar(keyHash: String, starred: Boolean) {
        viewModelScope.launch {
            dao.setCardStarred(keyHash, starred)
        }
    }

    fun saveWord(bookId: String, existingKey: String?, word: String, phonetic: String, meaning: String, example: String) {
        viewModelScope.launch {
            val key = existingKey ?: XxtParser.stableKeyHash(word, "Custom", bookId)
            dao.upsertCard(
                WordCardEntity(
                    keyHash = key,
                    bookId = bookId,
                    word = word,
                    phonetic = phonetic,
                    coreMeaningsJoined = meaning.split("；", ";", "，", ",").map { it.trim() }.filter { it.isNotBlank() }.joinToString("||"),
                    explanation = meaning,
                    exampleEn = example,
                    chapter = "自定义",
                    tagsJoined = ""
                )
            )
            showBanner(if (existingKey == null) "已添加单词" else "已保存修改")
        }
    }

    fun deleteWord(keyHash: String) {
        viewModelScope.launch {
            dao.deleteCard(keyHash)
            showBanner("已删除单词")
        }
    }

    fun recordOutcome(keyHash: String, isCorrect: Boolean) {
        viewModelScope.launch {
            val rating = if (isCorrect) ReviewRating.GOOD else ReviewRating.AGAIN
            dao.insertLog(ReviewLogEntity(keyHash = keyHash, rating = rating.code))
        }
    }

    fun completeRound(roundErrorsByKey: Map<String, Int>) {
        viewModelScope.launch {
            val updates = roundErrorsByKey.map { (keyHash, errorsInRound) ->
                val prev = latestProgressMap[keyHash] ?: WordProgressEntity(keyHash = keyHash)
                val hadError = errorsInRound > 0
                val rating = if (hadError) ReviewRating.AGAIN else ReviewRating.GOOD
                val nextFsrs = FsrsScheduler.schedule(
                    FsrsState(prev.stability, prev.difficulty, prev.reps, prev.lapses, 0.0, prev.dueAtEpochMs),
                    rating
                )
                val totalErrors = prev.errorCountTotal + errorsInRound
                val cleanRounds = if (hadError) 0 else prev.consecutiveCleanRounds + 1
                val requeue = hadError || (prev.needsRequeueNextRound && cleanRounds < 1)
                WordProgressEntity(
                    keyHash = keyHash,
                    stability = nextFsrs.stability,
                    difficulty = nextFsrs.difficulty,
                    reps = nextFsrs.reps,
                    lapses = nextFsrs.lapses,
                    dueAtEpochMs = if (requeue) System.currentTimeMillis() else nextFsrs.dueAtEpochMs,
                    errorCountTotal = totalErrors,
                    consecutiveCleanRounds = cleanRounds,
                    needsRequeueNextRound = requeue
                )
            }
            if (updates.isNotEmpty()) dao.upsertProgressBatch(updates)
            showBanner("本轮学习已完成")
        }
    }

    suspend fun exportBackupJson(): String = BackupManager.exportJson(dao)

    fun restoreBackupJson(rawJson: String) {
        viewModelScope.launch {
            runCatching {
                val count = BackupManager.restoreJson(dao, rawJson)
                showBanner("已恢复 $count 词备份")
            }.onFailure {
                showBanner("备份文件无效")
            }
        }
    }

    fun importWordbookText(rawText: String, onDone: (Int) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val banks = XxtParser.parseBanks(rawText)
                var totalImported = 0
                var lastBookId: String? = null
                banks.forEach { bank ->
                    val bookId = XxtParser.stableKeyHash(bank.title, "book", "cike")
                    dao.upsertBook(WordBookEntity(id = bookId, title = bank.title, summary = ""))
                    val cards = XxtParser.bankToCards(bank, bookId)
                    dao.upsertCards(cards.map { it.toEntity(bookId) })
                    lastBookId = bookId
                    totalImported += cards.size
                }
                if (lastBookId != null) activeBookId.value = lastBookId
                showBanner("已导入 $totalImported 词")
                onDone(totalImported)
            }.onFailure {
                showBanner("无法导入该文件")
            }
        }
    }

    fun resetProgress() {
        viewModelScope.launch {
            dao.clearAllProgress()
            dao.clearAllLogs()
            showBanner("已重置复习进度")
        }
    }

    fun setPalette(palette: AppThemePalette) { viewModelScope.launch { prefs.setPalette(palette) }; pendingIconPalette = palette }
    fun flushPendingIconSwitch() { val p = pendingIconPalette ?: return; pendingIconPalette = null; AppIconManager.switchIconIfNeeded(getApplication(), p) }
    fun setMaterial(material: AppMaterialStyle) { viewModelScope.launch { prefs.setMaterial(material) } }
    fun setMode(mode: ThemeMode) { viewModelScope.launch { prefs.setMode(mode) } }
    fun setDailyGoal(goal: Int) { viewModelScope.launch { prefs.setDailyGoal(goal) } }
    fun setRoundSize(size: Int) { viewModelScope.launch { prefs.setRoundSize(size) } }
    fun setAutoSpeak(enabled: Boolean) { viewModelScope.launch { prefs.setAutoSpeak(enabled) } }
    fun setAccentUs(isUs: Boolean) { viewModelScope.launch { prefs.setAccentUs(isUs) } }
    fun setSpeechRate(rate: Float) { viewModelScope.launch { prefs.setSpeechRate(rate) } }
    fun setReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setReminderEnabled(enabled)
            ReminderScheduler.scheduleDaily(getApplication(), enabled, appConfig.value.reminderHour)
            showBanner(if (enabled) "已开启每日提醒" else "已关闭提醒")
        }
    }
    fun setReminderHour(hour: Int) {
        viewModelScope.launch {
            prefs.setReminderHour(hour)
            if (appConfig.value.reminderEnabled) {
                ReminderScheduler.scheduleDaily(getApplication(), true, hour)
            }
        }
    }
}
